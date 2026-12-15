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
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/partner_attendances`).get());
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
      enrollmentCode: "TB-1001",
      enrollmentDate: "14/12/2026",
      cpf: "123.456.789-00",
      birthDate: "12/05/1994",
      address: "Rua das Flores, 240",
      emergencyContact: "João Silva (11 98888-1111)",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List works even on empty or populated subcollection
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/students`).get());

  // Full student contact/enrollment update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).update({
      name: "Mariana Silva Costa",
      phone: "11999990001",
      email: "mariana.costa@treinandobem.com",
      modality: "FUNCIONAL",
      planName: "Anual VIP",
      monthlyFeeCents: 19900,
      status: "ATIVO",
      dueDay: 10,
      notes: "Liberada para treinos avançados",
      enrollmentCode: "TB-1001",
      enrollmentDate: "14/12/2026",
      cpf: "123.456.789-00",
      birthDate: "12/05/1994",
      address: "Av. Paulista, 1000",
      emergencyContact: "João Silva (11 98888-1111)",
      updatedAt: pastDate(2000),
    })
  );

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

  // Transaction with dueDate, competenceMonth, notes + settle + full edit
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
      dueDate: "05/12/2026",
      competenceMonth: "12/2026",
      notes: "Cobrança gerada automaticamente",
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
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).update({
      title: "Mensalidade 12/2026 - Mariana Silva",
      category: "MENSALIDADE",
      type: "RECEITA",
      amountCents: 19900,
      status: "PAGO",
      paymentMethod: "PIX",
      studentName: "Mariana Silva",
      dueDate: "05/12/2026",
      competenceMonth: "12/2026",
      notes: "Reajuste anual aplicado",
      updatedAt: pastDate(200),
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

test("RBAC: rafaelkamp@gmail.com Master Admin, Admin Sem Financeiro, Professor, and Aluno", async () => {
  const RAFAEL_UID = "rafael_master_uid";
  const rafaelDb = testEnv.authenticatedContext(RAFAEL_UID, {
    email: "rafaelkamp@gmail.com",
    email_verified: true,
  }).firestore();
  const adminOpsDb = testEnv.authenticatedContext("ops_uid", {
    email: "ops@treinandobem.com",
    email_verified: true,
  }).firestore();
  const profDb = testEnv.authenticatedContext("prof_uid", {
    email: "prof@treinandobem.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext("aluno_uid", {
    email: "aluno@treinandobem.com",
    email_verified: true,
  }).firestore();

  const created = pastDate(10000);

  // 1. Master Admin registers all 4 role profiles
  await assertSucceeds(
    rafaelDb.doc("studio_users/rafaelkamp@gmail.com").set({
      email: "rafaelkamp@gmail.com",
      displayName: "Rafael Kamp",
      role: "ADMIN_TOTAL",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "",
      createdByEmail: "rafaelkamp@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    rafaelDb.doc("studio_users/ops@treinandobem.com").set({
      email: "ops@treinandobem.com",
      displayName: "Maria Admin",
      role: "ADMIN_SEM_FINANCEIRO",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "",
      createdByEmail: "rafaelkamp@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    rafaelDb.doc("studio_users/prof@treinandobem.com").set({
      email: "prof@treinandobem.com",
      displayName: "Prof. Lucas",
      role: "PROFESSOR",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "",
      createdByEmail: "rafaelkamp@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    rafaelDb.doc("studio_users/aluno@treinandobem.com").set({
      email: "aluno@treinandobem.com",
      displayName: "Ana Aluna",
      role: "ALUNO",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "Ana Aluna",
      createdByEmail: "rafaelkamp@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin cannot be deleted or demoted
  await assertFails(rafaelDb.doc("studio_users/rafaelkamp@gmail.com").delete());
  await assertFails(
    rafaelDb.doc("studio_users/rafaelkamp@gmail.com").update({
      role: "ALUNO",
      updatedAt: pastDate(500),
    })
  );

  // Seed sample student, class, workout, and transaction in Rafael's workspace
  await assertSucceeds(
    rafaelDb.doc(`users/${RAFAEL_UID}/students/st_1`).set({
      userId: RAFAEL_UID,
      name: "Ana Aluna",
      phone: "11999998888",
      email: "aluno@treinandobem.com",
      modality: "FUNCIONAL",
      planName: "Mensal",
      monthlyFeeCents: 18000,
      status: "ATIVO",
      dueDay: 10,
      checkInsCount: 0,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    rafaelDb.doc(`users/${RAFAEL_UID}/classes/cl_1`).set({
      userId: RAFAEL_UID,
      title: "Funcional 18h",
      modality: "FUNCIONAL",
      instructor: "Prof. Lucas",
      dayOfWeek: "TER",
      timeSlot: "18:00",
      room: "Arena",
      wodDescription: "Circuito",
      enrolledCount: 0,
      maxCapacity: 10,
      reservedStudentNames: [],
      waitlistStudentNames: [],
      classStatus: "AGENDADA",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    rafaelDb.doc(`users/${RAFAEL_UID}/transactions/tx_secret`).set({
      userId: RAFAEL_UID,
      title: "Mensalidade Ana",
      category: "MENSALIDADE",
      type: "RECEITA",
      amountCents: 18000,
      status: "PAGO",
      paymentMethod: "PIX",
      studentName: "Ana Aluna",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 2. ADMIN_SEM_FINANCEIRO: can manage students & classes, DENIED on finance & studio_users write
  await assertSucceeds(adminOpsDb.collection(`users/${RAFAEL_UID}/students`).get());
  await assertFails(adminOpsDb.collection(`users/${RAFAEL_UID}/transactions`).get());
  await assertFails(adminOpsDb.collection(`users/${RAFAEL_UID}/comandas`).get());
  await assertFails(
    adminOpsDb.doc("studio_users/ops@treinandobem.com").update({
      role: "ADMIN_TOTAL",
      updatedAt: pastDate(400),
    })
  );

  // 3. PROFESSOR: can read students & record check-in, create workout, DENIED creating students or reading finance
  await assertSucceeds(
    profDb.doc(`users/${RAFAEL_UID}/students/st_1`).update({
      checkInsCount: 1,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    profDb.doc(`users/${RAFAEL_UID}/workouts/wk_prof`).set({
      userId: RAFAEL_UID,
      title: "Treino Funcional A",
      studentName: "Ana Aluna",
      modality: "FUNCIONAL",
      level: "INTERMEDIARIO",
      exercisesText: "Agachamento 3x12",
      durationMinutes: 45,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(profDb.collection(`users/${RAFAEL_UID}/transactions`).get());
  await assertFails(
    profDb.doc(`users/${RAFAEL_UID}/students/st_new`).set({
      userId: RAFAEL_UID,
      name: "Intruso",
      phone: "",
      email: "",
      modality: "MUSCULACAO",
      planName: "Mensal",
      monthlyFeeCents: 15000,
      status: "ATIVO",
      dueDay: 10,
      checkInsCount: 0,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 4. ALUNO: can reserve class spot & read workouts, DENIED students, finance, or editing capacity
  await assertSucceeds(studentDb.collection(`users/${RAFAEL_UID}/classes`).get());
  await assertSucceeds(studentDb.collection(`users/${RAFAEL_UID}/workouts`).get());
  await assertSucceeds(
    studentDb.doc(`users/${RAFAEL_UID}/classes/cl_1`).update({
      reservedStudentNames: ["Ana Aluna"],
      waitlistStudentNames: [],
      enrolledCount: 1,
      maxCapacity: 10,
      classStatus: "AGENDADA",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    studentDb.doc(`users/${RAFAEL_UID}/classes/cl_1`).update({
      reservedStudentNames: ["Ana Aluna"],
      waitlistStudentNames: [],
      enrolledCount: 1,
      maxCapacity: 50,
      classStatus: "AGENDADA",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(studentDb.collection(`users/${RAFAEL_UID}/students`).get());
  await assertFails(studentDb.collection(`users/${RAFAEL_UID}/transactions`).get());
});

test("Self-registration: new user creates ALUNO profile, cannot escalate, and admin sees & promotes them", async () => {
  const RAFAEL_UID = "rafael_master_uid";
  const NEW_USER_UID = "novo_cadastro_uid";
  const rafaelDb = testEnv.authenticatedContext(RAFAEL_UID, {
    email: "rafaelkamp@gmail.com",
    email_verified: true,
  }).firestore();
  const newUserDb = testEnv.authenticatedContext(NEW_USER_UID, {
    email: "novo.cadastro@gmail.com",
    email_verified: true,
  }).firestore();
  const created = pastDate(10000);

  // New user CANNOT self-register directly as PROFESSOR or ADMIN_TOTAL
  await assertFails(
    newUserDb.doc("studio_users/novo.cadastro@gmail.com").set({
      email: "novo.cadastro@gmail.com",
      displayName: "Novo Cadastro",
      role: "PROFESSOR",
      active: true,
      studioOwnerUid: NEW_USER_UID,
      linkedStudentName: "Novo Cadastro",
      createdByEmail: "novo.cadastro@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // New user CANNOT register under someone else's studioOwnerUid or email
  await assertFails(
    newUserDb.doc("studio_users/novo.cadastro@gmail.com").set({
      email: "novo.cadastro@gmail.com",
      displayName: "Novo Cadastro",
      role: "ALUNO",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "Novo Cadastro",
      createdByEmail: "novo.cadastro@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // New user CAN self-register strictly as ALUNO with own UID
  await assertSucceeds(
    newUserDb.doc("studio_users/novo.cadastro@gmail.com").set({
      email: "novo.cadastro@gmail.com",
      displayName: "Novo Cadastro",
      role: "ALUNO",
      active: true,
      studioOwnerUid: NEW_USER_UID,
      linkedStudentName: "Novo Cadastro",
      createdByEmail: "novo.cadastro@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // New user CANNOT self-promote via update
  await assertFails(
    newUserDb.doc("studio_users/novo.cadastro@gmail.com").update({
      role: "ADMIN_TOTAL",
      studioOwnerUid: RAFAEL_UID,
      updatedAt: pastDate(500),
    })
  );

  // Master Admin lists studio_users and sees the new registration
  const listSnap = await assertSucceeds(rafaelDb.collection("studio_users").get());
  const found = listSnap.docs.some((d) => d.id === "novo.cadastro@gmail.com");
  if (!found) {
    throw new Error("Admin did not see newly self-registered user in studio_users list");
  }

  // Master Admin promotes new user to PROFESSOR and binds them to RAFAEL_UID workspace
  await assertSucceeds(
    rafaelDb.doc("studio_users/novo.cadastro@gmail.com").update({
      displayName: "Prof. Novo Cadastro",
      role: "PROFESSOR",
      active: true,
      studioOwnerUid: RAFAEL_UID,
      linkedStudentName: "",
      updatedAt: pastDate(300),
    })
  );

  // Promoted user can now list classes in Rafael's studio workspace
  await assertSucceeds(newUserDb.collection(`users/${RAFAEL_UID}/classes`).get());
});

test("Partner attendances: valid create, settlement update, RBAC isolation & bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/partner_attendances/pa_1`).set({
      userId: ALICE_UID,
      providerName: "Ana Paula Silva",
      serviceType: "MASSOTERAPIA",
      clientName: "Mariana Costa",
      serviceDate: "15/12/2026",
      competenceMonth: "12/2026",
      timeSlot: "14:00",
      roomOrSpace: "Sala Massoterapia",
      grossAmountCents: 15000,
      studioSharePercent: 30,
      studioFeeCents: 4500,
      settlementStatus: "PENDENTE",
      notes: "Liberação miofascial",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/partner_attendances`).get());

  // Settle attendance
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/partner_attendances/pa_1`).update({
      settlementStatus: "ACERTADO",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid serviceType
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/partner_attendances/pa_bad`).set({
      userId: ALICE_UID,
      providerName: "Ana Paula Silva",
      serviceType: "INVALID_TYPE",
      clientName: "Mariana Costa",
      serviceDate: "15/12/2026",
      competenceMonth: "12/2026",
      timeSlot: "14:00",
      roomOrSpace: "Sala Massoterapia",
      grossAmountCents: 15000,
      studioSharePercent: 30,
      studioFeeCents: 4500,
      settlementStatus: "PENDENTE",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/partner_attendances`).get());
});
