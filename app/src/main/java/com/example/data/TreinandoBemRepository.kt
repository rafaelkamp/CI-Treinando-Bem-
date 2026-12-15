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

    private fun <T> observeUserCollection(
        userId: String,
        collectionName: String,
        orderField: String,
        direction: Query.Direction = Query.Direction.DESCENDING,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "UID inválido para observação." }
        val path = "users/$userId/$collectionName"
        emitAll(
            db.collection("users")
                .document(userId)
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
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStudents(userId: String): Flow<List<Student>> =
        observeUserCollection(userId, "students", "updatedAt", Query.Direction.DESCENDING, Student::class.java)

    fun observeClasses(userId: String): Flow<List<GymClass>> =
        observeUserCollection(userId, "classes", "timeSlot", Query.Direction.ASCENDING, GymClass::class.java)

    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> =
        observeUserCollection(userId, "transactions", "createdAt", Query.Direction.DESCENDING, FinancialTransaction::class.java)

    fun observeComandas(userId: String): Flow<List<Comanda>> =
        observeUserCollection(userId, "comandas", "updatedAt", Query.Direction.DESCENDING, Comanda::class.java)

    fun observeWorkouts(userId: String): Flow<List<WorkoutPlan>> =
        observeUserCollection(userId, "workouts", "updatedAt", Query.Direction.DESCENDING, WorkoutPlan::class.java)

    fun observeAssessments(userId: String): Flow<List<PhysicalAssessment>> =
        observeUserCollection(userId, "assessments", "createdAt", Query.Direction.DESCENDING, PhysicalAssessment::class.java)

    // --- STUDENTS ---

    suspend fun saveStudent(student: Student): Result<Unit> {
        val isNew = student.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students"
        return try {
            val uid = requireUserId()
            val cleanName = student.name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Informe o nome do aluno." }
            val cleanPlan = student.planName.trim().ifEmpty { "Plano Mensal" }.take(60)
            val fee = student.monthlyFeeCents.coerceIn(0L, 10_000_000L)
            val due = student.dueDay.coerceIn(1L, 31L)

            val colRef = db.collection("users").document(uid).collection("students")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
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
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(student.id)
                docPath = docRef.path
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

    suspend fun updateStudentStatus(studentId: String, status: StudentStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students/$studentId"
        return try {
            val uid = requireUserId()
            require(studentId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("students").document(studentId)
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

    suspend fun recordStudentCheckIn(student: Student): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students/${student.id}"
        return try {
            val uid = requireUserId()
            require(student.id.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("students").document(student.id)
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

    suspend fun deleteDocument(collectionName: String, docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection(collectionName).document(docId)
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

    suspend fun saveGymClass(gymClass: GymClass): Result<Unit> {
        val isNew = gymClass.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes"
        return try {
            val uid = requireUserId()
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

            val colRef = db.collection("users").document(uid).collection("classes")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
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

    suspend fun updateClassEnrollment(gymClass: GymClass, delta: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/${gymClass.id}"
        return try {
            val uid = requireUserId()
            require(gymClass.id.isNotBlank())
            val nextEnrolled = (gymClass.enrolledCount + delta).coerceIn(0L, gymClass.maxCapacity)
            val docRef = db.collection("users").document(uid).collection("classes").document(gymClass.id)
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
        gymClass: GymClass,
        studentName: String,
        matchedStudent: Student?
    ): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/${gymClass.id}"
        return try {
            val uid = requireUserId()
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

            val userRoot = db.collection("users").document(uid)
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

    suspend fun cancelReservationInClass(gymClass: GymClass, studentName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/${gymClass.id}"
        return try {
            val uid = requireUserId()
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

            val classRef = db.collection("users").document(uid).collection("classes").document(gymClass.id)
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
        gymClass: GymClass,
        newMaxCapacity: Long,
        newStatus: ClassStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/${gymClass.id}"
        return try {
            val uid = requireUserId()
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

            val classRef = db.collection("users").document(uid).collection("classes").document(gymClass.id)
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

    suspend fun addTransaction(tx: FinancialTransaction): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = tx.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Informe a descrição do lançamento." }
            require(tx.amountCents in 1L..100_000_000L) { "Informe um valor válido maior que zero." }

            val docRef = db.collection("users").document(uid).collection("transactions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to TransactionCategory.fromRaw(tx.category).name,
                    "type" to TransactionType.fromRaw(tx.type).name,
                    "amountCents" to tx.amountCents,
                    "status" to TransactionStatus.fromRaw(tx.status).name,
                    "paymentMethod" to PaymentMethod.fromRaw(tx.paymentMethod).name,
                    "studentName" to tx.studentName.trim().take(80),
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

    suspend fun updateTransactionStatus(
        transactionId: String,
        newStatus: TransactionStatus,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("transactions").document(transactionId)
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

    // --- COMANDAS ---

    suspend fun addComanda(comanda: Comanda): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/comandas"
        return try {
            val uid = requireUserId()
            val cleanStudent = comanda.studentName.trim().take(80)
            val cleanSummary = comanda.itemsSummary.trim().take(300)
            require(cleanStudent.isNotEmpty()) { "Informe o nome do aluno ou cliente." }
            require(cleanSummary.isNotEmpty()) { "Informe os itens consumidos." }
            val count = comanda.itemsCount.coerceIn(1L, 100L)
            val total = comanda.totalCents.coerceIn(0L, 100_000_000L)

            val docRef = db.collection("users").document(uid).collection("comandas").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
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

    suspend fun addItemToComanda(comanda: Comanda, itemLabel: String, itemPriceCents: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/comandas/${comanda.id}"
        return try {
            val uid = requireUserId()
            require(comanda.id.isNotBlank())
            require(comanda.status == ComandaStatus.ABERTA.name) { "Comanda já está fechada." }
            val nextSummary = "${comanda.itemsSummary}, ${itemLabel.trim()}".take(300)
            val nextCount = (comanda.itemsCount + 1L).coerceAtMost(100L)
            val nextTotal = (comanda.totalCents + itemPriceCents).coerceIn(0L, 100_000_000L)
            val docRef = db.collection("users").document(uid).collection("comandas").document(comanda.id)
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

    suspend fun closeComandaAndRecordRevenue(comanda: Comanda, paymentMethod: PaymentMethod): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/comandas/${comanda.id}"
        return try {
            val uid = requireUserId()
            require(comanda.id.isNotBlank())
            require(comanda.status == ComandaStatus.ABERTA.name) { "Comanda já fechada." }

            val userRoot = db.collection("users").document(uid)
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
                        "userId" to uid,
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

    suspend fun saveWorkout(workout: WorkoutPlan): Result<Unit> {
        val isNew = workout.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workouts"
        return try {
            val uid = requireUserId()
            val cleanTitle = workout.title.trim().take(80)
            val cleanExercises = workout.exercisesText.trim().take(1200)
            require(cleanTitle.isNotEmpty()) { "Informe o título do treino." }
            require(cleanExercises.isNotEmpty()) { "Descreva os exercícios do treino." }
            val duration = workout.durationMinutes.coerceIn(5L, 240L)

            val colRef = db.collection("users").document(uid).collection("workouts")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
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

    suspend fun saveAssessment(assessment: PhysicalAssessment): Result<Unit> {
        val isNew = assessment.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assessments"
        return try {
            val uid = requireUserId()
            val cleanStudent = assessment.studentName.trim().take(80)
            require(cleanStudent.isNotEmpty()) { "Informe o nome do aluno." }
            val weight = assessment.weightKg.coerceIn(20.0, 350.0)
            val height = assessment.heightCm.coerceIn(80.0, 250.0)
            val bodyFat = assessment.bodyFatPercent.coerceIn(2.0, 70.0)
            val waist = assessment.waistCm.coerceIn(30.0, 200.0)

            val colRef = db.collection("users").document(uid).collection("assessments")
            if (isNew) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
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
}
