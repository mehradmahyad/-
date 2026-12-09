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

test("Unauthenticated user cannot read or write expenses, budgets, or shopping items", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/budgets`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/shopping_items`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/shopping_items`).doc("shop_1").set({
      userId: ALICE_UID,
      jalaliYearMonth: "1405-09",
      name: "برنج",
      estimatedPrice: 800000,
      bought: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, partially update, and delete expenses matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const expRef = aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1");

  await assertSucceeds(
    expRef.set({
      userId: ALICE_UID,
      title: "خرید میوه و سبزی",
      amount: 320000,
      category: "GROCERY",
      jalaliYearMonth: "1405-09",
      jalaliDay: 18,
      expenseTimestampMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).get()
  );

  await assertSucceeds(
    expRef.update({
      title: "خرید میوه و سبزی از تره‌بار",
      note: "شامل سیب و پرتقال",
      amount: 350000,
      receiptFileName: "receipt_1733750000.jpg",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(expRef.delete());
});

test("Owner can create, toggle, and delete shopping_items; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const shopRef = aliceDb.collection(`users/${ALICE_UID}/shopping_items`).doc("shop_1");

  await assertSucceeds(
    shopRef.set({
      userId: ALICE_UID,
      jalaliYearMonth: "1405-09",
      name: "روغن مایع",
      estimatedPrice: 180000,
      bought: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    shopRef.update({
      bought: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/shopping_items`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/shopping_items`).doc("shop_1").delete());

  // Invalid negative price or ghost field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shopping_items`).doc("shop_bad").set({
      userId: ALICE_UID,
      jalaliYearMonth: "1405-09",
      name: "نان",
      estimatedPrice: -10,
      bought: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(shopRef.delete());
});

test("Owner can create and update MonthlyBudget documents keyed by jalaliYearMonth", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const budgetRef = aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("1405-09");

  await assertSucceeds(
    budgetRef.set({
      userId: ALICE_UID,
      jalaliYearMonth: "1405-09",
      limitAmount: 20000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    budgetRef.update({
      limitAmount: 25000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
