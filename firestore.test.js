const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1001";
const TENANT_UID = "tenant_uid_2002";
const OTHER_UID = "other_uid_3003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validUser(uid, role = "TENANT") {
  return {
    uid,
    email: `${uid}@example.com`,
    fullName: "Aarav Sharma",
    phone: "9876543210",
    role,
    createdAt: nowPast(5000),
    updatedAt: nowPast(5000),
  };
}

function validProperty(ownerId = OWNER_UID, available = true) {
  return {
    ownerId,
    ownerName: "Meera Nair",
    ownerPhone: "9812345678",
    title: "Sunlit 2 BHK in Indiranagar",
    description: "Spacious corner flat with airy balcony and covered parking.",
    propertyType: "APARTMENT",
    bhk: 2,
    sizeSqFt: 1180,
    rentInr: 32000,
    depositInr: 100000,
    tenantPreference: "BOTH",
    locality: "Indiranagar",
    city: "Bengaluru",
    address: "12th Main Road, HAL 2nd Stage, Indiranagar",
    latitude: 12.9716,
    longitude: 77.6412,
    photoCount: 1,
    available,
    createdAt: nowPast(5000),
    updatedAt: nowPast(5000),
  };
}

function validBooking(propertyId = "prop_1") {
  return {
    propertyId,
    propertyTitle: "Sunlit 2 BHK in Indiranagar",
    propertyLocality: "Indiranagar",
    propertyRentInr: 32000,
    tenantId: TENANT_UID,
    tenantName: "Aarav Sharma",
    tenantPhone: "9876543210",
    ownerId: OWNER_UID,
    ownerName: "Meera Nair",
    visitDateIso: "2026-12-31",
    timeSlot: "10:00 AM - 11:00 AM",
    note: "Interested in immediate move-in.",
    status: "PENDING",
    createdAt: nowPast(3000),
    updatedAt: nowPast(3000),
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

test("Unauthenticated users are denied all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(TENANT_UID).get());
  await assertFails(db.collection("properties").where("available", "==", true).get());
  await assertFails(db.collection("bookings").where("tenantId", "==", TENANT_UID).get());
  await assertFails(db.collection("chats").where("participantIds", "array-contains", TENANT_UID).get());
});

test("User profile: owner-only PII isolation and validation", async () => {
  const tenantDb = testEnv.authenticatedContext(TENANT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(tenantDb.collection("users").doc(TENANT_UID).set(validUser(TENANT_UID, "TENANT")));
  await assertSucceeds(tenantDb.collection("users").doc(TENANT_UID).get());
  await assertFails(otherDb.collection("users").doc(TENANT_UID).get());
  await assertFails(otherDb.collection("users").get());

  // Invalid phone rejected
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      phone: "12345",
      updatedAt: nowPast(500),
    })
  );

  // Valid persona switch + phone update succeeds
  await assertSucceeds(
    tenantDb.collection("users").doc(TENANT_UID).update({
      role: "OWNER",
      phone: "9988776655",
      updatedAt: nowPast(500),
    })
  );

  // Extra ghost field rejected
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      isAdmin: true,
      updatedAt: nowPast(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      fullName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Properties: owner CRUD, tenant browse, unfiltered list denial", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const tenantDb = testEnv.authenticatedContext(TENANT_UID).firestore();

  await assertSucceeds(ownerDb.collection("properties").doc("prop_1").set(validProperty(OWNER_UID, true)));
  await assertSucceeds(ownerDb.collection("properties").doc("prop_hidden").set(validProperty(OWNER_UID, false)));

  // Tenant can query available properties only
  await assertSucceeds(tenantDb.collection("properties").where("available", "==", true).get());
  await assertFails(tenantDb.collection("properties").get());
  await assertFails(tenantDb.collection("properties").doc("prop_hidden").get());

  // Owner can query all their own listings
  await assertSucceeds(ownerDb.collection("properties").where("ownerId", "==", OWNER_UID).get());

  // Tenant cannot edit or delete owner listing
  await assertFails(tenantDb.collection("properties").doc("prop_1").update({ rentInr: 1000, updatedAt: nowPast(500) }));
  await assertFails(tenantDb.collection("properties").doc("prop_1").delete());

  // Reject invalid @DocumentId "id" field
  const badProp = { ...validProperty(OWNER_UID, true), id: "prop_bad" };
  await assertFails(ownerDb.collection("properties").doc("prop_bad").set(badProp));

  // Owner can upload compressed photo doc
  await assertSucceeds(
    ownerDb.collection("properties").doc("prop_1").collection("photos").doc("photo_0").set({
      propertyId: "prop_1",
      ownerId: OWNER_UID,
      sortIndex: 0,
      base64Jpeg: "aGVsbG8gd29ybGQgc2FtcGxl",
      createdAt: nowPast(2000),
    })
  );
  await assertSucceeds(
    tenantDb.collection("properties").doc("prop_1").collection("photos").doc("photo_0").get()
  );
  await assertFails(
    tenantDb.collection("properties").doc("prop_1").collection("photos").doc("photo_0").delete()
  );
});

