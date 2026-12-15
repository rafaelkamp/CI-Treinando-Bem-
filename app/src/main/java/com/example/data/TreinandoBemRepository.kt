package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TreinandoBemRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    private fun requireWorkspaceUid(workspaceOwnerUid: String): String {
        requireUserId()
        return workspaceOwnerUid.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Espaço de trabalho inválido.")
    }

    // --- AUTH & RBAC SESSION ---

    suspend fun resolveUserSession(
        uid: String,
        email: String,
        displayName: String
    ): Result<ResolvedSession> {
        val emailLower = email.trim().lowercase()
        val fallbackName = displayName.trim()
            .ifEmpty { emailLower.substringBefore("@").ifEmpty { "Usuário" } }
            .take(80)
            .ifEmpty { "Usuário" }

        return try {
            require(uid.isNotBlank()) { "Sessão de autenticação inválida." }

            if (emailLower == MASTER_ADMIN_EMAIL) {
                val masterName = displayName.trim().ifEmpty { "Rafael Kamp" }.take(80)
                val docRef = db.collection("studio_users").document(MASTER_ADMIN_EMAIL)
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "email" to MASTER_ADMIN_EMAIL,
                            "displayName" to masterName,
                            "role" to UserRole.ADMIN_TOTAL.name,
                            "active" to true,
                            "studioOwnerUid" to uid,
                            "linkedStudentName" to "",
                            "createdByEmail" to MASTER_ADMIN_EMAIL,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val needsSync = existing.getString("studioOwnerUid") != uid ||
                        existing.getString("role") != UserRole.ADMIN_TOTAL.name ||
                        existing.getBoolean("active") != true
                    if (needsSync) {
                        docRef.update(
                            mapOf(
                                "displayName" to (existing.getString("displayName")?.takeIf { it.isNotBlank() } ?: masterName),
                                "role" to UserRole.ADMIN_TOTAL.name,
                                "active" to true,
                                "studioOwnerUid" to uid,
                                "linkedStudentName" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                return Result.success(
                    ResolvedSession(
                        currentUid = uid,
                        currentEmail = MASTER_ADMIN_EMAIL,
                        displayName = masterName,
                        workspaceOwnerUid = uid,
                        role = UserRole.ADMIN_TOTAL,
                        linkedStudentName = "",
                        isMasterAdmin = true,
                        isActive = true
                    )
                )
            }

            if (emailLower.isNotBlank() && EMAIL_DOC_REGEX.matches(emailLower)) {
                val docRef = db.collection("studio_users").document(emailLower)
                val snapshot = docRef.get().await()
                if (snapshot.exists()) {
                    return Result.success(snapshotToSession(snapshot, uid, emailLower, fallbackName))
                }

                // Novo cadastro com Google: registra automaticamente como ALUNO no diretório para o administrador visualizar e promover
                docRef.set(
                    mapOf(
                        "email" to emailLower,
                        "displayName" to fallbackName,
                        "role" to UserRole.ALUNO.name,
                        "active" to true,
                        "studioOwnerUid" to uid,
                        "linkedStudentName" to fallbackName,
                        "createdByEmail" to emailLower,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                ResolvedSession(
                    currentUid = uid,
                    currentEmail = emailLower,
                    displayName = fallbackName,
                    workspaceOwnerUid = uid,
                    role = UserRole.ALUNO,
                    linkedStudentName = fallbackName,
                    isMasterAdmin = false,
                    isActive = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "studio_users/$emailLower")
            Result.failure(e)
        }
    }

    fun observeUserSession(
        uid: String,
        email: String,
        displayName: String
    ): Flow<Result<ResolvedSession>> = flow {
        val initial = resolveUserSession(uid = uid, email = email, displayName = displayName)
        emit(initial)
        if (initial.isFailure) return@flow

        val emailLower = email.trim().lowercase()
        val fallbackName = displayName.trim()
            .ifEmpty { emailLower.substringBefore("@").ifEmpty { "Usuário" } }
            .take(80)
            .ifEmpty { "Usuário" }

        if (emailLower.isBlank() || !EMAIL_DOC_REGEX.matches(emailLower)) return@flow

        val path = "studio_users/$emailLower"
        emitAll(
            db.collection("studio_users")
                .document(emailLower)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        Result.success(snapshotToSession(snapshot, uid, emailLower, fallbackName))
                    } else {
                        Result.success(
                            ResolvedSession(
                                currentUid = uid,
                                currentEmail = emailLower,
                                displayName = fallbackName,
                                workspaceOwnerUid = uid,
                                role = UserRole.ALUNO,
                                linkedStudentName = fallbackName,
                                isMasterAdmin = false,
                                isActive = true
                            )
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(Result.failure(exceptionToLog ?: error))
                }
        )
    }

    private fun snapshotToSession(
        snapshot: DocumentSnapshot,
        uid: String,
        emailLower: String,
        fallbackName: String
    ): ResolvedSession {
        val studioUser = snapshot.toObject(StudioUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val isMaster = emailLower == MASTER_ADMIN_EMAIL
        val assignedRole = if (isMaster) {
            UserRole.ADMIN_TOTAL
        } else {
            UserRole.fromRaw(studioUser?.role ?: UserRole.ALUNO.name)
        }
        val ownerUid = studioUser?.studioOwnerUid?.takeIf { it.isNotBlank() } ?: uid
        val resolvedName = studioUser?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
        return ResolvedSession(
            currentUid = uid,
            currentEmail = emailLower,
            displayName = resolvedName,
            workspaceOwnerUid = ownerUid,
            role = assignedRole,
            linkedStudentName = if (isMaster) "" else studioUser?.linkedStudentName.orEmpty(),
            isMasterAdmin = isMaster,
            isActive = if (isMaster) true else (studioUser?.active ?: true)
        )
    }

    fun observeStudioUsers(): Flow<List<StudioUser>> = flow {
        val path = "studio_users"
        emitAll(
            db.collection("studio_users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudioUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStudioUser(
        studioUser: StudioUser,
        actorEmail: String,
        workspaceOwnerUid: String
    ): Result<Unit> {
        val emailLower = studioUser.email.trim().lowercase()
        val docPath = "studio_users/$emailLower"
        return try {
            val uid = requireWorkspaceUid(workspaceOwnerUid)
            require(EMAIL_DOC_REGEX.matches(emailLower)) {
                "Informe um e-mail válido para vincular o acesso."
            }
            val cleanName = studioUser.displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Informe o nome do usuário." }

            val targetRole = if (emailLower == MASTER_ADMIN_EMAIL) {
                UserRole.ADMIN_TOTAL
            } else {
                UserRole.fromRaw(studioUser.role)
            }
            val targetActive = if (emailLower == MASTER_ADMIN_EMAIL) true else studioUser.active
            val linkedStudent = studioUser.linkedStudentName.trim().take(80)

            val docRef = db.collection("studio_users").document(emailLower)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val targetOwnerUid = if (emailLower == MASTER_ADMIN_EMAIL) {
                    existing.getString("studioOwnerUid")?.takeIf { it.isNotBlank() } ?: uid
                } else {
                    uid
                }
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "role" to targetRole.name,
                        "active" to targetActive,
                        "studioOwnerUid" to targetOwnerUid,
                        "linkedStudentName" to linkedStudent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val creator = actorEmail.trim().lowercase().ifEmpty { MASTER_ADMIN_EMAIL }.take(128)
                docRef.set(
                    mapOf(
                        "email" to emailLower,
                        "displayName" to cleanName,
                        "role" to targetRole.name,
                        "active" to targetActive,
                        "studioOwnerUid" to uid,
                        "linkedStudentName" to linkedStudent,
                        "createdByEmail" to creator,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudioUser(emailKey: String): Result<Unit> {
        val cleanKey = emailKey.trim().lowercase()
        val docPath = "studio_users/$cleanKey"
        return try {
            requireUserId()
            require(cleanKey.isNotBlank()) { "E-mail inválido." }
            require(cleanKey != MASTER_ADMIN_EMAIL) {
                "O administrador principal ($MASTER_ADMIN_EMAIL) não pode ser removido."
            }
            db.collection("studio_users").document(cleanKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- WORKSPACE COLLECTIONS ---

    private fun <T> observeUserCollection(
        workspaceOwnerUid: String,
        collectionName: String,
        orderField: String,
        direction: Query.Direction = Query.Direction.DESCENDING,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        require(workspaceOwnerUid.isNotBlank()) { "UID inválido para observação." }
        val path = "users/$workspaceOwnerUid/$collectionName"
        emitAll(
            db.collection("users")
                .document(workspaceOwnerUid)
                .collection(collectionName)
                .orderBy(orderField, direction)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStudents(workspaceOwnerUid: String): Flow<List<Student>> =
        observeUserCollection(workspaceOwnerUid, "students", "updatedAt", Query.Direction.DESCENDING, Student::class.java)

    fun observeClasses(workspaceOwnerUid: String): Flow<List<GymClass>> =
        observeUserCollection(workspaceOwnerUid, "classes", "timeSlot", Query.Direction.ASCENDING, GymClass::class.java)

    fun observeTransactions(workspaceOwnerUid: String): Flow<List<FinancialTransaction>> =
        observeUserCollection(workspaceOwnerUid, "transactions", "createdAt", Query.Direction.DESCENDING, FinancialTransaction::class.java)

    fun observeComandas(workspaceOwnerUid: String): Flow<List<Comanda>> =
        observeUserCollection(workspaceOwnerUid, "comandas", "updatedAt", Query.Direction.DESCENDING, Comanda::class.java)

    fun observeWorkouts(workspaceOwnerUid: String): Flow<List<WorkoutPlan>> =
        observeUserCollection(workspaceOwnerUid, "workouts", "updatedAt", Query.Direction.DESCENDING, WorkoutPlan::class.java)

    fun observeAssessments(workspaceOwnerUid: String): Flow<List<PhysicalAssessment>> =
        observeUserCollection(workspaceOwnerUid, "assessments", "createdAt", Query.Direction.DESCENDING, PhysicalAssessment::class.java)

    fun observePartnerAttendances(workspaceOwnerUid: String): Flow<List<PartnerServiceAttendance>> =
        observeUserCollection(workspaceOwnerUid, "partner_attendances", "createdAt", Query.Direction.DESCENDING, PartnerServiceAttendance::class.java)

    // --- STUDENTS ---

    suspend fun saveStudent(workspaceOwnerUid: String, student: Student): Result<Unit> {
        val isNew = student.id.isBlank()
        var docPath = "users/$workspaceOwnerUid/students"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanName = student.name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Informe o nome do aluno." }
            val cleanPlan = student.planName.trim().ifEmpty { "Plano Mensal" }.take(60)
            val fee = student.monthlyFeeCents.coerceIn(0L, 10_000_000L)
            val due = student.dueDay.coerceIn(1L, 31L)

            val colRef = db.collection("users").document(ownerUid).collection("students")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                val autoCode = student.enrollmentCode.trim()
                    .ifEmpty { "TB-${docRef.id.take(5).uppercase()}" }
                    .take(24)
                val payload = mapOf(
                    "userId" to ownerUid,
                    "name" to cleanName,
                    "phone" to student.phone.trim().take(30),
                    "email" to student.email.trim().take(100),
                    "modality" to Modality.fromRaw(student.modality).name,
                    "planName" to cleanPlan,
                    "monthlyFeeCents" to fee,
                    "status" to StudentStatus.fromRaw(student.status).name,
                    "dueDay" to due,
                    "checkInsCount" to student.checkInsCount.coerceIn(0L, 100_000L),
                    "notes" to student.notes.trim().take(400),
                    "enrollmentCode" to autoCode,
                    "enrollmentDate" to student.enrollmentDate.trim().take(20),
                    "cpf" to student.cpf.trim().take(20),
                    "birthDate" to student.birthDate.trim().take(20),
                    "address" to student.address.trim().take(160),
                    "emergencyContact" to student.emergencyContact.trim().take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(student.id)
                docPath = docRef.path
                val cleanCode = student.enrollmentCode.trim()
                    .ifEmpty { "TB-${student.id.take(5).uppercase()}" }
                    .take(24)
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to student.phone.trim().take(30),
                        "email" to student.email.trim().take(100),
                        "modality" to Modality.fromRaw(student.modality).name,
                        "planName" to cleanPlan,
                        "monthlyFeeCents" to fee,
                        "status" to StudentStatus.fromRaw(student.status).name,
                        "dueDay" to due,
                        "notes" to student.notes.trim().take(400),
                        "enrollmentCode" to cleanCode,
                        "enrollmentDate" to student.enrollmentDate.trim().take(20),
                        "cpf" to student.cpf.trim().take(20),
                        "birthDate" to student.birthDate.trim().take(20),
                        "address" to student.address.trim().take(160),
                        "emergencyContact" to student.emergencyContact.trim().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudentStatus(
        workspaceOwnerUid: String,
        studentId: String,
        status: StudentStatus
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/students/$studentId"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(studentId.isNotBlank())
            val docRef = db.collection("users").document(ownerUid).collection("students").document(studentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordStudentCheckIn(workspaceOwnerUid: String, student: Student): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/students/${student.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(student.id.isNotBlank())
            val docRef = db.collection("users").document(ownerUid).collection("students").document(student.id)
            docPath = docRef.path
            val nextCount = (student.checkInsCount + 1L).coerceAtMost(100_000L)
            docRef.update(
                mapOf(
                    "checkInsCount" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(
        workspaceOwnerUid: String,
        collectionName: String,
        docId: String
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/$collectionName/$docId"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(docId.isNotBlank())
            val docRef = db.collection("users").document(ownerUid).collection(collectionName).document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CLASSES ---

    suspend fun saveGymClass(workspaceOwnerUid: String, gymClass: GymClass): Result<Unit> {
        val isNew = gymClass.id.isBlank()
        var docPath = "users/$workspaceOwnerUid/classes"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanTitle = gymClass.title.trim().take(80)
            val cleanInstructor = gymClass.instructor.trim().take(60)
            val cleanTime = gymClass.timeSlot.trim().take(20)
            require(cleanTitle.isNotEmpty()) { "Informe o nome da aula." }
            require(cleanInstructor.isNotEmpty()) { "Informe o professor/treinador." }
            require(cleanTime.isNotEmpty()) { "Informe o horário." }
            val minRequiredCap = maxOf(1L, gymClass.enrolledCount, gymClass.reservedStudentNames.size.toLong())
            val maxCap = gymClass.maxCapacity.coerceIn(minRequiredCap, 200L)
            val enrolled = gymClass.enrolledCount.coerceIn(0L, maxCap)
            val status = ClassStatus.fromRaw(gymClass.classStatus).name

            val colRef = db.collection("users").document(ownerUid).collection("classes")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to ownerUid,
                        "title" to cleanTitle,
                        "modality" to Modality.fromRaw(gymClass.modality).name,
                        "instructor" to cleanInstructor,
                        "dayOfWeek" to DayOfWeekBr.fromRaw(gymClass.dayOfWeek).name,
                        "timeSlot" to cleanTime,
                        "room" to gymClass.room.trim().take(40),
                        "wodDescription" to gymClass.wodDescription.trim().take(500),
                        "enrolledCount" to enrolled,
                        "maxCapacity" to maxCap,
                        "reservedStudentNames" to gymClass.reservedStudentNames.take(200),
                        "waitlistStudentNames" to gymClass.waitlistStudentNames.take(100),
                        "classStatus" to status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(gymClass.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "modality" to Modality.fromRaw(gymClass.modality).name,
                        "instructor" to cleanInstructor,
                        "dayOfWeek" to DayOfWeekBr.fromRaw(gymClass.dayOfWeek).name,
                        "timeSlot" to cleanTime,
                        "room" to gymClass.room.trim().take(40),
                        "wodDescription" to gymClass.wodDescription.trim().take(500),
                        "maxCapacity" to maxCap,
                        "classStatus" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateClassEnrollment(
        workspaceOwnerUid: String,
        gymClass: GymClass,
        delta: Long
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/classes/${gymClass.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(gymClass.id.isNotBlank())
            val nextEnrolled = (gymClass.enrolledCount + delta).coerceIn(0L, gymClass.maxCapacity)
            val docRef = db.collection("users").document(ownerUid).collection("classes").document(gymClass.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enrolledCount" to nextEnrolled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reserveSpotInClass(
        workspaceOwnerUid: String,
        gymClass: GymClass,
        studentName: String,
        matchedStudent: Student?
    ): Result<Boolean> {
        var docPath = "users/$workspaceOwnerUid/classes/${gymClass.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(gymClass.id.isNotBlank())
            val cleanName = studentName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Informe o nome do aluno para reservar." }
            require(gymClass.classStatus != ClassStatus.CANCELADA.name) { "Esta aula foi cancelada." }
            require(gymClass.reservedStudentNames.none { it.equals(cleanName, ignoreCase = true) }) {
                "$cleanName já possui vaga reservada nesta turma."
            }
            require(gymClass.waitlistStudentNames.none { it.equals(cleanName, ignoreCase = true) }) {
                "$cleanName já está na lista de espera desta turma."
            }

            val userRoot = db.collection("users").document(ownerUid)
            val classRef = userRoot.collection("classes").document(gymClass.id)
            docPath = classRef.path

            val hasSpot = gymClass.enrolledCount < gymClass.maxCapacity &&
                gymClass.reservedStudentNames.size.toLong() < gymClass.maxCapacity

            val batch = db.batch()
            if (hasSpot) {
                val updatedReserved = (gymClass.reservedStudentNames + cleanName).take(200)
                val nextEnrolled = maxOf(gymClass.enrolledCount + 1L, updatedReserved.size.toLong())
                    .coerceAtMost(gymClass.maxCapacity)
                batch.update(
                    classRef,
                    mapOf(
                        "reservedStudentNames" to updatedReserved,
                        "waitlistStudentNames" to gymClass.waitlistStudentNames,
                        "enrolledCount" to nextEnrolled,
                        "maxCapacity" to gymClass.maxCapacity,
                        "classStatus" to ClassStatus.fromRaw(gymClass.classStatus).name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (matchedStudent != null && matchedStudent.id.isNotBlank()) {
                    val studentRef = userRoot.collection("students").document(matchedStudent.id)
                    batch.update(
                        studentRef,
                        mapOf(
                            "checkInsCount" to (matchedStudent.checkInsCount + 1L).coerceAtMost(100_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val updatedWaitlist = (gymClass.waitlistStudentNames + cleanName).take(100)
                batch.update(
                    classRef,
                    mapOf(
                        "reservedStudentNames" to gymClass.reservedStudentNames,
                        "waitlistStudentNames" to updatedWaitlist,
                        "enrolledCount" to gymClass.enrolledCount,
                        "maxCapacity" to gymClass.maxCapacity,
                        "classStatus" to ClassStatus.fromRaw(gymClass.classStatus).name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(hasSpot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelReservationInClass(
        workspaceOwnerUid: String,
        gymClass: GymClass,
        studentName: String
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/classes/${gymClass.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(gymClass.id.isNotBlank())
            val wasReserved = gymClass.reservedStudentNames.any { it.equals(studentName, ignoreCase = true) }
            val nextReserved = gymClass.reservedStudentNames.filterNot { it.equals(studentName, ignoreCase = true) }.toMutableList()
            val nextWaitlist = gymClass.waitlistStudentNames.filterNot { it.equals(studentName, ignoreCase = true) }.toMutableList()

            var nextEnrolled = if (wasReserved) {
                (gymClass.enrolledCount - 1L).coerceAtLeast(nextReserved.size.toLong())
            } else {
                gymClass.enrolledCount
            }

            if (wasReserved && nextEnrolled < gymClass.maxCapacity && nextWaitlist.isNotEmpty()) {
                val promoted = nextWaitlist.removeAt(0)
                nextReserved.add(promoted)
                nextEnrolled = maxOf(nextEnrolled + 1L, nextReserved.size.toLong()).coerceAtMost(gymClass.maxCapacity)
            }

            val classRef = db.collection("users").document(ownerUid).collection("classes").document(gymClass.id)
            docPath = classRef.path
            classRef.update(
                mapOf(
                    "reservedStudentNames" to nextReserved.take(200),
                    "waitlistStudentNames" to nextWaitlist.take(100),
                    "enrolledCount" to nextEnrolled.coerceIn(0L, gymClass.maxCapacity),
                    "maxCapacity" to gymClass.maxCapacity,
                    "classStatus" to ClassStatus.fromRaw(gymClass.classStatus).name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateClassCapacityAndStatus(
        workspaceOwnerUid: String,
        gymClass: GymClass,
        newMaxCapacity: Long,
        newStatus: ClassStatus
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/classes/${gymClass.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(gymClass.id.isNotBlank())
            val minAllowed = maxOf(1L, gymClass.enrolledCount, gymClass.reservedStudentNames.size.toLong())
            require(newMaxCapacity >= minAllowed) {
                "Capacidade não pode ser menor que os $minAllowed alunos já inscritos."
            }
            val boundedCap = newMaxCapacity.coerceIn(minAllowed, 200L)

            val nextReserved = gymClass.reservedStudentNames.toMutableList()
            val nextWaitlist = gymClass.waitlistStudentNames.toMutableList()
            var nextEnrolled = gymClass.enrolledCount

            while (nextEnrolled < boundedCap && nextWaitlist.isNotEmpty()) {
                val promoted = nextWaitlist.removeAt(0)
                nextReserved.add(promoted)
                nextEnrolled += 1L
            }

            val classRef = db.collection("users").document(ownerUid).collection("classes").document(gymClass.id)
            docPath = classRef.path
            classRef.update(
                mapOf(
                    "reservedStudentNames" to nextReserved.take(200),
                    "waitlistStudentNames" to nextWaitlist.take(100),
                    "enrolledCount" to nextEnrolled.coerceIn(0L, boundedCap),
                    "maxCapacity" to boundedCap,
                    "classStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- TRANSACTIONS ---

    suspend fun addTransaction(workspaceOwnerUid: String, tx: FinancialTransaction): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/transactions"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanTitle = tx.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Informe a descrição do lançamento." }
            require(tx.amountCents in 1L..100_000_000L) { "Informe um valor válido maior que zero." }

            val docRef = db.collection("users").document(ownerUid).collection("transactions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to ownerUid,
                    "title" to cleanTitle,
                    "category" to TransactionCategory.fromRaw(tx.category).name,
                    "type" to TransactionType.fromRaw(tx.type).name,
                    "amountCents" to tx.amountCents,
                    "status" to TransactionStatus.fromRaw(tx.status).name,
                    "paymentMethod" to PaymentMethod.fromRaw(tx.paymentMethod).name,
                    "studentName" to tx.studentName.trim().take(80),
                    "dueDate" to tx.dueDate.trim().take(20),
                    "competenceMonth" to tx.competenceMonth.trim().take(16),
                    "notes" to tx.notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(workspaceOwnerUid: String, tx: FinancialTransaction): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/transactions/${tx.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(tx.id.isNotBlank())
            val cleanTitle = tx.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Informe a descrição do lançamento." }
            require(tx.amountCents in 1L..100_000_000L) { "Informe um valor válido maior que zero." }

            val docRef = db.collection("users").document(ownerUid).collection("transactions").document(tx.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "category" to TransactionCategory.fromRaw(tx.category).name,
                    "type" to TransactionType.fromRaw(tx.type).name,
                    "amountCents" to tx.amountCents,
                    "status" to TransactionStatus.fromRaw(tx.status).name,
                    "paymentMethod" to PaymentMethod.fromRaw(tx.paymentMethod).name,
                    "studentName" to tx.studentName.trim().take(80),
                    "dueDate" to tx.dueDate.trim().take(20),
                    "competenceMonth" to tx.competenceMonth.trim().take(16),
                    "notes" to tx.notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransactionStatus(
        workspaceOwnerUid: String,
        transactionId: String,
        newStatus: TransactionStatus,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/transactions/$transactionId"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(transactionId.isNotBlank())
            val docRef = db.collection("users").document(ownerUid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "paymentMethod" to paymentMethod.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun generateMonthlyTuitions(
        workspaceOwnerUid: String,
        students: List<Student>,
        existingTransactions: List<FinancialTransaction>,
        competenceMonth: String
    ): Result<Int> {
        var docPath = "users/$workspaceOwnerUid/transactions"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanMonth = competenceMonth.trim().take(16)
            require(cleanMonth.isNotEmpty()) { "Informe a competência (ex: 12/2026)." }

            val billableStudents = students.filter {
                (it.status == StudentStatus.ATIVO.name || it.status == StudentStatus.PENDENTE.name) &&
                    it.monthlyFeeCents > 0L
            }

            val alreadyBilledNames = existingTransactions
                .filter {
                    it.category == TransactionCategory.MENSALIDADE.name &&
                        it.type == TransactionType.RECEITA.name &&
                        (it.competenceMonth.equals(cleanMonth, ignoreCase = true) ||
                            it.title.contains(cleanMonth, ignoreCase = true))
                }
                .map { it.studentName.trim().lowercase() }
                .toSet()

            val toCreate = billableStudents.filter {
                it.name.trim().lowercase() !in alreadyBilledNames
            }.take(400)

            if (toCreate.isEmpty()) {
                return Result.success(0)
            }

            val txCol = db.collection("users").document(ownerUid).collection("transactions")
            val batch = db.batch()
            toCreate.forEach { st ->
                val docRef = txCol.document()
                docPath = docRef.path
                val dayStr = st.dueDay.coerceIn(1L, 31L).toString().padStart(2, '0')
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to ownerUid,
                        "title" to "Mensalidade $cleanMonth - ${st.name}".take(100),
                        "category" to TransactionCategory.MENSALIDADE.name,
                        "type" to TransactionType.RECEITA.name,
                        "amountCents" to st.monthlyFeeCents.coerceIn(1L, 100_000_000L),
                        "status" to TransactionStatus.PENDENTE.name,
                        "paymentMethod" to PaymentMethod.PIX.name,
                        "studentName" to st.name.trim().take(80),
                        "dueDate" to "$dayStr/$cleanMonth".take(20),
                        "competenceMonth" to cleanMonth,
                        "notes" to "${st.planName} • Vencimento dia ${st.dueDay}".take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(toCreate.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun receiveStudentTuition(
        workspaceOwnerUid: String,
        student: Student,
        existingPendingTx: FinancialTransaction?,
        competenceMonth: String,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/transactions"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val userRoot = db.collection("users").document(ownerUid)
            val batch = db.batch()

            if (existingPendingTx != null && existingPendingTx.id.isNotBlank()) {
                val txRef = userRoot.collection("transactions").document(existingPendingTx.id)
                docPath = txRef.path
                batch.update(
                    txRef,
                    mapOf(
                        "status" to TransactionStatus.PAGO.name,
                        "paymentMethod" to paymentMethod.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                require(student.monthlyFeeCents > 0L) { "Mensalidade do aluno está zerada." }
                val txRef = userRoot.collection("transactions").document()
                docPath = txRef.path
                val dayStr = student.dueDay.coerceIn(1L, 31L).toString().padStart(2, '0')
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to ownerUid,
                        "title" to "Mensalidade $competenceMonth - ${student.name}".take(100),
                        "category" to TransactionCategory.MENSALIDADE.name,
                        "type" to TransactionType.RECEITA.name,
                        "amountCents" to student.monthlyFeeCents.coerceIn(1L, 100_000_000L),
                        "status" to TransactionStatus.PAGO.name,
                        "paymentMethod" to paymentMethod.name,
                        "studentName" to student.name.trim().take(80),
                        "dueDate" to "$dayStr/$competenceMonth".take(20),
                        "competenceMonth" to competenceMonth.trim().take(16),
                        "notes" to "${student.planName} • Recebido na recepção".take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (student.id.isNotBlank() && student.status == StudentStatus.PENDENTE.name) {
                val stRef = userRoot.collection("students").document(student.id)
                batch.update(
                    stRef,
                    mapOf(
                        "status" to StudentStatus.ATIVO.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- COMANDAS ---

    suspend fun addComanda(workspaceOwnerUid: String, comanda: Comanda): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/comandas"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanStudent = comanda.studentName.trim().take(80)
            val cleanSummary = comanda.itemsSummary.trim().take(300)
            require(cleanStudent.isNotEmpty()) { "Informe o nome do aluno ou cliente." }
            require(cleanSummary.isNotEmpty()) { "Informe os itens consumidos." }
            val count = comanda.itemsCount.coerceIn(1L, 100L)
            val total = comanda.totalCents.coerceIn(0L, 100_000_000L)

            val docRef = db.collection("users").document(ownerUid).collection("comandas").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to ownerUid,
                    "studentName" to cleanStudent,
                    "itemsSummary" to cleanSummary,
                    "itemsCount" to count,
                    "totalCents" to total,
                    "status" to ComandaStatus.ABERTA.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addItemToComanda(
        workspaceOwnerUid: String,
        comanda: Comanda,
        itemLabel: String,
        itemPriceCents: Long
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/comandas/${comanda.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(comanda.id.isNotBlank())
            require(comanda.status == ComandaStatus.ABERTA.name) { "Comanda já está fechada." }
            val nextSummary = "${comanda.itemsSummary}, ${itemLabel.trim()}".take(300)
            val nextCount = (comanda.itemsCount + 1L).coerceAtMost(100L)
            val nextTotal = (comanda.totalCents + itemPriceCents).coerceIn(0L, 100_000_000L)
            val docRef = db.collection("users").document(ownerUid).collection("comandas").document(comanda.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "itemsSummary" to nextSummary,
                    "itemsCount" to nextCount,
                    "totalCents" to nextTotal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeComandaAndRecordRevenue(
        workspaceOwnerUid: String,
        comanda: Comanda,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/comandas/${comanda.id}"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(comanda.id.isNotBlank())
            require(comanda.status == ComandaStatus.ABERTA.name) { "Comanda já fechada." }

            val userRoot = db.collection("users").document(ownerUid)
            val comandaRef = userRoot.collection("comandas").document(comanda.id)
            docPath = comandaRef.path

            val batch = db.batch()
            batch.update(
                comandaRef,
                mapOf(
                    "status" to ComandaStatus.FECHADA.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (comanda.totalCents > 0L) {
                val txRef = userRoot.collection("transactions").document()
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to ownerUid,
                        "title" to "Comanda: ${comanda.studentName}".take(100),
                        "category" to TransactionCategory.COMANDA.name,
                        "type" to TransactionType.RECEITA.name,
                        "amountCents" to comanda.totalCents.coerceIn(1L, 100_000_000L),
                        "status" to TransactionStatus.PAGO.name,
                        "paymentMethod" to paymentMethod.name,
                        "studentName" to comanda.studentName.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- WORKOUTS ---

    suspend fun saveWorkout(workspaceOwnerUid: String, workout: WorkoutPlan): Result<Unit> {
        val isNew = workout.id.isBlank()
        var docPath = "users/$workspaceOwnerUid/workouts"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanTitle = workout.title.trim().take(80)
            val cleanExercises = workout.exercisesText.trim().take(1200)
            require(cleanTitle.isNotEmpty()) { "Informe o título do treino." }
            require(cleanExercises.isNotEmpty()) { "Descreva os exercícios do treino." }
            val duration = workout.durationMinutes.coerceIn(5L, 240L)

            val colRef = db.collection("users").document(ownerUid).collection("workouts")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to ownerUid,
                        "title" to cleanTitle,
                        "studentName" to workout.studentName.trim().take(80),
                        "modality" to WorkoutModality.fromRaw(workout.modality).name,
                        "level" to WorkoutLevel.fromRaw(workout.level).name,
                        "exercisesText" to cleanExercises,
                        "durationMinutes" to duration,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(workout.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "studentName" to workout.studentName.trim().take(80),
                        "modality" to WorkoutModality.fromRaw(workout.modality).name,
                        "level" to WorkoutLevel.fromRaw(workout.level).name,
                        "exercisesText" to cleanExercises,
                        "durationMinutes" to duration,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ASSESSMENTS ---

    suspend fun saveAssessment(workspaceOwnerUid: String, assessment: PhysicalAssessment): Result<Unit> {
        val isNew = assessment.id.isBlank()
        var docPath = "users/$workspaceOwnerUid/assessments"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanStudent = assessment.studentName.trim().take(80)
            require(cleanStudent.isNotEmpty()) { "Informe o nome do aluno." }
            val weight = assessment.weightKg.coerceIn(20.0, 350.0)
            val height = assessment.heightCm.coerceIn(80.0, 250.0)
            val bodyFat = assessment.bodyFatPercent.coerceIn(2.0, 70.0)
            val waist = assessment.waistCm.coerceIn(30.0, 200.0)

            val colRef = db.collection("users").document(ownerUid).collection("assessments")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to ownerUid,
                        "studentName" to cleanStudent,
                        "weightKg" to weight,
                        "heightCm" to height,
                        "bodyFatPercent" to bodyFat,
                        "waistCm" to waist,
                        "notes" to assessment.notes.trim().take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(assessment.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "weightKg" to weight,
                        "heightCm" to height,
                        "bodyFatPercent" to bodyFat,
                        "waistCm" to waist,
                        "notes" to assessment.notes.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- PARTNER / THIRD-PARTY SERVICES ---

    suspend fun savePartnerAttendance(
        workspaceOwnerUid: String,
        attendance: PartnerServiceAttendance,
        canEditFinance: Boolean
    ): Result<Unit> {
        val isNew = attendance.id.isBlank()
        var docPath = "users/$workspaceOwnerUid/partner_attendances"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val cleanProvider = attendance.providerName.trim().take(80)
            val cleanClient = attendance.clientName.trim().take(80)
            val cleanDate = attendance.serviceDate.trim().take(20)
            val cleanMonth = attendance.competenceMonth.trim().take(16)
            require(cleanProvider.isNotEmpty()) { "Informe o profissional/parceiro terceiro." }
            require(cleanClient.isNotEmpty()) { "Informe o cliente ou aluno atendido." }
            require(cleanDate.length >= 4) { "Informe a data do atendimento." }
            require(cleanMonth.length >= 4) { "Informe a competência (mm/aaaa)." }

            val serviceEnum = PartnerServiceType.fromRaw(attendance.serviceType)
            val cleanTime = attendance.timeSlot.trim().take(20)
            val cleanRoom = attendance.roomOrSpace.trim().ifEmpty { serviceEnum.defaultSpace }.take(40)
            val cleanNotes = attendance.notes.trim().take(300)

            val grossCents = if (canEditFinance) attendance.grossAmountCents.coerceIn(0L, 100_000_000L) else 0L
            val sharePct = if (canEditFinance) attendance.studioSharePercent.coerceIn(0L, 100L) else serviceEnum.defaultSharePercent
            val feeCents = if (canEditFinance) attendance.studioFeeCents.coerceIn(0L, 100_000_000L) else 0L
            val settlement = if (canEditFinance) {
                PartnerSettlementStatus.fromRaw(attendance.settlementStatus).name
            } else {
                PartnerSettlementStatus.PENDENTE.name
            }

            val colRef = db.collection("users").document(ownerUid).collection("partner_attendances")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to ownerUid,
                        "providerName" to cleanProvider,
                        "serviceType" to serviceEnum.name,
                        "clientName" to cleanClient,
                        "serviceDate" to cleanDate,
                        "competenceMonth" to cleanMonth,
                        "timeSlot" to cleanTime,
                        "roomOrSpace" to cleanRoom,
                        "grossAmountCents" to grossCents,
                        "studioSharePercent" to sharePct,
                        "studioFeeCents" to feeCents,
                        "settlementStatus" to settlement,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(attendance.id)
                docPath = docRef.path
                val updatePayload = if (canEditFinance) {
                    mapOf(
                        "providerName" to cleanProvider,
                        "serviceType" to serviceEnum.name,
                        "clientName" to cleanClient,
                        "serviceDate" to cleanDate,
                        "competenceMonth" to cleanMonth,
                        "timeSlot" to cleanTime,
                        "roomOrSpace" to cleanRoom,
                        "grossAmountCents" to grossCents,
                        "studioSharePercent" to sharePct,
                        "studioFeeCents" to feeCents,
                        "settlementStatus" to settlement,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "providerName" to cleanProvider,
                        "serviceType" to serviceEnum.name,
                        "clientName" to cleanClient,
                        "serviceDate" to cleanDate,
                        "competenceMonth" to cleanMonth,
                        "timeSlot" to cleanTime,
                        "roomOrSpace" to cleanRoom,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePartnerSettlementStatus(
        workspaceOwnerUid: String,
        attendanceId: String,
        status: PartnerSettlementStatus
    ): Result<Unit> {
        var docPath = "users/$workspaceOwnerUid/partner_attendances/$attendanceId"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            require(attendanceId.isNotBlank())
            val docRef = db.collection("users").document(ownerUid)
                .collection("partner_attendances").document(attendanceId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "settlementStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun settlePartnerMonthBatch(
        workspaceOwnerUid: String,
        attendances: List<PartnerServiceAttendance>,
        competenceMonth: String,
        providerFilter: String?,
        recordInCashFlow: Boolean,
        paymentMethod: PaymentMethod
    ): Result<Int> {
        var docPath = "users/$workspaceOwnerUid/partner_attendances"
        return try {
            val ownerUid = requireWorkspaceUid(workspaceOwnerUid)
            val targets = attendances.filter { item ->
                item.id.isNotBlank() &&
                    item.competenceMonth.equals(competenceMonth, ignoreCase = true) &&
                    item.settlementStatus == PartnerSettlementStatus.PENDENTE.name &&
                    (providerFilter.isNullOrBlank() || item.providerName.equals(providerFilter, ignoreCase = true))
            }.take(400)

            if (targets.isEmpty()) return Result.success(0)

            val userRoot = db.collection("users").document(ownerUid)
            val colRef = userRoot.collection("partner_attendances")
            val batch = db.batch()
            targets.forEach { item ->
                val ref = colRef.document(item.id)
                docPath = ref.path
                batch.update(
                    ref,
                    mapOf(
                        "settlementStatus" to PartnerSettlementStatus.ACERTADO.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val totalStudioFee = targets.sumOf { it.studioFeeCents }.coerceAtMost(100_000_000L)
            if (recordInCashFlow && totalStudioFee > 0L) {
                val txRef = userRoot.collection("transactions").document()
                val labelTarget = providerFilter?.takeIf { it.isNotBlank() } ?: "Parceiros Terceiros"
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to ownerUid,
                        "title" to "Repasse $competenceMonth - $labelTarget".take(100),
                        "category" to TransactionCategory.OUTRO.name,
                        "type" to TransactionType.RECEITA.name,
                        "amountCents" to totalStudioFee,
                        "status" to TransactionStatus.PAGO.name,
                        "paymentMethod" to paymentMethod.name,
                        "studentName" to labelTarget.take(80),
                        "dueDate" to "",
                        "competenceMonth" to competenceMonth.trim().take(16),
                        "notes" to "Fechamento de ${targets.size} atendimento(s) de terceiros".take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(targets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        val EMAIL_DOC_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")
    }
}
