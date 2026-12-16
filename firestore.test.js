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

test("Multi-shop registry and shop subcollections: owner succeeds and cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").set({
      userId: ALICE_UID,
      shopId: "shop-1",
      shopName: "Al-Madina Electronics",
      ownerName: "Ali Raza",
      ownerPhone: "03001234567",
      loginEmail: "madina@gmail.com",
      passwordSalt: "abcd1234abcd1234",
      passwordHash: "v2$0123456789abcdef0123456789abcdef",
      currencySymbol: "Rs.",
      dbName: "electropos_shop_shop-1.db",
      active: true,
      subscriptionPlan: "SIX_MONTHS",
      planStartedAt: Date.now() - 1000,
      planExpiresAt: Date.now() + 15552000000,
      notes: "Main branch",
      clientUpdatedAt: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").update({
      active: false,
      subscriptionPlan: "TWELVE_MONTHS",
      planStartedAt: Date.now() - 500,
      planExpiresAt: Date.now() + 31536000000,
      clientUpdatedAt: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid subscriptionPlan enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").update({
      subscriptionPlan: "FREE_FOREVER_HACK",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").collection("products").doc("p-1").set({
      userId: ALICE_UID,
      uuid: "p-1",
      name: "Honda CD 70",
      category: "MOTORCYCLES",
      retailPrice: 157900,
      stockQty: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shops").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").collection("products").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").update({
      active: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Admin profile: owner create, update, list succeed; cross-user, ghost field, and createdAt mutation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_profile").doc("primary").set({
      userId: ALICE_UID,
      profileId: "primary",
      adminEmail: "za722461@gmail.com",
      passwordSalt: "salt1234salt1234",
      passwordHash: "v2$0123456789abcdef0123456789abcdef",
      clientUpdatedAt: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_profile").doc("primary").update({
      adminEmail: "admin.updated@gmail.com",
      clientUpdatedAt: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_profile").get()
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_profile").doc("primary").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_profile").doc("secondary").set({
      userId: ALICE_UID,
      profileId: "secondary",
      adminEmail: "bad@gmail.com",
      passwordSalt: "salt1234salt1234",
      passwordHash: "v2$0123456789abcdef0123456789abcdef",
      role: "SUPERADMIN",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("admin_profile").doc("primary").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("admin_profile").get());
});

