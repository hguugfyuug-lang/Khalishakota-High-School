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

test("Unauthenticated user cannot read or write student profile or subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studyTasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studentName: "Rafiq",
      studentClass: 10,
      studyGroup: "HUMANITIES",
      targetGoal: "A_PLUS",
      dailyTargetHours: 6.0,
      sscYear: 2027,
      sscExamCount: 12,
      voiceEnabled: true,
      strictMode: true,
      streakDays: 0,
      totalStudyMinutes: 0,
      missedSessions: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated student can create, read, and partially update own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studentName: "তানভীর আহমেদ",
      studentClass: 10,
      studyGroup: "HUMANITIES",
      targetGoal: "A_PLUS",
      dailyTargetHours: 6.0,
      freeTimeSlot: "বিকাল ৪টা - রাত ১০টা",
      parentEmail: "parent@gmail.com",
      sscYear: 2027,
      sscExamCount: 12,
      voiceEnabled: true,
      strictMode: true,
      streakDays: 1,
      totalStudyMinutes: 45,
      missedSessions: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakDays: 2,
      totalStudyMinutes: 90,
      lifetimeMemory: "লক্ষ্য SSC 2027 এ A+ পাওয়া। ভূগোল ২য় অধ্যায় ভালো লেগেছে।",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is denied across profile, tasks, books, and examResults", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("studyTasks").doc("task_1").set({
      userId: BOB_UID,
      subjectName: "ভূগোল ও পরিবেশ",
      chapterTitle: "২য় অধ্যায়: মহাবিশ্ব",
      pageRange: "১২-২০",
      allocatedMinutes: 40,
      scheduledTime: "সন্ধ্যা ৬:০০",
      completedMinutes: 0,
      status: "PENDING",
      restBlock: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("studyTasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("examResults").get());
});

test("Owner can list and manage studyTasks, books, and examResults with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Empty list query succeeds without undefined property error
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("studyTasks").get());

  // Valid book create (no @DocumentId id key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_geo_10").set({
      userId: ALICE_UID,
      title: "ভূগোল ও পরিবেশ (নবম-দশম)",
      subjectName: "ভূগোল ও পরিবেশ",
      studentClass: 10,
      totalPages: 180,
      lastStudiedChapter: "২য় অধ্যায়",
      lastStudiedPage: 15,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject extra id field matching @DocumentId trap
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_bad").set({
      id: "book_bad",
      userId: ALICE_UID,
      title: "Bad Book",
      subjectName: "ইতিহাস",
      studentClass: 10,
      totalPages: 100,
      lastStudiedPage: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid exam result create & parentReportSent update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("examResults").doc("exam_1").set({
      userId: ALICE_UID,
      subjectName: "বাংলাদেশ ও বিশ্বপরিচয়",
      chapterTitle: "১ম অধ্যায়",
      examFrequency: "DAILY",
      questionType: "MIXED",
      obtainedMarks: 8.5,
      totalMarks: 10.0,
      teacherFeedback: "চমৎকার উত্তর লিখেছ!",
      parentReportSent: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("examResults").doc("exam_1").update({
      parentReportSent: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject obtainedMarks > totalMarks
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("examResults").doc("exam_bad").set({
      userId: ALICE_UID,
      subjectName: "ইতিহাস",
      chapterTitle: "১ম অধ্যায়",
      examFrequency: "DAILY",
      questionType: "MCQ",
      obtainedMarks: 15.0,
      totalMarks: 10.0,
      teacherFeedback: "Invalid",
      parentReportSent: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});
