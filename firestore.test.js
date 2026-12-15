const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "manager_alice_001";
const BOB_UID = "manager_bob_002";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/classes`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/comandas`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/workouts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/assessments`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/students/stu_1`).set({
      userId: ALICE_UID,
      name: "Intruso",
      phone: "",
      email: "",
      modality: "MUSCULACAO",
      planName: "Mensal",
      monthlyFeeCents: 14900,
      status: "ATIVO",
      dueDay: 10,
      checkInsCount: 0,
      notes: "",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Students: valid Kotlin create, partial update, check-in increment & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).set({
      userId: ALICE_UID,
      name: "Mariana Silva",
      phone: "11999990000",
      email: "mariana@treinandobem.com",
      modality: "FUNCIONAL",
      planName: "Trimestral Performance",
      monthlyFeeCents: 18900,
      status: "ATIVO",
      dueDay: 5,
      checkInsCount: 0,
      notes: "Foco em mobilidade de ombro",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List works even on empty or populated subcollection
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/students`).get());

  // Partial check-in update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).update({
      checkInsCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Partial status update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).update({
      status: "PENDENTE",
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject ghost @DocumentId 'id' field on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_2`).set({
      id: "stu_2",
      userId: ALICE_UID,
      name: "Carlos",
      phone: "",
      email: "",
      modality: "MUSCULACAO",
      planName: "Mensal",
      monthlyFeeCents: 12000,
      status: "ATIVO",
      dueDay: 10,
      checkInsCount: 0,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_future`).set({
      userId: ALICE_UID,
      name: "Futuro",
      phone: "",
      email: "",
      modality: "CROSS",
      planName: "Mensal",
      monthlyFeeCents: 20000,
      status: "ATIVO",
      dueDay: 10,
      checkInsCount: 0,
      notes: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation: Bob cannot read or write Alice's students
  await assertFails(bobDb.doc(`users/${ALICE_UID}/students/stu_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/students/stu_1`).update({
      status: "INATIVO",
      updatedAt: pastDate(200),
    })
  );
});

test("Classes, Transactions, Workouts & Assessments: valid writes and bounds enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Class with reservations & waitlist
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/classes/cls_1`).set({
      userId: ALICE_UID,
      title: "Treino Funcional Avançado",
      modality: "FUNCIONAL",
      instructor: "Prof. Lucas",
      dayOfWeek: "SEG",
      timeSlot: "07:00",
      room: "Arena Turf",
      wodDescription: "EMOM 20' Kettlebell + Remo",
      enrolledCount: 1,
      maxCapacity: 2,
      reservedStudentNames: ["Mariana Silva"],
      waitlistStudentNames: [],
      classStatus: "AGENDADA",
      createdAt: created,
      updatedAt: created,
    })
  );
  // Reserve second spot + instructor raises capacity
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/classes/cls_1`).update({
      reservedStudentNames: ["Mariana Silva", "Pedro Henrique"],
      waitlistStudentNames: ["Carla Souza"],
      enrolledCount: 2,
      maxCapacity: 3,
      classStatus: "EM_ANDAMENTO",
      updatedAt: pastDate(700),
    })
  );
  // Capacity overflow rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/classes/cls_1`).update({
      enrolledCount: 20,
      updatedAt: pastDate(500),
    })
  );

  // Transaction
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set({
      userId: ALICE_UID,
      title: "Mensalidade Mariana",
      category: "MENSALIDADE",
      type: "RECEITA",
      amountCents: 18900,
      status: "PENDENTE",
      paymentMethod: "PIX",
      studentName: "Mariana Silva",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).update({
      status: "PAGO",
      paymentMethod: "CARTAO",
      updatedAt: pastDate(500),
    })
  );

  // Workout
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workouts/wk_1`).set({
      userId: ALICE_UID,
      title: "Hipertrofia A - Superiores",
      studentName: "Mariana Silva",
      modality: "HIPERTROFIA",
      level: "INTERMEDIARIO",
      exercisesText: "Supino Inclinado 4x10\nPuxada Frontal 4x12\nElevação Lateral 3x15",
      durationMinutes: 55,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Assessment
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/assessments/as_1`).set({
      userId: ALICE_UID,
      studentName: "Mariana Silva",
      weightKg: 64.5,
      heightCm: 168.0,
      bodyFatPercent: 21.4,
      waistCm: 71.0,
      notes: "Excelente evolução de composição corporal",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Comandas: terminal state locking once FECHADA", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/comandas/cmd_1`).set({
      userId: ALICE_UID,
      studentName: "Pedro Henrique",
      itemsSummary: "1x Água com gás, 1x Dose Whey",
      itemsCount: 2,
      totalCents: 2200,
      status: "ABERTA",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Add item while ABERTA
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/comandas/cmd_1`).update({
      itemsSummary: "1x Água com gás, 1x Dose Whey, 1x Barra Proteica",
      itemsCount: 3,
      totalCents: 3500,
      updatedAt: pastDate(2000),
    })
  );

  // Close comanda
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/comandas/cmd_1`).update({
      status: "FECHADA",
      updatedAt: pastDate(1000),
    })
  );

  // Subsequent modification rejected (terminal state locked)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/comandas/cmd_1`).update({
      totalCents: 0,
      itemsCount: 1,
      itemsSummary: "Alterado",
      updatedAt: pastDate(500),
    })
  );
});
