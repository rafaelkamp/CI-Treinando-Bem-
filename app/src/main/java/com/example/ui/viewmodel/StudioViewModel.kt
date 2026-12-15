package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppUpdatePreferences
import com.example.data.AutoUpdateSettings
import com.example.data.ClassStatus
import com.example.data.Comanda
import com.example.data.ComandaStatus
import com.example.data.DayOfWeekBr
import com.example.data.FinancialTransaction
import com.example.data.GitHubReleaseChecker
import com.example.data.GitHubUpdateStatus
import com.example.data.GymClass
import com.example.data.Modality
import com.example.data.PartnerServiceAttendance
import com.example.data.PartnerSettlementStatus
import com.example.data.PaymentMethod
import com.example.data.PhysicalAssessment
import com.example.data.ResolvedSession
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.StudioUser
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.TreinandoBemRepository
import com.example.data.UserRole
import com.example.data.WorkoutModality
import com.example.data.WorkoutPlan
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DayOccupancyMetric(
    val day: DayOfWeekBr,
    val classesCount: Int,
    val enrolled: Long,
    val capacity: Long
)

data class DashboardMetrics(
    val activeStudents: Int = 0,
    val totalStudents: Int = 0,
    val pendingStudentsCount: Int = 0,
    val revenuePaidCents: Long = 0L,
    val expensesPaidCents: Long = 0L,
    val pendingReceivablesCents: Long = 0L,
    val netBalanceCents: Long = 0L,
    val averageTicketCents: Long = 0L,
    val profitMarginPercent: Int = 0,
    val openComandasCount: Int = 0,
    val openComandasTotalCents: Long = 0L,
    val totalCheckIns: Long = 0L,
    val averageCheckInsPerStudent: Double = 0.0,
    val classesCount: Int = 0,
    val totalEnrolledInClasses: Long = 0L,
    val totalCapacityInClasses: Long = 0L,
    val totalWaitlistCount: Int = 0,
    val occupancyPercent: Int = 0,
    val workoutsCount: Int = 0,
    val averageWorkoutMinutes: Int = 0,
    val assessmentsCount: Int = 0,
    val averageBmi: Double = 0.0,
    val averageBodyFat: Double = 0.0,
    val modalityCounts: List<Pair<Modality, Int>> = emptyList(),
    val workoutModalityCounts: List<Pair<WorkoutModality, Int>> = emptyList(),
    val weeklyOccupancy: List<DayOccupancyMetric> = emptyList(),
    val topFrequentStudents: List<Student> = emptyList(),
    val recentAssessments: List<PhysicalAssessment> = emptyList(),
    val retentionAlerts: List<Student> = emptyList()
)

