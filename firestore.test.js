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
const ADMIN_UID = "director_admin_1";
const ADMIN_EMAIL = "sozdat488@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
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

test("Unauthenticated user: denied across products, users, cart, favorites, orders, admins", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").where("published", "==", true).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(unauth.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("admins").doc(ADMIN_UID).get());
});

test("Email spoofing test: unverified admin email cannot write products or list all orders", async () => {
  const spoofed = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(
    spoofed.collection("products").doc("prod_1").set({
      name: "Spoof Product",
      shortSpec: "100ml",
      categoryId: "veterinary",
      priceSum: 50000,
      rating: 5.0,
      reviewCount: 1,
      stockCount: 10,
      sellerName: "Fake",
      unitLabel: "1 dona",
      origin: "UZ",
      season: "Yil davomida",
      description: "Test",
      usageTips: "Test",
      visualStyle: "FERTILIZER_BOTTLE",
      flashDeal: false,
      published: true,
      createdBy: "spoof_uid",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(spoofed.collection("orders").get());
});

test("Products: verified admin can create/update/delete; regular user can only list published products", async () => {
  const past = new Date(Date.now() - 5000);
  const admin = adminDb();
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    admin.collection("products").doc("vet_introvit_pro").set({
      name: "Introvit A+D3+E",
      shortSpec: "100 ml flakon",
      categoryId: "veterinary",
      priceSum: 92000,
      oldPriceSum: 115000,
      rating: 5.0,
      reviewCount: 184,
      stockCount: 36,
      sellerName: "AgroVet Pharma",
      unitLabel: "100 ml flakon",
      origin: "Niderlandiya",
      season: "Yil davomida",
      description: "Vitamin kompleksi",
      usageTips: "100 kg vaznga 2-3 ml",
      badge: "VET HIT",
      visualStyle: "FERTILIZER_BOTTLE",
      flashDeal: true,
      published: true,
      createdBy: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered published query succeeds for Alice; unfiltered list fails
  await assertSucceeds(alice.collection("products").where("published", "==", true).get());
  await assertFails(alice.collection("products").get());

  // Regular user cannot create, update, or delete products
  await assertFails(alice.collection("products").doc("vet_introvit_pro").update({ priceSum: 1, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(alice.collection("products").doc("vet_introvit_pro").delete());

  // Admin partial update preserving createdAt/createdBy succeeds; shadow field or future timestamp fails
  await assertSucceeds(
    admin.collection("products").doc("vet_introvit_pro").update({
      priceSum: 95000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    admin.collection("products").doc("vet_introvit_pro").update({
      priceSum: 95000,
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    admin.collection("products").doc("vet_introvit_pro").update({
      priceSum: 95000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(admin.collection("products").doc("vet_introvit_pro").delete());
});

test("Users PII & subcollections: strict owner isolation and no shadow/role fields", async () => {
  const past = new Date(Date.now() - 5000);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Azizbek Karimov",
      phone: "+998901234567",
      region: "Toshkent",
      address: "Chilonzor 5-uy",
      farmType: "Issiqxona",
      bonusPoints: 12500,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Shadow/role injection rejected
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob",
      phone: "+998901112233",
      region: "Samarqand",
      address: "Markaz",
      farmType: "Chorva",
      bonusPoints: 0,
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user PII read/list rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());

  // Cart & favorites subcollections
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("cart").doc("vet_introvit_pro").set({
      userId: ALICE_UID,
      productId: "vet_introvit_pro",
      quantity: 2,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("cart").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("favorites").doc("vet_introvit_pro").set({
      userId: ALICE_UID,
      productId: "vet_introvit_pro",
      createdAt: past,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favorites").get());
});

test("Orders: buyer creates own order, queries own orders; admin updates status", async () => {
  const past = new Date(Date.now() - 5000);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = adminDb();

  await assertSucceeds(
    alice.collection("orders").doc("order_1").set({
      userId: ALICE_UID,
      orderNumber: "AV-100201",
      itemsSummary: "Introvit x 2",
      itemCount: 2,
      totalSum: 184000,
      deliveryAddress: "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
      paymentMethod: "Naqd / Admin bilan kelishish",
      status: "Yangi buyurtma",
      customerName: "Azizbek",
      customerPhone: "+998901234567",
      gpsLocation: "40.29812, 71.97814",
      nasiya: false,
      nasiyaFullName: "",
      nasiyaPhone: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Nasiya order missing F.I.Sh. / phone is rejected; complete Nasiya order succeeds
  await assertFails(
    alice.collection("orders").doc("order_nasiya_bad").set({
      userId: ALICE_UID,
      orderNumber: "AV-100202",
      itemsSummary: "BioGumus x 1",
      itemCount: 1,
      totalSum: 95000,
      deliveryAddress: "Quvasoy",
      paymentMethod: "Nasiya (0% foizsiz)",
      status: "Yangi buyurtma",
      customerName: "Azizbek",
      customerPhone: "+998901234567",
      gpsLocation: "",
      nasiya: true,
      nasiyaFullName: "",
      nasiyaPhone: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("orders").doc("order_nasiya_ok").set({
      userId: ALICE_UID,
      orderNumber: "AV-100203",
      itemsSummary: "BioGumus x 1",
      itemCount: 1,
      totalSum: 95000,
      deliveryAddress: "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
      paymentMethod: "Nasiya (0% foizsiz)",
      status: "Yangi buyurtma",
      customerName: "Karimov Azizbek Valiyevich",
      customerPhone: "+998901234567",
      gpsLocation: "40.29812, 71.97814",
      nasiya: true,
      nasiyaFullName: "Karimov Azizbek Valiyevich",
      nasiyaPhone: "+998901234567",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Buyer filtered query succeeds; unfiltered query fails for non-admin
  await assertSucceeds(alice.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("orders").get());

  // Cross-user read/update rejected
  await assertFails(bob.collection("orders").doc("order_1").get());
  await assertFails(bob.collection("orders").doc("order_1").update({ status: "Yetkazildi", updatedAt: new Date(Date.now() - 1000) }));

  // Non-admin cannot set status directly to Yetkazildi
  await assertFails(alice.collection("orders").doc("order_1").update({ status: "Yetkazildi", updatedAt: new Date(Date.now() - 1000) }));

  // Admin can list all orders and update status (including cancellation)
  await assertSucceeds(admin.collection("orders").get());
  await assertSucceeds(
    admin.collection("orders").doc("order_1").update({
      status: "Tasdiqlandi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    admin.collection("orders").doc("order_nasiya_ok").update({
      status: "Bekor qilindi",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Buyer can no longer cancel after status left 'Yangi buyurtma'
  await assertFails(
    alice.collection("orders").doc("order_1").update({
      status: "Bekor qilindi",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Multi-vendor sellers: 5% consent required, Director approves, seller edits ONLY own products", async () => {
  const past = new Date(Date.now() - 5000);
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const admin = adminDb();

  // Official product created by admin
  await assertSucceeds(
    admin.collection("products").doc("official_item").set({
      name: "Rasmiy Urug",
      shortSpec: "1 kg",
      categoryId: "harvest",
      priceSum: 100000,
      rating: 5.0,
      reviewCount: 1,
      stockCount: 10,
      sellerName: "AligarAgroVet",
      sellerId: ADMIN_UID,
      unitLabel: "1 kg",
      origin: "Quvasoy",
      season: "Bahor",
      description: "Rasmiy",
      usageTips: "Yo'riqnoma",
      visualStyle: "TOMATO_HARVEST_3D",
      flashDeal: false,
      published: true,
      createdBy: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Seller application without accepting 5% fee rule must fail
  await assertFails(
    alice.collection("sellerRequests").doc(ALICE_UID).set({
      userId: ALICE_UID,
      ownerName: "Alisher Valiyev",
      marketName: "Quvasoy Agro Market",
      marketAddress: "Quvasoy shahri, Sufon krugi",
      phone: "+998901112233",
      shopImageBase64: "",
      acceptedFeeRule: false,
      status: "Kutilmoqda",
      adminNote: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid seller application succeeds
  await assertSucceeds(
    alice.collection("sellerRequests").doc(ALICE_UID).set({
      userId: ALICE_UID,
      ownerName: "Alisher Valiyev",
      marketName: "Quvasoy Agro Market",
      marketAddress: "Quvasoy shahri, Sufon krugi",
      phone: "+998901112233",
      shopImageBase64: "data:image/jpeg;base64,/9j/4AAQ",
      acceptedFeeRule: true,
      status: "Kutilmoqda",
      adminNote: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice cannot self-approve or create product before approval
  await assertFails(
    alice.collection("sellerRequests").doc(ALICE_UID).update({
      status: "Tasdiqlandi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("products").doc("alice_prod_1").set({
      name: "Alice Urug",
      shortSpec: "1 kg",
      categoryId: "seeds",
      priceSum: 50000,
      rating: 5.0,
      reviewCount: 0,
      stockCount: 5,
      sellerName: "Quvasoy Agro Market",
      sellerId: ALICE_UID,
      unitLabel: "1 kg",
      origin: "Farg'ona",
      season: "Bahor",
      description: "Yangi urug'",
      usageTips: "Suv bilan",
      visualStyle: "SEEDS_PACK",
      imageBase64: "data:image/jpeg;base64,/9j/4AAQ",
      flashDeal: false,
      published: true,
      createdBy: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Director approves Alice's shop
  await assertSucceeds(admin.collection("sellerRequests").get());
  await assertSucceeds(
    admin.collection("sellerRequests").doc(ALICE_UID).update({
      status: "Tasdiqlandi",
      adminNote: "Tasdiqlandi, 5% ulush kelishildi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Alice can create, update, and delete HER OWN product
  await assertSucceeds(
    alice.collection("products").doc("alice_prod_1").set({
      name: "Alice Urug",
      shortSpec: "1 kg",
      categoryId: "seeds",
      priceSum: 50000,
      rating: 5.0,
      reviewCount: 0,
      stockCount: 5,
      sellerName: "Quvasoy Agro Market",
      sellerId: ALICE_UID,
      unitLabel: "1 kg",
      origin: "Farg'ona",
      season: "Bahor",
      description: "Yangi urug'",
      usageTips: "Suv bilan",
      visualStyle: "SEEDS_PACK",
      imageBase64: "data:image/jpeg;base64,/9j/4AAQ",
      flashDeal: false,
      published: true,
      createdBy: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    alice.collection("products").doc("alice_prod_1").update({
      priceSum: 55000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice CANNOT edit or delete Director's official product; Bob cannot touch Alice's product
  await assertFails(
    alice.collection("products").doc("official_item").update({
      priceSum: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(alice.collection("products").doc("official_item").delete());
  await assertFails(bob.collection("products").doc("alice_prod_1").delete());

  // Alice CAN delete her own product
  await assertSucceeds(alice.collection("products").doc("alice_prod_1").delete());

  // Order with 5% platformFeeSum & sellerIds succeeds
  await assertSucceeds(
    bob.collection("orders").doc("ord_fee_test").set({
      userId: BOB_UID,
      orderNumber: "AV-200300",
      itemsSummary: "Alice Urug x 2",
      itemCount: 2,
      totalSum: 100000,
      platformFeeSum: 5000,
      sellerIds: [ALICE_UID],
      deliveryAddress: "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
      paymentMethod: "Qabul qilishda naqd pul",
      status: "Yangi buyurtma",
      customerName: "Bob",
      customerPhone: "+998909998877",
      gpsLocation: "",
      nasiya: false,
      nasiyaFullName: "",
      nasiyaPhone: "",
      createdAt: past,
      updatedAt: past,
    })
  );
});
