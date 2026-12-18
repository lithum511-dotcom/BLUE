const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";
const ADMIN_EMAIL = "lithum511@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("user_directory").where("searchable", "==", true).get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("user_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice",
      displayName: "Alice",
      online: true,
      lastSeenVisibility: "EVERYONE",
      searchable: true,
      suspended: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User directory & PII isolation: owner can write public/private, others cannot read PII or escalate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates public directory profile (no PII)
  await assertSucceeds(
    aliceDb.collection("user_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_blue",
      displayName: "Alice",
      bio: "Hello Blue Chat",
      online: true,
      lastSeenVisibility: "EVERYONE",
      searchable: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot set suspended: true on create
  await assertFails(
    bobDb.collection("user_directory").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_blue",
      displayName: "Bob",
      online: true,
      lastSeenVisibility: "EVERYONE",
      searchable: true,
      suspended: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates private PII account doc
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      phone: "+94771234567",
      twoFactorEnabled: false,
      disappearingDefaultHours: 0,
      readReceiptsEnabled: true,
      lastSeenEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CAN read Alice's public profile and list searchable profiles
  await assertSucceeds(bobDb.collection("user_directory").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("user_directory").where("searchable", "==", true).get());

  // Bob CANNOT list unfiltered user_directory
  await assertFails(bobDb.collection("user_directory").get());

  // Bob CANNOT read or write Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").update({
    phone: "+94000000000",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Alice cannot inject @DocumentId `id` field or ghost field
  await assertFails(
    aliceDb.collection("user_directory").doc(ALICE_UID).update({
      suspended: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Conversations & messages: member isolation, creation, editing, reactions, and query parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Alice creates a direct conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      title: "Alice & Bob",
      type: "DIRECT",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      createdBy: ALICE_UID,
      lastMessageText: "",
      lastMessageType: "TEXT",
      disappearingHours: 0,
      encrypted: true,
      wallpaperTheme: "MIDNIGHT_NAVY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot read, list, or write conv_1
  await assertFails(charlieDb.collection("conversations").doc("conv_1").get());
  await assertSucceeds(aliceDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("conversations").get());

  // Alice sends a message inside conv_1
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Ayubowan! Welcome to Blue Chat.",
      messageType: "TEXT",
      forwarded: false,
      edited: false,
      deleted: false,
      readByUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot send or read messages in conv_1
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_2").set({
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      text: "Intruder",
      messageType: "TEXT",
      forwarded: false,
      edited: false,
      deleted: false,
      readByUids: [CHARLIE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Bob can query messages and react / mark read
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      reactions: { "💙": 1 },
      readByUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob CANNOT edit Alice's message text
  await assertFails(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice CAN edit her own message text
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Ayubowan! Edited.",
      edited: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Stories, Channels, Calls, Reports, and Verified Admin controls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 5000);

  // Stories
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      text: "Live from Colombo!",
      gradientIndex: 1,
      viewedByUids: [ALICE_UID],
      expiresAtMs: Date.now() + 86400000,
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewedByUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Channels
  await assertSucceeds(
    aliceDb.collection("channels").doc("chan_1").set({
      name: "Blue Tech SL",
      description: "Sri Lanka tech updates",
      ownerId: ALICE_UID,
      subscriberUids: [ALICE_UID],
      verified: false,
      category: "Technology",
      subscriberCount: 1,
      searchable: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("channels").where("searchable", "==", true).get());

  // Calls (WebRTC signaling, ICE candidates, terminal state locking, and deletion)
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      durationSec: 0,
      encrypted: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      senderUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      sdpCandidate: "candidate:1 1 udp 2122260223 192.168.1.2 50000 typ host",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSec: 45,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Once ENDED, cannot update again
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      durationSec: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Participant can delete call log record
  await assertSucceeds(bobDb.collection("calls").doc("call_1").delete());

  // Contacts isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      userId: ALICE_UID,
      contactUid: BOB_UID,
      displayName: "Bob SL",
      phoneNumber: "+94771234567",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).get());

  // Reports & Admin Email Spoofing Defense
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      targetUid: BOB_UID,
      reason: "Spam",
      details: "Suspicious links",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Unverified email spoofing admin MUST fail
  await assertFails(spoofedAdminDb.collection("reports").doc("rep_1").update({
    status: "RESOLVED",
    updatedAt: new Date(Date.now() - 500),
  }));
  // Verified admin succeeds
  await assertSucceeds(realAdminDb.collection("reports").doc("rep_1").update({
    status: "RESOLVED",
    updatedAt: new Date(Date.now() - 500),
  }));
});
