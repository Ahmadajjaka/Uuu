const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "ghifaramamo@gmail.com";
const ADMIN_UID = "admin_ghifar_uid";
const USER_A_UID = "user_alice_uid";
const USER_B_UID = "user_bob_uid";
const USER_C_UID = "user_carol_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function unverifiedAdminContext() {
  return testEnv.authenticatedContext("fake_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function userContext(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

function buildUserDoc(uid, displayName, email, referralCode, isAdmin = false, now = new Date(Date.now() - 4000)) {
  return {
    userId: uid,
    displayName,
    email,
    preferredLanguage: "ar",
    role: isAdmin ? "ADMIN" : "USER",
    status: isAdmin ? "APPROVED" : "PENDING",
    proActive: isAdmin,
    points: 50,
    welcomeBonusClaimed: true,
    aiRequestsUsed: 0,
    aiQuotaLimit: isAdmin ? 9999 : 25,
    referralCode,
    referralCount: 0,
    redeemedCardsCount: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users and legacy personal AI collections are strictly denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = userContext(USER_A_UID, "alice@example.com").firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(USER_A_UID).get());
  await assertFails(unauthDb.collection("recharge_cards").doc("NOVA-TEST-1111").get());
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).collection("memories").doc("m1").set({
      title: "Should stay local",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).collection("conversations").doc("c1").set({
      title: "Should stay local",
      createdAt: now,
    })
  );
});

test("Standard signup awards 50 welcome points as PENDING; unverified or normal users cannot escalate privileges", async () => {
  const aliceDb = userContext(USER_A_UID, "alice@example.com").firestore();
  const fakeAdminDb = unverifiedAdminContext().firestore();
  const now = new Date(Date.now() - 3000);

  // Normal signup succeeds with 50 points and PENDING status
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A_UID).set(
      buildUserDoc(USER_A_UID, "Alice", "alice@example.com", "NOVAALIC", false, now)
    )
  );
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("NOVAALIC").set({
      code: "NOVAALIC",
      ownerUid: USER_A_UID,
      createdAt: now,
    })
  );

  // Self-escalation attempts fail
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).update({
      proActive: true,
      points: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").get()); // Non-admin list denied

  // Unverified email claiming to be ghifaramamo@gmail.com cannot create ADMIN account or list users
  await assertFails(
    fakeAdminDb.collection("users").doc("fake_admin_uid").set(
      buildUserDoc("fake_admin_uid", "Fake", ADMIN_EMAIL, "NOVAFAKE", true, now)
    )
  );
  await assertFails(fakeAdminDb.collection("users").get());
});

