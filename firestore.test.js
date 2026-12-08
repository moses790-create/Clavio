const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validProfilePayload(uid, overrides = {}) {
  const ts = pastTimestamp(10000);
  return {
    userId: uid,
    fullName: "Aarav Sharma",
    email: "aarav@college.edu.in",
    college: "Anna University",
    degreeDepartment: "B.E. Computer Science",
    semester: 5,
    planTier: "free",
    tutorQueriesUsed: 0,
    summariesUsed: 0,
    quizzesUsed: 0,
    lastResetDate: "2026-12-08",
    onboardingDone: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated users cannot read or write any Clavio collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("profiles").get());
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).collection("notes_vault").get()
  );
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).collection("exam_categories_units").get()
  );
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).collection("study_tasks").get()
  );
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).collection("quiz_history").get()
  );
});

test("Profile: owner can create free profile, update profile, enforce Free quota caps, and switch plan", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("profiles").doc(ALICE_UID);

  // Reject creating profile directly as pro (must start as free)
  await assertFails(profileRef.set(validProfilePayload(ALICE_UID, { planTier: "pro" })));

  // Reject ghost field / @DocumentId 'id' field
  await assertFails(
    profileRef.set({ ...validProfilePayload(ALICE_UID), id: ALICE_UID })
  );

  // Valid create
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Owner read succeeds; listing all profiles fails
  await assertSucceeds(profileRef.get());
  await assertFails(aliceDb.collection("profiles").get());

  // Update academic profile details
  await assertSucceeds(
    profileRef.update({
      fullName: "Aarav S.",
      college: "IIT Madras",
      degreeDepartment: "B.Tech Data Science",
      semester: 6,
      onboardingDone: true,
      updatedAt: pastTimestamp(2000),
    })
  );

  // Increment tutor queries within Free cap (5)
  await assertSucceeds(
    profileRef.update({
      tutorQueriesUsed: 5,
      summariesUsed: 2,
      quizzesUsed: 2,
      lastResetDate: "2026-12-08",
      updatedAt: pastTimestamp(1500),
    })
  );

  // Exceeding Free cap (6 tutor queries) MUST FAIL
  await assertFails(
    profileRef.update({
      tutorQueriesUsed: 6,
      lastResetDate: "2026-12-08",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Same-day decrement (cheating quota) MUST FAIL
  await assertFails(
    profileRef.update({
      tutorQueriesUsed: 0,
      lastResetDate: "2026-12-08",
      updatedAt: pastTimestamp(1000),
    })
  );

  // New day reset MUST SUCCEED
  await assertSucceeds(
    profileRef.update({
      tutorQueriesUsed: 1,
      summariesUsed: 0,
      quizzesUsed: 0,
      lastResetDate: "2026-12-09",
      updatedAt: pastTimestamp(800),
    })
  );

  // Upgrade to Pro and exceed Free cap MUST SUCCEED
  await assertSucceeds(
    profileRef.update({
      planTier: "pro",
      updatedAt: pastTimestamp(600),
    })
  );
  await assertSucceeds(
    profileRef.update({
      tutorQueriesUsed: 12,
      lastResetDate: "2026-12-09",
      updatedAt: pastTimestamp(400),
    })
  );

  // Immutable createdAt tamper MUST FAIL
  await assertFails(
    profileRef.update({
      createdAt: pastTimestamp(100),
      updatedAt: pastTimestamp(100),
    })
  );

  // Future timestamp tamper MUST FAIL
  await assertFails(
    profileRef.update({
      college: "Future College",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastTimestamp(10000);
    await db.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db
      .collection("profiles")
      .doc(ALICE_UID)
      .collection("exam_categories_units")
      .doc("unit_1")
      .set({
        userId: ALICE_UID,
        examCategory: "CAT 1",
        subjectName: "Operating Systems",
        unitNumber: 1,
        unitTitle: "Processes & Scheduling",
        examDate: "2026-12-20",
        syllabusTopics: "CPU scheduling, deadlocks",
        status: "in_progress",
        createdAt: ts,
        updatedAt: ts,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("profiles").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).collection("exam_categories_units").get()
  );
  await assertFails(
    bobDb
      .collection("profiles")
      .doc(ALICE_UID)
      .collection("exam_categories_units")
      .doc("unit_1")
      .delete()
  );
});

test("Subcollections: exam_categories_units, notes_vault, study_tasks, and quiz_history CRUD + bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("profiles").doc(ALICE_UID);
  const ts = pastTimestamp(10000);

  // 1. exam_categories_units
  const unitRef = base.collection("exam_categories_units").doc("unit_os_1");
  await assertSucceeds(
    unitRef.set({
      userId: ALICE_UID,
      examCategory: "CAT 1",
      subjectName: "Operating Systems",
      unitNumber: 1,
      unitTitle: "Process Management",
      examDate: "2026-12-22",
      syllabusTopics: "Threads, Semaphores, CPU Scheduling",
      status: "not_started",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(base.collection("exam_categories_units").get());
  await assertSucceeds(
    unitRef.update({
      status: "completed",
      updatedAt: pastTimestamp(2000),
    })
  );
  await assertFails(
    unitRef.update({
      status: "invalid_status",
      updatedAt: pastTimestamp(1000),
    })
  );

  // 2. notes_vault
  const noteRef = base.collection("notes_vault").doc("note_1");
  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      subjectName: "Operating Systems",
      unitTitle: "Process Management",
      title: "Round Robin Scheduling",
      content: "Each process gets a fixed time quantum q in cyclic order.",
      keyFormulas: "Turnaround Time = Completion - Arrival; Waiting Time = Turnaround - Burst",
      noteType: "ai_tutor",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(base.collection("notes_vault").get());
  await assertSucceeds(
    noteRef.update({
      title: "Round Robin & SJF Notes",
      updatedAt: pastTimestamp(2000),
    })
  );

  // 3. study_tasks
  const taskRef = base.collection("study_tasks").doc("task_1");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Solve 10 CPU scheduling numericals",
      subjectName: "Operating Systems",
      unitTitle: "Process Management",
      examCategory: "CAT 1",
      dueDate: "2026-12-18",
      priority: "high",
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(base.collection("study_tasks").get());
  await assertSucceeds(
    taskRef.update({
      completed: true,
      updatedAt: pastTimestamp(2000),
    })
  );

  // 4. quiz_history (immutable once created)
  const quizRef = base.collection("quiz_history").doc("quiz_1");
  await assertSucceeds(
    quizRef.set({
      userId: ALICE_UID,
      subjectName: "Operating Systems",
      unitTitle: "Process Management",
      totalQuestions: 2,
      correctAnswers: 1,
      scorePercent: 50,
      durationSeconds: 95,
      weakTopics: ["Banker's Algorithm"],
      questions: [
        {
          question: "Which scheduling algorithm prevents starvation?",
          options: ["FCFS", "SJF", "Priority without aging", "LIFO"],
          correctIndex: 0,
          selectedIndex: 0,
          explanation: "FCFS serves processes strictly in arrival order.",
          topic: "CPU Scheduling",
        },
        {
          question: "Banker's algorithm is used for?",
          options: ["Deadlock avoidance", "Paging", "Swapping", "Thrashing"],
          correctIndex: 0,
          selectedIndex: 1,
          explanation: "Banker's algorithm checks safe states to avoid deadlocks.",
          topic: "Banker's Algorithm",
        },
      ],
      createdAt: ts,
    })
  );
  await assertSucceeds(base.collection("quiz_history").get());

  // Updating an immutable quiz attempt MUST FAIL
  await assertFails(quizRef.update({ scorePercent: 100 }));

  // Owner deletes succeed
  await assertSucceeds(taskRef.delete());
  await assertSucceeds(noteRef.delete());
  await assertSucceeds(unitRef.delete());
  await assertSucceeds(quizRef.delete());
});
