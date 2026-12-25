const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PASSENGER_UID = "passenger_101";
const DRIVER_UID = "driver_202";
const OTHER_UID = "other_303";
const ADMIN_EMAIL = "munwarhayyat987@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(ms = 2000) {
  return new Date(Date.now() - ms);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(PASSENGER_UID).get());
  await assertFails(unauth.collection("rides").get());
  await assertFails(unauth.collection("app_settings").doc("global").get());
  await assertFails(unauth.collection("drivers").doc(DRIVER_UID).get());
});

test("User profile registration blocks self-assigning ADMIN and cross-user reads", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Ali Khan",
      phoneNumber: "+923001234567",
      role: "PASSENGER",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      ratingSum: 5.0,
      ratingCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-assign ADMIN
  await assertFails(
    passengerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      fullName: "Fake Admin",
      phoneNumber: "+923001234568",
      role: "ADMIN",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Another user cannot read passenger PII
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(otherDb.collection("users").doc(PASSENGER_UID).get());
  await assertFails(otherDb.collection("users").get());
});

test("Only verified admin email can access app_settings write and approve drivers", async () => {
  const ts = nowPast(5000);
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const settings = {
    appName: "MAS Rides",
    tagline: "Your Ride, Your Way.",
    announcementText: "Welcome to Lahore launch",
    bannerVisible: true,
    commissionPercent: 15.0,
    minFarePkr: 100,
    maxFarePkr: 15000,
    bikePerKmPkr: 25,
    autoPerKmPkr: 45,
    minBookingDistanceKm: 0.5,
    passengerRegistrationEnabled: true,
    driverRegistrationEnabled: true,
    driverApprovalRequired: true,
    bikeEnabled: true,
    autoEnabled: true,
    bookingsEnabled: true,
    maintenanceMode: false,
    emergencyStop: false,
    notificationsEnabled: true,
    defaultLanguage: "en",
    operatingHours: "00:00 - 23:59",
    serviceCities: "Lahore, Karachi, Islamabad, Rawalpindi",
    updatedAt: ts,
  };

  await assertFails(spoofedAdminDb.collection("app_settings").doc("global").set(settings));
  await assertSucceeds(realAdminDb.collection("app_settings").doc("global").set(settings));
});

test("Driver cannot self-approve or go online before admin approval", async () => {
  const ts = nowPast(5000);
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).set({
      driverId: DRIVER_UID,
      fullName: "Usman Tariq",
      phoneNumber: "+923211234567",
      cnicNumber: "35202-1234567-1",
      licenseNumber: "LHR-99881",
      licenseExpiry: "2029-12-31",
      vehicleCategory: "BIKE",
      vehicleRegNumber: "LEB-4421",
      vehicleModel: "Honda CD 70",
      vehicleColor: "Black",
      verificationStatus: "SUBMITTED",
      online: false,
      currentLat: 31.5204,
      currentLng: 74.3587,
      totalRides: 0,
      completedRides: 0,
      cancelledRides: 0,
      rejectedRequests: 0,
      totalDistanceKm: 0,
      totalGrossFarePkr: 0,
      totalEarningsPkr: 0,
      totalCommissionPkr: 0,
      paidCommissionPkr: 0,
      remainingCommissionPkr: 0,
      ratingSum: 5.0,
      ratingCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot go online while SUBMITTED
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: nowPast(1000),
    })
  );

  // Cannot self-approve
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: nowPast(1000),
    })
  );

  // Admin approves driver
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: nowPast(1000),
    })
  );

  // Now approved driver can go online
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: nowPast(500),
    })
  );
});

test("Ride lifecycle enforces state machine and 15% commission ledger creation", async () => {
  const ts = nowPast(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("drivers").doc(DRIVER_UID).set({
      driverId: DRIVER_UID,
      fullName: "Usman Tariq",
      phoneNumber: "+923211234567",
      cnicNumber: "35202-1234567-1",
      licenseNumber: "LHR-99881",
      licenseExpiry: "2029-12-31",
      vehicleCategory: "AUTO",
      vehicleRegNumber: "LEA-8890",
      vehicleModel: "Sazgar Auto",
      vehicleColor: "Yellow",
      verificationStatus: "APPROVED",
      online: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();

  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_1").set({
      rideCode: "MAS-1001",
      passengerId: PASSENGER_UID,
      passengerName: "Ali Khan",
      passengerPhone: "+923001234567",
      driverId: "",
      driverName: "",
      driverVehicleReg: "",
      vehicleCategory: "AUTO",
      pickupAddress: "Liberty Market, Lahore",
      pickupLat: 31.5117,
      pickupLng: 74.3422,
      destinationAddress: "Packages Mall, Lahore",
      destinationLat: 31.4673,
      destinationLng: 74.3551,
      distanceKm: 6.8,
      estimatedMinutes: 18,
      proposedFarePkr: 1000,
      agreedFarePkr: 0,
      commissionRateSnapshot: 15.0,
      commissionAmountPkr: 0,
      driverEarningPkr: 0,
      paymentMethod: "CASH",
      paymentStatus: "PENDING",
      status: "REQUESTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Driver cannot complete an unstarted ride
  await assertFails(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      updatedAt: nowPast(2000),
    })
  );

  // Driver sends offer
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").collection("offers").doc("offer_1").set({
      rideId: "ride_1",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      driverName: "Usman Tariq",
      driverRating: 4.9,
      vehicleCategory: "AUTO",
      vehicleModel: "Sazgar Auto",
      vehicleRegNumber: "LEA-8890",
      etaMinutes: 4,
      offeredFarePkr: 1000,
      status: "PENDING",
      createdAt: nowPast(4000),
      updatedAt: nowPast(4000),
    })
  );

  // Passenger confirms driver offer
  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_1").update({
      driverId: DRIVER_UID,
      driverName: "Usman Tariq",
      driverVehicleReg: "LEA-8890",
      agreedFarePkr: 1000,
      commissionRateSnapshot: 15.0,
      commissionAmountPkr: 150,
      driverEarningPkr: 850,
      status: "DRIVER_ASSIGNED",
      updatedAt: nowPast(3000),
    })
  );

  // Driver cannot complete directly from DRIVER_ASSIGNED (must START first)
  await assertFails(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      actualDurationMinutes: 17,
      commissionRateSnapshot: 15.0,
      commissionAmountPkr: 150,
      driverEarningPkr: 850,
      updatedAt: nowPast(1500),
    })
  );

  // Driver starts ride
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "STARTED",
      driverLat: 31.5117,
      driverLng: 74.3422,
      updatedAt: nowPast(2000),
    })
  );

  // Driver completes ride
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      actualDurationMinutes: 17,
      commissionRateSnapshot: 15.0,
      commissionAmountPkr: 150,
      driverEarningPkr: 850,
      driverLat: 31.4673,
      driverLng: 74.3551,
      updatedAt: nowPast(1000),
    })
  );

  // Commission ledger creation succeeds
  await assertSucceeds(
    driverDb.collection("commission_transactions").doc("ride_1").set({
      rideId: "ride_1",
      rideCode: "MAS-1001",
      driverId: DRIVER_UID,
      driverName: "Usman Tariq",
      grossFarePkr: 1000,
      commissionRateSnapshot: 15.0,
      commissionAmountPkr: 150,
      driverEarningPkr: 850,
      paymentMethod: "CASH",
      status: "ACCRUED",
      createdAt: nowPast(500),
    })
  );
});
