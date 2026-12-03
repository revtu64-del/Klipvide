const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("public_profiles").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("notifications").where("recipientId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "@alice",
      authorAvatarPreset: "coral",
      caption: "Hello",
      musicTitle: "Original",
      hashtags: [],
      mediaPreset: "neon_city",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("PublicProfile & PrivateUser PII isolation and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Alice creates her public profile and private user doc
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice.vibes",
      displayName: "Alice",
      bio: "Creator",
      avatarPreset: "coral",
      discoverable: true,
      followersCount: 0,
      followingCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      pushAlertsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query discoverable public profiles, NOT Alice's private /users doc
  await assertSucceeds(bobDb.collection("public_profiles").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("public_profiles").get()); // unfiltered rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("public_profiles").doc(ALICE_UID).update({ bio: "Hacked", updatedAt: pastDate() }));

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob",
      displayName: "Bob",
      bio: "",
      avatarPreset: "cyan",
      discoverable: true,
      followersCount: 0,
      followingCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Posts, likes, and comments match Kotlin queries and reject tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "@alice.vibes",
      authorAvatarPreset: "coral",
      caption: "Jakarta malam ini!",
      musicTitle: "Neon Pulse - Audio Asli",
      hashtags: ["jakarta", "vibes"],
      mediaPreset: "neon_city",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject @DocumentId 'id' inside document body
  await assertFails(
    aliceDb.collection("posts").doc("post_bad").set({
      id: "post_bad",
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "@alice.vibes",
      authorAvatarPreset: "coral",
      caption: "Bad",
      musicTitle: "Audio",
      hashtags: [],
      mediaPreset: "neon_city",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered feed query succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());

  // Bob likes Alice's post and comments
  await assertSucceeds(
    bobDb.collection("post_likes").doc(`${BOB_UID}_post_1`).set({
      likerId: BOB_UID,
      postId: "post_1",
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: pastDate(),
    })
  );
  // Bob cannot jump likesCount by +10 or overwrite caption
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 10,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Hijacked",
      updatedAt: pastDate(),
    })
  );

  // Bob comments & queries comments
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "@bob",
      text: "Keren banget!",
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").where("postId", "==", "post_1").get()
  );
});

test("Direct messages & notifications enforce strict participant/recipient isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participant1Id: ALICE_UID,
      participant1Name: "Alice",
      participant1Handle: "@alice",
      participant2Id: BOB_UID,
      participant2Name: "Bob",
      participant2Handle: "@bob",
      lastMessage: "Halo Bob!",
      lastSenderId: ALICE_UID,
      unreadBy: [BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Halo Bob!",
      createdAt: pastDate(),
    })
  );

  // Bob can read conversation and messages with array-contains query
  await assertSucceeds(bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Charlie is NOT a participant and cannot read conversation, direct message doc, or unfiltered/Alice-filtered messages
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_2").set({
      conversationId: convId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Intruder",
      createdAt: pastDate(),
    })
  );

  // Alice sends real-time notification to Bob
  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_1").set({
      recipientId: BOB_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      senderHandle: "@alice",
      type: "message",
      conversationId: convId,
      previewText: "Halo Bob!",
      read: false,
      createdAt: pastDate(),
    })
  );

  // Bob reads and marks read; Charlie cannot read Bob's notifications
  await assertSucceeds(bobDb.collection("notifications").where("recipientId", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("notifications").doc("notif_1").update({ read: true }));
  await assertFails(charlieDb.collection("notifications").where("recipientId", "==", BOB_UID).get());
  await assertFails(charlieDb.collection("notifications").doc("notif_1").get());
});