test("Verified Admin (ghifaramamo@gmail.com) manages users, approvals, AI quota, Pro status, and recharge cards", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = userContext(USER_A_UID, "alice@example.com").firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set(
      buildUserDoc(ADMIN_UID, "Ghifar Admin", ADMIN_EMAIL, "NOVAADMN", true, now)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A_UID).set(
      buildUserDoc(USER_A_UID, "Alice", "alice@example.com", "NOVAALIC", false, now)
    )
  );

  // PENDING user cannot increment AI usage
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).update({
      aiRequestsUsed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin lists users & approves Alice with quota limit = 2
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(USER_A_UID).update({
      status: "APPROVED",
      aiQuotaLimit: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Approved Alice consumes AI quota 1 -> 2, then blocked at 3
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A_UID).update({
      aiRequestsUsed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A_UID).update({
      aiRequestsUsed: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(USER_A_UID).update({
      aiRequestsUsed: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin creates recharge card granting +100 pts and Pro
  await assertSucceeds(
    adminDb.collection("recharge_cards").doc("NOVA-100P-PRO1").set({
      code: "NOVA-100P-PRO1",
      pointsValue: 100,
      grantsPro: true,
      status: "AVAILABLE",
      createdByUid: ADMIN_UID,
      createdAt: now,
    })
  );

  // Non-admin cannot create or list cards
  await assertFails(aliceDb.collection("recharge_cards").get());
  await assertFails(
    aliceDb.collection("recharge_cards").doc("NOVA-HACK-9999").set({
      code: "NOVA-HACK-9999",
      pointsValue: 5000,
      grantsPro: true,
      status: "AVAILABLE",
      createdByUid: USER_A_UID,
      createdAt: now,
    })
  );

  // Atomic card redemption succeeds once and fails on duplicate
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      const cardRef = aliceDb.collection("recharge_cards").doc("NOVA-100P-PRO1");
      const userRef = aliceDb.collection("users").doc(USER_A_UID);
      const t = new Date(Date.now() - 500);
      tx.update(cardRef, {
        status: "REDEEMED",
        redeemedByUid: USER_A_UID,
        redeemedByEmail: "alice@example.com",
        redeemedAt: t,
      });
      tx.update(userRef, {
        points: 150,
        proActive: true,
        redeemedCardsCount: 1,
        lastRedeemedCardCode: "NOVA-100P-PRO1",
        updatedAt: t,
      });
    })
  );

  const aliceSnap = await aliceDb.collection("users").doc(USER_A_UID).get();
  assert.equal(aliceSnap.data().points, 150);
  assert.equal(aliceSnap.data().proActive, true);

  // Second redemption fails
  await assertFails(
    aliceDb.runTransaction(async (tx) => {
      const cardRef = aliceDb.collection("recharge_cards").doc("NOVA-100P-PRO1");
      const userRef = aliceDb.collection("users").doc(USER_A_UID);
      const t = new Date(Date.now() - 300);
      tx.update(cardRef, {
        status: "REDEEMED",
        redeemedByUid: USER_A_UID,
        redeemedByEmail: "alice@example.com",
        redeemedAt: t,
      });
      tx.update(userRef, {
        points: 250,
        proActive: true,
        redeemedCardsCount: 2,
        lastRedeemedCardCode: "NOVA-100P-PRO1",
        updatedAt: t,
      });
    })
  );
});

test("Referral system awards 0 pts on 1st invite and +50 pts on 2nd+ invite atomically", async () => {
  const aliceDb = userContext(USER_A_UID, "alice@example.com").firestore();
  const bobDb = userContext(USER_B_UID, "bob@example.com").firestore();
  const carolDb = userContext(USER_C_UID, "carol@example.com").firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A_UID).set(
      buildUserDoc(USER_A_UID, "Alice", "alice@example.com", "NOVAALIC", false, now)
    )
  );
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("NOVAALIC").set({
      code: "NOVAALIC",
      ownerUid: USER_A_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(USER_B_UID).set(
      buildUserDoc(USER_B_UID, "Bob", "bob@example.com", "NOVABOB1", false, now)
    )
  );
  await assertSucceeds(
    carolDb.collection("users").doc(USER_C_UID).set(
      buildUserDoc(USER_C_UID, "Carol", "carol@example.com", "NOVACARL", false, now)
    )
  );

  // Self-referral blocked
  await assertFails(
    aliceDb.runTransaction(async (tx) => {
      const t = new Date(Date.now() - 500);
      tx.set(aliceDb.collection("referrals").doc(USER_A_UID), {
        referredUid: USER_A_UID,
        referredEmail: "alice@example.com",
        referredName: "Alice",
        inviterUid: USER_A_UID,
        codeUsed: "NOVAALIC",
        inviterReferralNumber: 1,
        bonusAwardedToInviter: 0,
        createdAt: t,
      });
      tx.update(aliceDb.collection("users").doc(USER_A_UID), {
        referralCount: 1,
        points: 50,
        updatedAt: t,
      });
    })
  );

  // 1st invite (Bob): referralCount -> 1, bonus -> 0, Alice points remain 50
  await assertSucceeds(
    bobDb.runTransaction(async (tx) => {
      const t = new Date(Date.now() - 500);
      tx.set(bobDb.collection("referrals").doc(USER_B_UID), {
        referredUid: USER_B_UID,
        referredEmail: "bob@example.com",
        referredName: "Bob",
        inviterUid: USER_A_UID,
        codeUsed: "NOVAALIC",
        inviterReferralNumber: 1,
        bonusAwardedToInviter: 0,
        createdAt: t,
      });
      tx.update(bobDb.collection("users").doc(USER_A_UID), {
        referralCount: 1,
        points: 50,
        updatedAt: t,
      });
      tx.update(bobDb.collection("users").doc(USER_B_UID), {
        referredByCode: "NOVAALIC",
        updatedAt: t,
      });
    })
  );

  // 2nd invite (Carol): referralCount -> 2, bonus -> +50, Alice points become 100
  await assertSucceeds(
    carolDb.runTransaction(async (tx) => {
      const t = new Date(Date.now() - 300);
      tx.set(carolDb.collection("referrals").doc(USER_C_UID), {
        referredUid: USER_C_UID,
        referredEmail: "carol@example.com",
        referredName: "Carol",
        inviterUid: USER_A_UID,
        codeUsed: "NOVAALIC",
        inviterReferralNumber: 2,
        bonusAwardedToInviter: 50,
        createdAt: t,
      });
      tx.update(carolDb.collection("users").doc(USER_A_UID), {
        referralCount: 2,
        points: 100,
        updatedAt: t,
      });
      tx.update(carolDb.collection("users").doc(USER_C_UID), {
        referredByCode: "NOVAALIC",
        updatedAt: t,
      });
    })
  );

  const aliceSnap = await aliceDb.collection("users").doc(USER_A_UID).get();
  assert.equal(aliceSnap.data().referralCount, 2);
  assert.equal(aliceSnap.data().points, 100);
});