test("Bookings: participant isolation and strict state transitions", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("properties").doc("prop_1").set(validProperty(OWNER_UID, true));
  });

  const tenantDb = testEnv.authenticatedContext(TENANT_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(tenantDb.collection("bookings").doc("book_1").set(validBooking("prop_1")));
  await assertFails(otherDb.collection("bookings").doc("book_1").get());
  await assertFails(tenantDb.collection("bookings").get());

  // Scoped queries match Kotlin repositories
  await assertSucceeds(tenantDb.collection("bookings").where("tenantId", "==", TENANT_UID).get());
  await assertSucceeds(ownerDb.collection("bookings").where("ownerId", "==", OWNER_UID).get());

  // Tenant cannot self-confirm
  await assertFails(
    tenantDb.collection("bookings").doc("book_1").update({
      status: "CONFIRMED",
      updatedAt: nowPast(500),
    })
  );

  // Owner confirms -> completes (terminal)
  await assertSucceeds(
    ownerDb.collection("bookings").doc("book_1").update({
      status: "CONFIRMED",
      updatedAt: nowPast(500),
    })
  );
  await assertSucceeds(
    ownerDb.collection("bookings").doc("book_1").update({
      status: "COMPLETED",
      updatedAt: nowPast(400),
    })
  );

  // Terminal state is locked
  await assertFails(
    ownerDb.collection("bookings").doc("book_1").update({
      status: "CANCELLED",
      updatedAt: nowPast(300),
    })
  );
});

test("Chats & messages: participant isolation and immutable history", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("properties").doc("prop_1").set(validProperty(OWNER_UID, true));
  });

  const tenantDb = testEnv.authenticatedContext(TENANT_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const chatId = `prop_1_${TENANT_UID}_${OWNER_UID}`;
  const participants = [TENANT_UID, OWNER_UID];

  await assertSucceeds(
    tenantDb.collection("chats").doc(chatId).set({
      propertyId: "prop_1",
      propertyTitle: "Sunlit 2 BHK in Indiranagar",
      propertyLocality: "Indiranagar",
      participantIds: participants,
      tenantId: TENANT_UID,
      tenantName: "Aarav Sharma",
      ownerId: OWNER_UID,
      ownerName: "Meera Nair",
      lastMessage: "Is this flat available next month?",
      lastSenderId: TENANT_UID,
      lastMessageAt: nowPast(2000),
      createdAt: nowPast(2000),
    })
  );

  await assertFails(otherDb.collection("chats").doc(chatId).get());
  await assertSucceeds(ownerDb.collection("chats").where("participantIds", "array-contains", OWNER_UID).get());

  await assertSucceeds(
    tenantDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      participantIds: participants,
      senderId: TENANT_UID,
      senderName: "Aarav Sharma",
      text: "Is this flat available next month?",
      sentAt: nowPast(1500),
    })
  );

  await assertSucceeds(
    ownerDb.collection("chats").doc(chatId).collection("messages").where("participantIds", "array-contains", OWNER_UID).get()
  );
  await assertFails(
    otherDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    otherDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    otherDb.collection("chats").doc(chatId).collection("messages").where("participantIds", "array-contains", TENANT_UID).get()
  );

  // Messages are immutable
  await assertFails(
    tenantDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").delete()
  );
});