test("Shopkeeper purchases, supplier_payments, and returns_warranty under shops/{shopId}: valid ops succeed, cross-user & invalid status fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const shopDoc = aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1");

  await assertSucceeds(
    shopDoc.collection("purchases").doc("pur-1").set({
      userId: ALICE_UID,
      uuid: "pur-1",
      invoiceNumber: "PUR-1001",
      supplierName: "Haier Wholesalers",
      totalAmount: 250000,
      paidAmount: 100000,
      paymentMethod: "BANK_TRANSFER",
      purchaseDate: Date.now() - 1000,
      notes: "10 Inverter ACs",
      createdBy: "Shop Owner",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    shopDoc.collection("purchases").doc("pur-1").update({
      paidAmount: 150000,
      notes: "Paid 50k extra",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    shopDoc.collection("supplier_payments").doc("sp-1").set({
      userId: ALICE_UID,
      uuid: "sp-1",
      supplierName: "Haier Wholesalers",
      amount: 50000,
      paymentMethod: "BANK_TRANSFER",
      reference: "TXN-8899",
      paymentDate: Date.now() - 500,
      recordedBy: "Shop Owner",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    shopDoc.collection("returns_warranty").doc("rw-1").set({
      userId: ALICE_UID,
      uuid: "rw-1",
      invoiceNumber: "INV-001",
      productName: "Dawlance Fridge",
      serialOrImei: "DWL-9901",
      customerName: "Ali Raza",
      claimType: "WARRANTY_CLAIM",
      condition: "DAMAGED",
      quantity: 1,
      refundAmount: 0,
      repairNotes: "Compressor check",
      status: "OPEN",
      handledBy: "Shop Owner",
      clientCreatedAt: Date.now() - 500,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    shopDoc.collection("returns_warranty").doc("rw-1").update({
      status: "RESOLVED",
      repairNotes: "Replaced relay",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject invalid ClaimStatus enum
  await assertFails(
    shopDoc.collection("returns_warranty").doc("rw-1").update({
      status: "INVALID_STATE",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject cross-user reads
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").collection("purchases").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shops").doc("shop-1").collection("returns_warranty").get()
  );
});

test("Global shop_directory: developer (verified za722461@gmail.com) manages shops; any device can get exact lookupId; non-developers & spoofed tokens fail", async () => {
  const DEV_UID = "dev_owner_001";
  const LOOKUP_ID = "a".repeat(64);
  const created = new Date(Date.now() - 5000);

  const devDb = testEnv
    .authenticatedContext(DEV_UID, { email: "za722461@gmail.com", email_verified: true })
    .firestore();
  const spoofedDevDb = testEnv
    .authenticatedContext("spoof_uid", { email: "za722461@gmail.com", email_verified: false })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const payload = {
    adminUid: DEV_UID,
    lookupId: LOOKUP_ID,
    shopId: "shop-global-1",
    shopName: "Karachi Electronics",
    ownerName: "Kamran",
    passwordSalt: "salt1234abcd5678",
    passwordHash: "v2$0123456789abcdef0123456789abcdef",
    currencySymbol: "Rs.",
    dbName: "electropos_shop_shop-global-1.db",
    active: true,
    subscriptionPlan: "TWELVE_MONTHS",
    planStartedAt: Date.now() - 1000,
    planExpiresAt: Date.now() + 31536000000,
    clientUpdatedAt: Date.now() - 1000,
    createdAt: created,
    updatedAt: created,
  };

  // Non-developer, unverified spoofed admin, and unauthenticated creates must fail
  await assertFails(spoofedDevDb.collection("shop_directory").doc(LOOKUP_ID).set({ ...payload, adminUid: "spoof_uid" }));
  await assertFails(aliceDb.collection("shop_directory").doc(LOOKUP_ID).set({ ...payload, adminUid: ALICE_UID }));
  await assertFails(unauthDb.collection("shop_directory").doc(LOOKUP_ID).set(payload));

  // Invalid lookupId format fails
  await assertFails(devDb.collection("shop_directory").doc("not-a-64-hex-id").set({ ...payload, lookupId: "not-a-64-hex-id" }));

  // Verified developer creates valid shop_directory entry
  await assertSucceeds(devDb.collection("shop_directory").doc(LOOKUP_ID).set(payload));

  // Exact-key get works on any shopkeeper device (unauthenticated or signed in), while collection list is strictly blocked for non-developers
  await assertSucceeds(unauthDb.collection("shop_directory").doc(LOOKUP_ID).get());
  await assertSucceeds(aliceDb.collection("shop_directory").doc(LOOKUP_ID).get());
  await assertFails(unauthDb.collection("shop_directory").get());
  await assertFails(aliceDb.collection("shop_directory").get());
  await assertSucceeds(devDb.collection("shop_directory").get());

  // Non-developers and spoofed admin cannot tamper with or delete shop status/package
  await assertFails(aliceDb.collection("shop_directory").doc(LOOKUP_ID).update({ active: true, subscriptionPlan: "LIFETIME", updatedAt: new Date(Date.now() - 200) }));
  await assertFails(spoofedDevDb.collection("shop_directory").doc(LOOKUP_ID).update({ active: false, updatedAt: new Date(Date.now() - 200) }));
  await assertFails(aliceDb.collection("shop_directory").doc(LOOKUP_ID).delete());

  // Verified developer updates package & suspends/reactivates shop, and cannot add ghost fields or mutate createdAt
  await assertSucceeds(
    devDb.collection("shop_directory").doc(LOOKUP_ID).update({
      active: false,
      subscriptionPlan: "SIX_MONTHS",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    devDb.collection("shop_directory").doc(LOOKUP_ID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(devDb.collection("shop_directory").doc(LOOKUP_ID).delete());
});



