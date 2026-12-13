const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_guest_456";
const CHARLIE_UID = "charlie_spec_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildInitialRoomPayload(roomCode, hostUid, created) {
  return {
    roomCode,
    status: "WAITING",
    timeControlSeconds: 120,
    theme: "CLASSIC_WOOD",
    hostId: hostUid,
    hostName: "Ali",
    hostReady: false,
    guestId: "",
    guestName: "",
    guestReady: false,
    p1Row: 8,
    p1Col: 4,
    p1WallsLeft: 10,
    p1TimeLeftMs: 120000,
    p2Row: 0,
    p2Col: 4,
    p2WallsLeft: 10,
    p2TimeLeftMs: 120000,
    walls: [],
    currentTurn: 1,
    startingTurn: 1,
    turnStartedAtMs: 0,
    lastMoveType: "NONE",
    lastMoveDetail: "",
    moveCount: 0,
    winner: 0,
    winReason: "",
    rematchHostRequested: false,
    rematchGuestRequested: false,
    spectatorCount: 0,
    lastReactionEmoji: "",
    lastReactionSender: "",
    lastReactionId: 0,
    createdAt: created,
    updatedAt: created,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write users or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc("KOR123").get());
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(
    unauthDb
      .collection("rooms")
      .doc("KOR123")
      .set(buildInitialRoomPayload("KOR123", ALICE_UID, now))
  );
});

test("User profile: owner create/update succeeds; cross-user and tampered writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ali",
      selectedTheme: "CLASSIC_WOOD",
      hostedWebBaseUrl: "https://koridor.example.com",
      wins: 0,
      gamesPlayed: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "AliK",
      selectedTheme: "MARBLE_NIGHT",
      wins: 1,
      gamesPlayed: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Extra @DocumentId `id` key rejected on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      selectedTheme: "CLASSIC_WOOD",
      wins: 0,
      gamesPlayed: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Room lifecycle: create, join, ready, play, react, finish, and mutual rematch", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const roomRefAlice = aliceDb.collection("rooms").doc("AB12CD");
  const roomRefBob = bobDb.collection("rooms").doc("AB12CD");
  const roomRefCharlie = charlieDb.collection("rooms").doc("AB12CD");

  // Host creates room
  await assertSucceeds(
    roomRefAlice.set(buildInitialRoomPayload("AB12CD", ALICE_UID, created))
  );

  // Spoofed hostId rejected
  await assertFails(
    bobDb
      .collection("rooms")
      .doc("FAKE99")
      .set(buildInitialRoomPayload("FAKE99", ALICE_UID, created))
  );

  // Guest joins room
  await assertSucceeds(
    roomRefBob.update({
      guestId: BOB_UID,
      guestName: "Berk",
      guestReady: false,
      updatedAt: new Date(Date.now() - 8000),
    })
  );

  // Second guest cannot hijack occupied room
  await assertFails(
    roomRefCharlie.update({
      guestId: CHARLIE_UID,
      guestName: "Cem",
      guestReady: false,
      updatedAt: new Date(Date.now() - 7500),
    })
  );

  // Host marks ready
  await assertSucceeds(
    roomRefAlice.update({
      hostReady: true,
      updatedAt: new Date(Date.now() - 7000),
    })
  );

  // Guest marks ready and transitions to PLAYING
  await assertSucceeds(
    roomRefBob.update({
      guestReady: true,
      status: "PLAYING",
      turnStartedAtMs: Date.now() - 6000,
      updatedAt: new Date(Date.now() - 6000),
    })
  );

  // Spectator can read room, send emoji reaction, and update spectator count
  await assertSucceeds(roomRefCharlie.get());
  await assertSucceeds(
    roomRefCharlie.update({
      spectatorCount: 1,
      updatedAt: new Date(Date.now() - 5500),
    })
  );
  await assertSucceeds(
    roomRefCharlie.update({
      lastReactionEmoji: "🔥",
      lastReactionSender: "Cem",
      lastReactionId: 1,
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Spectator CANNOT make gameplay moves
  await assertFails(
    roomRefCharlie.update({
      p1Row: 7,
      currentTurn: 2,
      moveCount: 1,
      updatedAt: new Date(Date.now() - 4800),
    })
  );

  // Host makes a valid pawn move
  await assertSucceeds(
    roomRefAlice.update({
      p1Row: 7,
      p1Col: 4,
      p1TimeLeftMs: 118500,
      currentTurn: 2,
      turnStartedAtMs: Date.now() - 4500,
      lastMoveType: "PAWN",
      lastMoveDetail: "1:8,4->7,4",
      moveCount: 1,
      updatedAt: new Date(Date.now() - 4500),
    })
  );

  // Guest places a wall and later game finishes
  await assertSucceeds(
    roomRefBob.update({
      p2WallsLeft: 9,
      walls: ["H:6:4"],
      p2TimeLeftMs: 117000,
      currentTurn: 1,
      turnStartedAtMs: Date.now() - 4000,
      lastMoveType: "WALL",
      lastMoveDetail: "2:H:6:4",
      moveCount: 2,
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Finish game
  await assertSucceeds(
    roomRefAlice.update({
      p1Row: 0,
      status: "FINISHED",
      winner: 1,
      winReason: "GOAL",
      moveCount: 3,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Terminal state protection: cannot alter winner after FINISHED
  await assertFails(
    roomRefBob.update({
      winner: 2,
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Host requests rematch
  await assertSucceeds(
    roomRefAlice.update({
      rematchHostRequested: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Guest accepts rematch -> clean reset back to PLAYING
  await assertSucceeds(
    roomRefBob.update({
      status: "PLAYING",
      p1Row: 8,
      p1Col: 4,
      p1WallsLeft: 10,
      p1TimeLeftMs: 120000,
      p2Row: 0,
      p2Col: 4,
      p2WallsLeft: 10,
      p2TimeLeftMs: 120000,
      walls: [],
      currentTurn: 2,
      startingTurn: 2,
      turnStartedAtMs: Date.now() - 1500,
      lastMoveType: "NONE",
      lastMoveDetail: "",
      moveCount: 0,
      winner: 0,
      winReason: "",
      rematchHostRequested: false,
      rematchGuestRequested: false,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
});

test("Room list queries require hostId or guestId filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc("LIST01")
      .set(buildInitialRoomPayload("LIST01", ALICE_UID, created))
  );

  // Filtered query succeeds
  await assertSucceeds(
    aliceDb.collection("rooms").where("hostId", "==", ALICE_UID).get()
  );

  // Unfiltered list query fails
  await assertFails(aliceDb.collection("rooms").get());
});
