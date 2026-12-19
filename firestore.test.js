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
const CLAN_ID = "clan_nguyen_01";
const INVITE_CODE = "NGY82K";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

async function seedClanWithAlice(db) {
  const created = pastDate(10000);
  const batch = db.batch();
  batch.set(db.collection("clans").doc(CLAN_ID), {
    ownerId: ALICE_UID,
    name: "Họ Nguyễn Đức",
    origin: "Nam Định",
    motto: "Uống nước nhớ nguồn",
    inviteCode: INVITE_CODE,
    memberUids: [ALICE_UID],
    createdAt: created,
    updatedAt: created,
  });
  batch.set(db.collection("clanInvites").doc(INVITE_CODE), {
    ownerId: ALICE_UID,
    clanId: CLAN_ID,
    clanName: "Họ Nguyễn Đức",
    createdAt: created,
  });
  batch.set(db.collection("clans").doc(CLAN_ID).collection("members").doc(ALICE_UID), {
    userId: ALICE_UID,
    clanId: CLAN_ID,
    displayName: "Nguyễn Đức An",
    role: "OWNER",
    inviteCode: INVITE_CODE,
    createdAt: created,
    updatedAt: created,
  });
  await batch.commit();
}

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("clans").doc(CLAN_ID).get());
  await assertFails(unauth.collection("clanInvites").doc(INVITE_CODE).get());
  await assertFails(unauth.collection("clans").doc(CLAN_ID).collection("people").get());
});

test("User profile isolation and validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Nguyễn Đức An",
      email: "an@example.com",
      reminderDaysBefore: 3,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject cross-user read/write and list
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(alice.collection("users").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: pastDate(1000),
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      reminderDaysBefore: 7,
      activeClanId: CLAN_ID,
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid reminderDaysBefore and future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      reminderDaysBefore: 99,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Clan creation, invite lookup (get only), and atomic member join", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(seedClanWithAlice(alice));

  // Query alignment: filtered memberUids succeeds, unfiltered fails
  await assertSucceeds(
    alice.collection("clans").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(alice.collection("clans").get());

  // Invite code get succeeds, list forbidden
  await assertSucceeds(bob.collection("clanInvites").doc(INVITE_CODE).get());
  await assertFails(bob.collection("clanInvites").get());

  // Non-member cannot read clan or people
  await assertFails(bob.collection("clans").doc(CLAN_ID).get());
  await assertFails(bob.collection("clans").doc(CLAN_ID).collection("people").get());

  // Join without matching invite code fails
  const badBatch = charlie.batch();
  badBatch.update(charlie.collection("clans").doc(CLAN_ID), {
    memberUids: [ALICE_UID, CHARLIE_UID],
    updatedAt: pastDate(1000),
  });
  badBatch.set(charlie.collection("clans").doc(CLAN_ID).collection("members").doc(CHARLIE_UID), {
    userId: CHARLIE_UID,
    clanId: CLAN_ID,
    displayName: "Intruder",
    role: "MEMBER",
    inviteCode: "BAD999",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertFails(badBatch.commit());

  // Join WITH matching invite code succeeds atomically
  const joinBatch = bob.batch();
  joinBatch.update(bob.collection("clans").doc(CLAN_ID), {
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(1000),
  });
  joinBatch.set(bob.collection("clans").doc(CLAN_ID).collection("members").doc(BOB_UID), {
    userId: BOB_UID,
    clanId: CLAN_ID,
    displayName: "Nguyễn Đức Bình",
    role: "MEMBER",
    inviteCode: INVITE_CODE,
    relationNote: "Đời 4 - Chi hai",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Bob can now read clan and members
  await assertSucceeds(bob.collection("clans").doc(CLAN_ID).get());
  await assertSucceeds(bob.collection("clans").doc(CLAN_ID).collection("members").get());
  // Bob cannot edit clan metadata (owner only)
  await assertFails(
    bob.collection("clans").doc(CLAN_ID).update({
      name: "Renamed by member",
      updatedAt: pastDate(500),
    })
  );
  // Owner can edit clan metadata
  await assertSucceeds(
    alice.collection("clans").doc(CLAN_ID).update({
      motto: "Uống nước nhớ nguồn - Muôn đời bền vững",
      updatedAt: pastDate(500),
    })
  );
});

test("People tree CRUD, validation, shadow-field rejection, and lunar fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await seedClanWithAlice(alice);
  const created = pastDate(5000);

  const validPerson = {
    clanId: CLAN_ID,
    fullName: "Cụ Nguyễn Đức Tổ",
    roleLabel: "Thủy tổ",
    generation: 1,
    gender: "MALE",
    lifeStatus: "DECEASED",
    birthYear: 1905,
    deathYear: 1982,
    deathLunarDay: 15,
    deathLunarMonth: 3,
    hometown: "Nam Định",
    reminderEnabled: true,
    createdByUid: ALICE_UID,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p1").set(validPerson)
  );

  // Reject `@DocumentId` `id` leaked into map or shadow ghost field
  await assertFails(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p2").set({
      ...validPerson,
      id: "p2",
    })
  );
  await assertFails(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p3").set({
      ...validPerson,
      isAdmin: true,
    })
  );

  // Reject invalid lunar day
  await assertFails(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p4").set({
      ...validPerson,
      deathLunarDay: 35,
    })
  );

  // Partial update preserving createdAt/createdByUid
  await assertSucceeds(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p1").update({
      reminderEnabled: false,
      bio: "Ghi chép gia phả đời thứ nhất",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdByUid mutation
  await assertFails(
    alice.collection("clans").doc(CLAN_ID).collection("people").doc("p1").update({
      createdByUid: CHARLIE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Non-member denied
  await assertFails(
    charlie.collection("clans").doc(CLAN_ID).collection("people").doc("p1").get()
  );
});

test("Clan posts creation, like toggling, and author/owner delete", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await seedClanWithAlice(alice);

  const joinBatch = bob.batch();
  joinBatch.update(bob.collection("clans").doc(CLAN_ID), {
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(2000),
  });
  joinBatch.set(bob.collection("clans").doc(CLAN_ID).collection("members").doc(BOB_UID), {
    userId: BOB_UID,
    clanId: CLAN_ID,
    displayName: "Nguyễn Đức Bình",
    role: "MEMBER",
    inviteCode: INVITE_CODE,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });
  await joinBatch.commit();

  const created = pastDate(1500);
  await assertSucceeds(
    bob.collection("clans").doc(CLAN_ID).collection("posts").doc("post_1").set({
      clanId: CLAN_ID,
      authorId: BOB_UID,
      authorName: "Nguyễn Đức Bình",
      category: "ANNIVERSARY",
      title: "Nhắc lịch giỗ cụ tổ",
      content: "Kính mời con cháu thu xếp về nhà thờ họ đúng ngày.",
      eventDateText: "15/03 Âm lịch",
      likedByUids: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice likes Bob's post
  await assertSucceeds(
    alice.collection("clans").doc(CLAN_ID).collection("posts").doc("post_1").update({
      likedByUids: [ALICE_UID],
      updatedAt: pastDate(500),
    })
  );

  // Alice cannot edit Bob's content
  await assertFails(
    alice.collection("clans").doc(CLAN_ID).collection("posts").doc("post_1").update({
      content: "Edited by another user",
      updatedAt: pastDate(200),
    })
  );

  // Alice (owner) can delete post
  await assertSucceeds(
    alice.collection("clans").doc(CLAN_ID).collection("posts").doc("post_1").delete()
  );
});
