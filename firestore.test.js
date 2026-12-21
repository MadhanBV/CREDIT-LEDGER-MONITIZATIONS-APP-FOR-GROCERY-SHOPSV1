const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_1";
const BOB_UID = "bob_shop_2";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function makeCustomer(overrides = {}) {
  return {
    name: "Ramesh Kumar",
    phone: "9876543210",
    place: "Rampur",
    creditLimit: 200000,
    openingDue: 50000,
    totalCredit: 0,
    totalPaid: 0,
    createdAt: new Date(Date.now() - 5000),
    archived: false,
    ...overrides,
  };
}

function makeEntry(customerId, overrides = {}) {
  return {
    customerId,
    type: "credit",
    amount: 20000,
    items: [{ name: "Rice", quantity: "2 kg", price: 12000 }],
    method: "",
    note: "",
    date: new Date(Date.now() - 2000),
    createdAt: new Date(Date.now() - 2000),
    cancelled: false,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_1")
      .set(makeCustomer())
  );
});

test("Shop profile: owner can create and update settings; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      shopName: "Lakshmi Stores",
      upiId: "lakshmi@upi",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      shopName: "Sri Lakshmi Stores",
      upiId: "srilakshmi@upi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ shopName: "Hacked" })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Full ledger flow: ₹500 opening, ₹200 credit, ₹300 payment, cancel payment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const custRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("customers")
    .doc("cust_ramesh");

  await assertSucceeds(custRef.set(makeCustomer({ openingDue: 50000 })));

  // Give ₹200 credit in batch
  const creditRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("entries")
    .doc("entry_1");
  const creditBatch = aliceDb.batch();
  creditBatch.set(creditRef, makeEntry("cust_ramesh", { type: "credit", amount: 20000 }));
  creditBatch.update(custRef, { totalCredit: 20000 });
  await assertSucceeds(creditBatch.commit());

  // Receive ₹300 payment in batch
  const payDate = new Date(Date.now() - 1500);
  const payRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("entries")
    .doc("entry_2");
  const payBatch = aliceDb.batch();
  payBatch.set(
    payRef,
    makeEntry("cust_ramesh", {
      type: "payment",
      amount: 30000,
      items: [],
      method: "cash",
      date: payDate,
    })
  );
  payBatch.update(custRef, { totalPaid: 30000, lastPaymentAt: payDate });
  await assertSucceeds(payBatch.commit());

  // Cancel payment in batch
  const cancelBatch = aliceDb.batch();
  cancelBatch.update(payRef, { cancelled: true });
  cancelBatch.update(custRef, { totalPaid: 0, lastPaymentAt: null });
  await assertSucceeds(cancelBatch.commit());

  // Cancelled entry cannot be un-cancelled or deleted
  await assertFails(payRef.update({ cancelled: false }));
  await assertFails(payRef.delete());
  await assertFails(custRef.delete());
});

test("Hide customer only when due is zero", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const custRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("customers")
    .doc("cust_due");

  await assertSucceeds(custRef.set(makeCustomer({ openingDue: 50000 })));
  await assertFails(custRef.update({ archived: true }));

  // Settle due to zero
  await assertSucceeds(custRef.update({ totalPaid: 50000 }));
  await assertSucceeds(custRef.update({ archived: true }));
});

test("Validation rejects bad IDs, extra fields, future createdAt, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const customersCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("customers");

  await assertSucceeds(customersCol.get());
  await assertSucceeds(customersCol.doc("cust_ok").set(makeCustomer()));

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    customersCol.doc("cust_extra").set(makeCustomer({ id: "cust_extra" }))
  );

  // Tampered future createdAt rejected
  await assertFails(
    customersCol
      .doc("cust_future")
      .set(makeCustomer({ createdAt: new Date(Date.now() + 120000) }))
  );

  // Orphaned entry for nonexistent customer rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("entry_orphan")
      .set(makeEntry("missing_cust"))
  );

  // Cross-user read/list/write rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_ok")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("entry_spoof")
      .set(makeEntry("cust_ok"))
  );
});