class StudioViewModel(
    private val repository: TreinandoBemRepository,
    private val appUpdatePreferences: AppUpdatePreferences,
    val session: ResolvedSession
) : ViewModel() {

    private val workspaceOwnerUid: String = session.workspaceOwnerUid
    val baseRole: UserRole = session.role

    val autoUpdateSettings: StateFlow<AutoUpdateSettings> =
        appUpdatePreferences.settings.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AutoUpdateSettings()
        )

    private val _githubUpdateStatus = MutableStateFlow<GitHubUpdateStatus>(GitHubUpdateStatus.Idle)
    val githubUpdateStatus: StateFlow<GitHubUpdateStatus> = _githubUpdateStatus.asStateFlow()

    private val _previewRole = MutableStateFlow<UserRole?>(null)
    val previewRole: StateFlow<UserRole?> = _previewRole.asStateFlow()

    val effectiveRole: StateFlow<UserRole> = _previewRole
        .map { it ?: baseRole }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = baseRole
        )

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun setPreviewRole(role: UserRole?) {
        if (!baseRole.canManageUsers) {
            _previewRole.value = null
            return
        }
        _previewRole.value = if (role == baseRole) null else role
        val label = (role ?: baseRole).label
        _events.tryEmit(
            if (role == null || role == baseRole) {
                "Modo principal restaurado: ${baseRole.label}"
            } else {
                "Visualizando aplicativo como: $label"
            }
        )
    }

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val studentsState: StateFlow<UiState<List<Student>>> =
        if (baseRole.canViewStudents) {
            repository.observeStudents(workspaceOwnerUid).toUiStateFlow("alunos")
        } else {
            MutableStateFlow<UiState<List<Student>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val classesState: StateFlow<UiState<List<GymClass>>> =
        repository.observeClasses(workspaceOwnerUid).toUiStateFlow("aulas")

    val transactionsState: StateFlow<UiState<List<FinancialTransaction>>> =
        if (baseRole.canAccessFinance) {
            repository.observeTransactions(workspaceOwnerUid).toUiStateFlow("movimentações")
        } else {
            MutableStateFlow<UiState<List<FinancialTransaction>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val comandasState: StateFlow<UiState<List<Comanda>>> =
        if (baseRole.canAccessFinance) {
            repository.observeComandas(workspaceOwnerUid).toUiStateFlow("comandas")
        } else {
            MutableStateFlow<UiState<List<Comanda>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val workoutsState: StateFlow<UiState<List<WorkoutPlan>>> =
        repository.observeWorkouts(workspaceOwnerUid).toUiStateFlow("treinos")

    val assessmentsState: StateFlow<UiState<List<PhysicalAssessment>>> =
        repository.observeAssessments(workspaceOwnerUid).toUiStateFlow("avaliações")

    val partnerAttendancesState: StateFlow<UiState<List<PartnerServiceAttendance>>> =
        if (baseRole.canViewStudents) {
            repository.observePartnerAttendances(workspaceOwnerUid).toUiStateFlow("atendimentos de terceiros")
        } else {
            MutableStateFlow<UiState<List<PartnerServiceAttendance>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val studioUsersState: StateFlow<UiState<List<StudioUser>>> =
        if (baseRole.canManageUsers) {
            repository.observeStudioUsers().toUiStateFlow("usuários")
        } else {
            MutableStateFlow<UiState<List<StudioUser>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val pendingRegistrationsCount: StateFlow<Int> = studioUsersState
        .map { state ->
            val users = (state as? UiState.Success)?.data.orEmpty()
            users.count { user ->
                !user.email.equals(com.example.data.MASTER_ADMIN_EMAIL, ignoreCase = true) &&
                    user.studioOwnerUid != workspaceOwnerUid
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        studentsState,
        classesState,
        transactionsState,
        comandasState,
        workoutsState,
        assessmentsState
    ) { values ->
        val students = (values[0] as? UiState.Success<List<Student>>)?.data.orEmpty()
        val classes = (values[1] as? UiState.Success<List<GymClass>>)?.data.orEmpty()
        val txs = (values[2] as? UiState.Success<List<FinancialTransaction>>)?.data.orEmpty()
        val comandas = (values[3] as? UiState.Success<List<Comanda>>)?.data.orEmpty()
        val workouts = (values[4] as? UiState.Success<List<WorkoutPlan>>)?.data.orEmpty()
        val assessments = (values[5] as? UiState.Success<List<PhysicalAssessment>>)?.data.orEmpty()

        val activeList = students.filter { it.status == StudentStatus.ATIVO.name }
        val alerts = students.filter {
            it.status == StudentStatus.PENDENTE.name ||
                it.status == StudentStatus.SUSPENSO.name ||
                (it.status == StudentStatus.ATIVO.name && it.checkInsCount == 0L)
        }

        val revenuePaid = txs.filter {
            it.type == TransactionType.RECEITA.name && it.status == TransactionStatus.PAGO.name
        }.sumOf { it.amountCents }

        val expensesPaid = txs.filter {
            it.type == TransactionType.DESPESA.name && it.status == TransactionStatus.PAGO.name
        }.sumOf { it.amountCents }

        val pendingRec = txs.filter {
            it.type == TransactionType.RECEITA.name && it.status == TransactionStatus.PENDENTE.name
        }.sumOf { it.amountCents }

        val netBalance = revenuePaid - expensesPaid
        val marginPercent = if (revenuePaid > 0L) {
            ((netBalance * 100L) / revenuePaid).toInt().coerceIn(-100, 100)
        } else 0

        val avgTicket = if (activeList.isNotEmpty()) {
            activeList.sumOf { it.monthlyFeeCents } / activeList.size
        } else 0L

        val openComandas = comandas.filter { it.status == ComandaStatus.ABERTA.name }

        val activeClasses = classes.filter { it.classStatus != ClassStatus.CANCELADA.name }
        val totalEnrolled = activeClasses.sumOf { maxOf(it.enrolledCount, it.reservedStudentNames.size.toLong()) }
        val totalCap = activeClasses.sumOf { it.maxCapacity }
        val occupancy = if (totalCap > 0L) ((totalEnrolled * 100L) / totalCap).toInt().coerceIn(0, 100) else 0
        val totalWaitlist = activeClasses.sumOf { it.waitlistStudentNames.size }

        val totalStudentCheckIns = students.sumOf { it.checkInsCount } + totalEnrolled
        val avgCheckIns = if (students.isNotEmpty()) {
            students.sumOf { it.checkInsCount }.toDouble() / students.size.toDouble()
        } else 0.0

        val modCounts = Modality.entries.map { mod ->
            mod to students.count { it.modality == mod.name }
        }.filter { it.second > 0 }.sortedByDescending { it.second }

        val workoutModCounts = WorkoutModality.entries.map { wm ->
            wm to workouts.count { it.modality == wm.name }
        }.filter { it.second > 0 }.sortedByDescending { it.second }

        val avgWorkoutMin = if (workouts.isNotEmpty()) {
            (workouts.sumOf { it.durationMinutes } / workouts.size).toInt()
        } else 0

        val avgBmi = if (assessments.isNotEmpty()) assessments.map { it.bmi }.average() else 0.0
        val avgBodyFat = if (assessments.isNotEmpty()) assessments.map { it.bodyFatPercent }.average() else 0.0

        val weeklyOccupancy = DayOfWeekBr.entries.map { day ->
            val dayClasses = activeClasses.filter { it.dayOfWeek == day.name }
            DayOccupancyMetric(
                day = day,
                classesCount = dayClasses.size,
                enrolled = dayClasses.sumOf { maxOf(it.enrolledCount, it.reservedStudentNames.size.toLong()) },
                capacity = dayClasses.sumOf { it.maxCapacity }
            )
        }

        val topFrequent = students
            .filter { it.checkInsCount > 0L }
            .sortedByDescending { it.checkInsCount }
            .take(4)

        DashboardMetrics(
            activeStudents = activeList.size,
            totalStudents = students.size,
            pendingStudentsCount = alerts.size,
            revenuePaidCents = revenuePaid,
            expensesPaidCents = expensesPaid,
            pendingReceivablesCents = pendingRec,
            netBalanceCents = netBalance,
            averageTicketCents = avgTicket,
            profitMarginPercent = marginPercent,
            openComandasCount = openComandas.size,
            openComandasTotalCents = openComandas.sumOf { it.totalCents },
            totalCheckIns = totalStudentCheckIns,
            averageCheckInsPerStudent = avgCheckIns,
            classesCount = activeClasses.size,
            totalEnrolledInClasses = totalEnrolled,
            totalCapacityInClasses = totalCap,
            totalWaitlistCount = totalWaitlist,
            occupancyPercent = occupancy,
            workoutsCount = workouts.size,
            averageWorkoutMinutes = avgWorkoutMin,
            assessmentsCount = assessments.size,
            averageBmi = avgBmi,
            averageBodyFat = avgBodyFat,
            modalityCounts = modCounts,
            workoutModalityCounts = workoutModCounts,
            weeklyOccupancy = weeklyOccupancy,
            topFrequentStudents = topFrequent,
            recentAssessments = assessments.take(3),
            retentionAlerts = alerts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    private fun launchMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val result = block()
            if (result.isSuccess) {
                _events.tryEmit(successMessage)
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Não foi possível salvar a alteração."
                _events.tryEmit("Erro: $msg")
            }
        }
    }

    // --- ACCESS CONTROL MANAGEMENT ---

    fun saveStudioUser(studioUser: StudioUser) {
        val msg = "Acesso configurado para ${studioUser.email.trim().lowercase()}!"
        launchMutation(msg) {
            repository.saveStudioUser(
                studioUser = studioUser,
                actorEmail = session.currentEmail,
                workspaceOwnerUid = workspaceOwnerUid
            )
        }
    }

    fun deleteStudioUser(emailKey: String) {
        launchMutation("Acesso removido para $emailKey.") {
            repository.deleteStudioUser(emailKey)
        }
    }

    // --- STUDENTS ---

    fun saveStudent(student: Student) {
        val msg = if (student.id.isBlank()) "Aluno cadastrado com sucesso!" else "Ficha do aluno atualizada!"
        launchMutation(msg) { repository.saveStudent(workspaceOwnerUid, student) }
    }

    fun updateStudentStatus(studentId: String, status: StudentStatus) {
        launchMutation("Status atualizado para ${status.label}.") {
            repository.updateStudentStatus(workspaceOwnerUid, studentId, status)
        }
    }

    fun recordStudentCheckIn(student: Student) {
        launchMutation("Check-in registrado para ${student.name}!") {
            repository.recordStudentCheckIn(workspaceOwnerUid, student)
        }
    }

    fun deleteStudent(studentId: String) {
        launchMutation("Aluno removido.") {
            repository.deleteDocument(workspaceOwnerUid, "students", studentId)
        }
    }

    // --- CLASSES ---

    fun saveGymClass(gymClass: GymClass) {
        val msg = if (gymClass.id.isBlank()) "Aula adicionada à agenda!" else "Aula atualizada!"
        launchMutation(msg) { repository.saveGymClass(workspaceOwnerUid, gymClass) }
    }

    fun updateClassEnrollment(gymClass: GymClass, delta: Long) {
        val msg = if (delta > 0) "Presença confirmada em ${gymClass.title}!" else "Vaga liberada em ${gymClass.title}."
        launchMutation(msg) { repository.updateClassEnrollment(workspaceOwnerUid, gymClass, delta) }
    }

    fun reserveClassSpot(gymClass: GymClass, studentName: String, matchedStudent: Student?) {
        viewModelScope.launch {
            val result = repository.reserveSpotInClass(workspaceOwnerUid, gymClass, studentName, matchedStudent)
            if (result.isSuccess) {
                val reservedDirectly = result.getOrDefault(true)
                if (reservedDirectly) {
                    _events.tryEmit("Vaga reservada para $studentName em ${gymClass.title}!")
                } else {
                    _events.tryEmit("Turma lotada: $studentName entrou na lista de espera.")
                }
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Não foi possível reservar a vaga."
                _events.tryEmit("Erro: $msg")
            }
        }
    }

    fun cancelClassReservation(gymClass: GymClass, studentName: String) {
        launchMutation("Reserva de $studentName cancelada.") {
            repository.cancelReservationInClass(workspaceOwnerUid, gymClass, studentName)
        }
    }

    fun updateClassCapacityAndStatus(gymClass: GymClass, newMaxCapacity: Long, newStatus: ClassStatus) {
        launchMutation("Capacidade e status da turma atualizados.") {
            repository.updateClassCapacityAndStatus(workspaceOwnerUid, gymClass, newMaxCapacity, newStatus)
        }
    }

    fun deleteGymClass(classId: String) {
        launchMutation("Aula removida da agenda.") {
            repository.deleteDocument(workspaceOwnerUid, "classes", classId)
        }
    }

    // --- FINANCE ---

    fun addTransaction(tx: FinancialTransaction) {
        launchMutation("Lançamento registrado no caixa!") {
            repository.addTransaction(workspaceOwnerUid, tx)
        }
    }

    fun updateTransaction(tx: FinancialTransaction) {
        launchMutation("Lançamento atualizado!") {
            repository.updateTransaction(workspaceOwnerUid, tx)
        }
    }

    fun settleTransaction(tx: FinancialTransaction, newStatus: TransactionStatus, paymentMethod: PaymentMethod) {
        val label = if (newStatus == TransactionStatus.PAGO) "liquidado via ${paymentMethod.label}" else "reaberto como pendente"
        launchMutation("Lançamento $label.") {
            repository.updateTransactionStatus(workspaceOwnerUid, tx.id, newStatus, paymentMethod)
        }
    }

    fun toggleTransactionPaid(tx: FinancialTransaction) {
        val next = if (tx.status == TransactionStatus.PAGO.name) TransactionStatus.PENDENTE else TransactionStatus.PAGO
        val method = PaymentMethod.fromRaw(tx.paymentMethod)
        settleTransaction(tx, next, method)
    }

    fun generateMonthlyTuitions(competenceMonth: String) {
        val students = (studentsState.value as? UiState.Success)?.data.orEmpty()
        val txs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val result = repository.generateMonthlyTuitions(workspaceOwnerUid, students, txs, competenceMonth)
            result.onSuccess { count ->
                val msg = if (count > 0) {
                    "$count mensalidade(s) gerada(s) para $competenceMonth!"
                } else {
                    "Todos os alunos elegíveis já possuem cobrança em $competenceMonth."
                }
                _events.tryEmit(msg)
            }.onFailure { err ->
                _events.tryEmit("Erro: ${err.localizedMessage ?: "Não foi possível gerar mensalidades."}")
            }
        }
    }

    fun receiveStudentTuition(
        student: Student,
        existingPendingTx: FinancialTransaction?,
        competenceMonth: String,
        paymentMethod: PaymentMethod
    ) {
        launchMutation("Mensalidade de ${student.name} recebida (${paymentMethod.label})!") {
            repository.receiveStudentTuition(workspaceOwnerUid, student, existingPendingTx, competenceMonth, paymentMethod)
        }
    }

    fun deleteTransaction(txId: String) {
        launchMutation("Lançamento excluído.") {
            repository.deleteDocument(workspaceOwnerUid, "transactions", txId)
        }
    }

    fun addComanda(comanda: Comanda) {
        launchMutation("Comanda aberta para ${comanda.studentName}!") {
            repository.addComanda(workspaceOwnerUid, comanda)
        }
    }

    fun addItemToComanda(comanda: Comanda, itemLabel: String, priceCents: Long) {
        launchMutation("Item adicionado à comanda.") {
            repository.addItemToComanda(workspaceOwnerUid, comanda, itemLabel, priceCents)
        }
    }

    fun closeComanda(comanda: Comanda, paymentMethod: PaymentMethod) {
        launchMutation("Comanda fechada e lançada no caixa!") {
            repository.closeComandaAndRecordRevenue(workspaceOwnerUid, comanda, paymentMethod)
        }
    }

    fun deleteComanda(comandaId: String) {
        launchMutation("Comanda excluída.") {
            repository.deleteDocument(workspaceOwnerUid, "comandas", comandaId)
        }
    }

    // --- WORKOUTS & ASSESSMENTS ---

    fun saveWorkout(workout: WorkoutPlan) {
        val msg = if (workout.id.isBlank()) "Treino prescrito salvo!" else "Treino atualizado!"
        launchMutation(msg) { repository.saveWorkout(workspaceOwnerUid, workout) }
    }

    fun deleteWorkout(workoutId: String) {
        launchMutation("Treino excluído.") {
            repository.deleteDocument(workspaceOwnerUid, "workouts", workoutId)
        }
    }

    fun saveAssessment(assessment: PhysicalAssessment) {
        val msg = if (assessment.id.isBlank()) "Avaliação física registrada!" else "Avaliação atualizada!"
        launchMutation(msg) { repository.saveAssessment(workspaceOwnerUid, assessment) }
    }

    fun deleteAssessment(assessmentId: String) {
        launchMutation("Avaliação removida.") {
            repository.deleteDocument(workspaceOwnerUid, "assessments", assessmentId)
        }
    }

    // --- PARTNER / THIRD-PARTY SERVICES ---

    fun savePartnerAttendance(attendance: PartnerServiceAttendance) {
        val msg = if (attendance.id.isBlank()) {
            "Atendimento de terceiro registrado!"
        } else {
            "Atendimento atualizado!"
        }
        launchMutation(msg) {
            repository.savePartnerAttendance(
                workspaceOwnerUid = workspaceOwnerUid,
                attendance = attendance,
                canEditFinance = baseRole.canAccessFinance
            )
        }
    }

    fun togglePartnerSettlement(attendance: PartnerServiceAttendance) {
        val next = if (attendance.settlementStatus == PartnerSettlementStatus.ACERTADO.name) {
            PartnerSettlementStatus.PENDENTE
        } else {
            PartnerSettlementStatus.ACERTADO
        }
        launchMutation("Status alterado para ${next.label}.") {
            repository.updatePartnerSettlementStatus(workspaceOwnerUid, attendance.id, next)
        }
    }

    fun settlePartnerMonthBatch(
        competenceMonth: String,
        providerFilter: String?,
        recordInCashFlow: Boolean,
        paymentMethod: PaymentMethod
    ) {
        val attendances = (partnerAttendancesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val result = repository.settlePartnerMonthBatch(
                workspaceOwnerUid = workspaceOwnerUid,
                attendances = attendances,
                competenceMonth = competenceMonth,
                providerFilter = providerFilter,
                recordInCashFlow = recordInCashFlow,
                paymentMethod = paymentMethod
            )
            result.onSuccess { count ->
                val msg = if (count > 0) {
                    "$count atendimento(s) acertado(s) em $competenceMonth!"
                } else {
                    "Nenhum atendimento pendente encontrado para acerto."
                }
                _events.tryEmit(msg)
            }.onFailure { err ->
                _events.tryEmit("Erro: ${err.localizedMessage ?: "Não foi possível concluir o acerto."}")
            }
        }
    }

    fun deletePartnerAttendance(attendanceId: String) {
        launchMutation("Registro de atendimento removido.") {
            repository.deleteDocument(workspaceOwnerUid, "partner_attendances", attendanceId)
        }
    }

    // --- AUTO-UPDATE SETTINGS & RELEASE CHANNEL ---

    fun setAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appUpdatePreferences.setAutoUpdateEnabled(enabled)
            _events.tryEmit(
                if (enabled) {
                    "Atualização automática ativada neste dispositivo."
                } else {
                    "Atualização automática desativada."
                }
            )
        }
    }

    fun setWifiOnlyUpdates(wifiOnly: Boolean) {
        viewModelScope.launch {
            appUpdatePreferences.setWifiOnlyUpdates(wifiOnly)
        }
    }

    fun markUpdateCheckedNow() {
        viewModelScope.launch {
            appUpdatePreferences.markCheckedNow()
        }
    }

    fun dismissUpdateBanner(versionCode: Int) {
        viewModelScope.launch {
            appUpdatePreferences.dismissVersionBanner(versionCode)
        }
    }

    fun checkGitHubUpdates(force: Boolean = false) {
        if (_githubUpdateStatus.value is GitHubUpdateStatus.Checking) return
        val settings = autoUpdateSettings.value
        if (!force && !appUpdatePreferences.isNetworkSuitableForAutoUpdate(settings.wifiOnlyUpdates)) {
            return
        }
        viewModelScope.launch {
            _githubUpdateStatus.value = GitHubUpdateStatus.Checking
            val result = GitHubReleaseChecker.checkLatestRelease()
            _githubUpdateStatus.value = result
            appUpdatePreferences.markCheckedNow()
        }
    }

    fun dismissGitHubUpdateBanner(tagName: String) {
        viewModelScope.launch {
            appUpdatePreferences.dismissReleaseTag(tagName)
        }
    }

    private companion object {
        const val TAG = "StudioVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
