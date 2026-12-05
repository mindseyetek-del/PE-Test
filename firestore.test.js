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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("households").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      householdStatus: "INDIVIDUAL",
      employmentType: "SALARIED",
      incomeFrequency: "MONTHLY",
      salaryDay: 1,
      householdSize: 1,
      emergencyBufferPkr: 10000,
      preferredLanguage: "EN",
      notificationsEnabled: true,
      billRemindersEnabled: true,
      budgetAlertsEnabled: true,
      onboardingCompleted: true,
      planTier: "FREE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: owner create, partial update, cross-user denial, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ayesha Khan",
      email: "ayesha@example.pk",
      householdStatus: "FAMILY",
      employmentType: "SALARIED",
      incomeFrequency: "MONTHLY",
      salaryDay: 1,
      householdSize: 4,
      emergencyBufferPkr: 50000,
      preferredLanguage: "EN",
      notificationsEnabled: true,
      billRemindersEnabled: true,
      budgetAlertsEnabled: true,
      onboardingCompleted: true,
      planTier: "FREE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "UR",
      emergencyBufferPkr: 75000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Stolen", updatedAt: pastDate() }));
});

test("Accounts, Transactions, Budgets, Bills, SavingsGoals, AiMessages: Kotlin payloads & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Account
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set({
      userId: ALICE_UID,
      name: "Meezan Bank",
      accountType: "BANK",
      balancePkr: 145000,
      includedInSafeToSpend: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Transaction (no @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      title: "Imtiaz Super Market Groceries",
      amountPkr: 12500,
      categoryGroup: "HOUSEHOLD",
      category: "Groceries",
      paymentMethod: "DEBIT_CARD",
      accountId: "acc_1",
      merchant: "Imtiaz Super Market",
      dateEpochMs: Date.now() - 3600000,
      status: "CONFIRMED",
      essential: true,
      recurring: false,
      creditCardRepayment: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject @DocumentId `id` injection in transaction
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      id: "tx_bad",
      userId: ALICE_UID,
      type: "EXPENSE",
      title: "Bad TX",
      amountPkr: 500,
      categoryGroup: "HOUSEHOLD",
      category: "Groceries",
      paymentMethod: "CASH",
      accountId: "acc_1",
      dateEpochMs: Date.now(),
      status: "CONFIRMED",
      essential: true,
      recurring: false,
      creditCardRepayment: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Budget
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("bud_1").set({
      userId: ALICE_UID,
      name: "Monthly Groceries",
      category: "Groceries",
      period: "MONTHLY",
      limitPkr: 35000,
      alertThresholdPct: 75,
      carryForward: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bill
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set({
      userId: ALICE_UID,
      title: "LESCO Electricity Bill",
      category: "Electricity",
      expectedAmountPkr: 18500,
      actualPaidPkr: 0,
      dueDayOfMonth: 18,
      dueDateEpochMs: Date.now() + 86400000 * 5,
      frequency: "MONTHLY",
      paymentStatus: "UPCOMING",
      reminderDaysBefore: 3,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Mark bill paid via partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").update({
      actualPaidPkr: 18500,
      paymentStatus: "PAID",
      updatedAt: pastDate(1000),
    })
  );

  // Savings goal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings_goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Emergency Fund",
      targetAmountPkr: 300000,
      savedAmountPkr: 90000,
      monthlyContributionPkr: 20000,
      targetDateEpochMs: Date.now() + 86400000 * 300,
      priority: "HIGH",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // AI message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      content: "Kya main Rs. 45,000 ka phone le sakta hoon?",
      languageHint: "ROMAN_UR",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Subcollection list succeeds for owner (including empty/filtered) & fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savings_goals").get());
});

test("Household & Shared Items: owner create, invite lookup, member join without escalation, viewer restriction", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Alice creates household
  await assertSucceeds(
    aliceDb.collection("households").doc("hh_1").set({
      name: "Khan Family Home",
      ownerId: ALICE_UID,
      inviteCode: "KHAN2026",
      memberUids: [ALICE_UID],
      memberRoles: { [ALICE_UID]: "OWNER" },
      memberNames: { [ALICE_UID]: "Ayesha" },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invite lookup doc
  await assertSucceeds(
    aliceDb.collection("household_invites").doc("KHAN2026").set({
      householdId: "hh_1",
      householdName: "Khan Family Home",
      ownerId: ALICE_UID,
      createdAt: ts,
    })
  );

  // Unfiltered household list fails; filtered list succeeds for member
  await assertFails(aliceDb.collection("households").get());
  await assertSucceeds(aliceDb.collection("households").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(bobDb.collection("households").where("memberUids", "array-contains", ALICE_UID).get());

  // Bob cannot list invites (prevent enumeration), but can get exact invite code
  await assertFails(bobDb.collection("household_invites").get());
  await assertSucceeds(bobDb.collection("household_invites").doc("KHAN2026").get());

  // Bob cannot self-join as OWNER or tamper with Alice's role
  await assertFails(
    bobDb.collection("households").doc("hh_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberRoles: { [ALICE_UID]: "OWNER", [BOB_UID]: "OWNER" },
      memberNames: { [ALICE_UID]: "Ayesha", [BOB_UID]: "Bilal" },
      updatedAt: pastDate(1000),
    })
  );

  // Bob self-joins cleanly as MEMBER
  await assertSucceeds(
    bobDb.collection("households").doc("hh_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberRoles: { [ALICE_UID]: "OWNER", [BOB_UID]: "MEMBER" },
      memberNames: { [ALICE_UID]: "Ayesha", [BOB_UID]: "Bilal" },
      updatedAt: pastDate(1000),
    })
  );

  // Alice adds shared household item
  await assertSucceeds(
    aliceDb.collection("households").doc("hh_1").collection("shared_items").doc("item_1").set({
      householdId: "hh_1",
      createdByUid: ALICE_UID,
      createdByName: "Ayesha",
      itemType: "BILL",
      title: "SNGPL Gas Bill",
      category: "Gas",
      amountPkr: 4800,
      targetAmountPkr: 0,
      paid: false,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob (MEMBER) can list filtered shared_items & mark paid; Charlie (non-member) is denied
  await assertSucceeds(
    bobDb.collection("households").doc("hh_1").collection("shared_items")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("households").doc("hh_1").collection("shared_items").doc("item_1").update({
      paid: true,
      updatedAt: pastDate(500),
    })
  );
  // Charlie (non-member) cannot read item_1, query Alice's items, or list unfiltered
  await assertFails(
    charlieDb.collection("households").doc("hh_1").collection("shared_items").doc("item_1").get()
  );
  await assertFails(
    charlieDb.collection("households").doc("hh_1").collection("shared_items")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("households").doc("hh_1").collection("shared_items").get()
  );

  // Owner (Alice) demotes Bob to VIEWER -> Bob can no longer update shared_items
  await assertSucceeds(
    aliceDb.collection("households").doc("hh_1").update({
      memberRoles: { [ALICE_UID]: "OWNER", [BOB_UID]: "VIEWER" },
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    bobDb.collection("households").doc("hh_1").collection("shared_items").doc("item_1").update({
      paid: false,
      updatedAt: pastDate(100),
    })
  );
});
