const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_owner_456";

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

test("Unauthenticated user: cannot read or write any ElectroPOS collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-1").set({
      userId: ALICE_UID,
      uuid: "prod-1",
      name: "Samsung A55",
      category: "MOBILE_PHONES",
      retailPrice: 120000,
      stockQty: 5,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner: valid Kotlin product create, partial update, and list query succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-uuid-1").set({
      userId: ALICE_UID,
      uuid: "prod-uuid-1",
      name: "Gree T3 Inverter AC",
      category: "AIR_CONDITIONERS",
      brand: "Gree",
      modelNumber: "GS-18PITH11",
      barcode: "",
      serialOrImei: "GRE-18T3-7710",
      variations: "White / 1.5 Ton",
      purchasePrice: 145000,
      wholesalePrice: 155000,
      retailPrice: 165000,
      installmentPrice: 195000,
      stockQty: 13,
      minStockAlert: 3,
      warrantyMonths: 60,
      supplierName: "Gree Distributors",
      description: "Heat & Cool",
      clientUpdatedAt: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-uuid-1").update({
      stockQty: 12,
      clientUpdatedAt: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").get()
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-uuid-1").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field ("id" or unknown) on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-uuid-2").set({
      id: "prod-uuid-2",
      userId: ALICE_UID,
      uuid: "prod-uuid-2",
      name: "Ghost Field Product",
      category: "OTHER",
      retailPrice: 1000,
      stockQty: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod-uuid-3").set({
      userId: ALICE_UID,
      uuid: "prod-uuid-3",
      name: "Future Timestamp",
      category: "OTHER",
      retailPrice: 1000,
      stockQty: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Alice cannot read or modify Bob's shop data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("customers").doc("cust-bob").set({
      userId: BOB_UID,
      uuid: "cust-bob",
      name: "Bob Customer",
      mobile: "03001112233",
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").doc("cust-bob").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("customers").doc("cust-bob").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: sales, installment_contracts, installment_payments, suppliers, expenses, cashbook_entries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup-1").set({
      userId: ALICE_UID,
      uuid: "sup-1",
      name: "Alpha Electronics",
      phone: "03001234567",
      totalPurchased: 50000,
      totalPaid: 20000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale-1").set({
      userId: ALICE_UID,
      uuid: "sale-1",
      invoiceNumber: "INV-001",
      saleType: "CASH",
      customerName: "Ali Khan",
      customerPhone: "03009998877",
      subtotal: 45000,
      discountAmount: 0,
      grandTotal: 45000,
      paidAmount: 45000,
      remainingAmount: 0,
      totalCost: 40000,
      profitAmount: 5000,
      paymentMethod: "CASH",
      saleDate: Date.now() - 1000,
      cashierName: "Shop Owner",
      status: "COMPLETED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("installment_contracts").doc("con-1").set({
      userId: ALICE_UID,
      uuid: "con-1",
      invoiceNumber: "EMI-001",
      customerName: "Bilal Ahmed",
      customerFatherName: "Tariq",
      customerCnic: "35202-1234567-1",
      customerPhone: "03001234567",
      customerAddress: "Lahore",
      productName: "Honda CD 70",
      productBrand: "Honda",
      productModel: "CD70-2026",
      productSerialOrImei: "Engine: ENG123 | Chassis: CHS456",
      remainingAmount: 100000,
      totalPaidTowardInstallments: 0,
      numberOfInstallments: 10,
      frequency: "MONTHLY",
      installmentAmount: 10000,
      status: "ACTIVE",
      agreementDate: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("installment_contracts").doc("con-1").update({
      totalPaidTowardInstallments: 10000,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("installment_payments").doc("pay-1").set({
      userId: ALICE_UID,
      uuid: "pay-1",
      invoiceNumber: "EMI-001",
      receiptNumber: "RCP-001",
      customerName: "Bilal Ahmed",
      amountPaid: 10000,
      lateFeePaid: 0,
      paymentMethod: "CASH",
      paymentDate: Date.now() - 200,
      collectedBy: "Shop Owner",
      notes: "1st EMI",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp-1").set({
      userId: ALICE_UID,
      uuid: "exp-1",
      category: "SHOP_RENT",
      amount: 25000,
      description: "Monthly rent",
      paymentMethod: "CASH",
      expenseDate: Date.now() - 200,
      recordedBy: "Shop Owner",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cashbook_entries").doc("cb-1").set({
      userId: ALICE_UID,
      uuid: "cb-1",
      entryDate: Date.now() - 200,
      type: "CASH_IN",
      category: "CASH_SALE",
      debitAccount: "Cash",
      creditAccount: "Sales",
      amount: 45000,
      paymentMethod: "CASH",
      referenceId: "INV-001",
      description: "Cash sale",
      createdBy: "Shop Owner",
      createdAt: created,
      updatedAt: created,
    })
  );
});
