package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinancialTransaction
import com.example.data.GymClass
import com.example.data.Modality
import com.example.data.PhysicalAssessment
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.WorkoutPlan
import com.example.data.formatCentsBrl
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ModalityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentStatusBadge
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.UiState

private enum class StudentSortOption(val label: String) {
    RECENT("Mais recentes"),
    NAME_ASC("Nome A–Z"),
    MOST_CHECKINS("Mais check-ins"),
    HIGHEST_FEE("Maior mensalidade")
}

@Composable
fun StudentsScreen(
    studentsState: UiState<List<Student>>,
    workouts: List<WorkoutPlan>,
    assessments: List<PhysicalAssessment>,
    classes: List<GymClass>,
    transactions: List<FinancialTransaction>,
    managerName: String,
    canEditStudents: Boolean,
    canAccessFinance: Boolean,
    showDialog: Boolean,
    editingStudent: Student?,
    onOpenAddDialog: () -> Unit,
    onOpenEditDialog: (Student) -> Unit,
    onDismissDialog: () -> Unit,
    onSaveStudent: (Student) -> Unit,
    onCheckInStudent: (Student) -> Unit,
    onUpdateStatus: (String, StudentStatus) -> Unit,
    onDeleteStudent: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<StudentStatus?>(null) }
    var selectedModality by remember { mutableStateOf<Modality?>(null) }
    var sortOption by remember { mutableStateOf(StudentSortOption.RECENT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var detailStudent by remember { mutableStateOf<Student?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    val allStudents = (studentsState as? UiState.Success)?.data.orEmpty()

    val filteredStudents = remember(allStudents, searchQuery, selectedStatus, selectedModality, sortOption) {
        val q = searchQuery.trim().lowercase()
        val base = allStudents.filter { student ->
            val matchesStatus = selectedStatus == null || student.status == selectedStatus?.name
            val matchesModality = selectedModality == null || student.modality == selectedModality?.name
            val matchesQuery = q.isEmpty() ||
                student.name.lowercase().contains(q) ||
                student.enrollmentCode.lowercase().contains(q) ||
                student.phone.lowercase().contains(q) ||
                student.email.lowercase().contains(q) ||
                student.cpf.lowercase().contains(q) ||
                student.planName.lowercase().contains(q) ||
                Modality.fromRaw(student.modality).label.lowercase().contains(q)
            matchesStatus && matchesModality && matchesQuery
        }
        when (sortOption) {
            StudentSortOption.RECENT -> base
            StudentSortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            StudentSortOption.MOST_CHECKINS -> base.sortedByDescending { it.checkInsCount }
            StudentSortOption.HIGHEST_FEE -> base.sortedByDescending { it.monthlyFeeCents }
        }
    }

    val currentFilterLabel = remember(selectedStatus, selectedModality, searchQuery) {
        buildList {
            selectedStatus?.let { add("Status: ${it.label}") }
            selectedModality?.let { add("Modalidade: ${it.label}") }
            if (searchQuery.isNotBlank()) add("Busca: \"${searchQuery.trim()}\"")
        }.ifEmpty { listOf("Todos os alunos") }.joinToString(" • ")
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (canEditStudents) {
                FloatingActionButton(
                    onClick = onOpenAddDialog,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_student_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Novo Aluno")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                TreinandoBemScreenHeader(title = "Gestão de Alunos")
                Spacer(modifier = Modifier.height(10.dp))

                // Barra de ações: Resumo rápido + Ordenação e Relatório sem esmagar texto no retrato
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${allStudents.size} matriculado(s) • ${allStudents.count { it.status == StudentStatus.ATIVO.name }} ativo(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = if (canEditStudents) Modifier.weight(1f) else Modifier) {
                            FilledTonalButton(
                                onClick = { sortMenuExpanded = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sort_students_button")
                            ) {
                                Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = sortOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                StudentSortOption.entries
                                    .filter { canAccessFinance || it != StudentSortOption.HIGHEST_FEE }
                                    .forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                sortOption = option
                                                sortMenuExpanded = false
                                            }
                                        )
                                    }
                            }
                        }

                        if (canEditStudents) {
                            FilledTonalButton(
                                onClick = { showExportDialog = true },
                                enabled = allStudents.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("export_students_report_button")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Relatório",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // KPI de status de matrícula (clicável para filtrar)
                if (allStudents.isNotEmpty()) {
                    StudentEnrollmentStatusStrip(
                        students = allStudents,
                        selectedStatus = selectedStatus,
                        onSelectStatus = { st ->
                            selectedStatus = if (selectedStatus == st) null else st
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar por nome, matrícula, CPF, telefone ou plano...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Filtros por Status de Matrícula
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = { Text("Todos (${allStudents.size})") }
                    )
                    StudentStatus.entries.forEach { status ->
                        val count = allStudents.count { it.status == status.name }
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = {
                                selectedStatus = if (selectedStatus == status) null else status
                            },
                            label = { Text("${status.label} ($count)") }
                        )
                    }
                }

                // Filtros por Modalidade
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedModality == null,
                        onClick = { selectedModality = null },
                        label = { Text("Todas modalidades") }
                    )
                    Modality.entries.forEach { mod ->
                        FilterChip(
                            selected = selectedModality == mod,
                            onClick = {
                                selectedModality = if (selectedModality == mod) null else mod
                            },
                            label = { Text(mod.label) }
                        )
                    }
                }
            }

            when (studentsState) {
                is UiState.Loading -> LoadingStateBox()
                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(studentsState.message) }
                is UiState.Success -> {
                    if (filteredStudents.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.Groups,
                                title = if (allStudents.isEmpty()) "Nenhum aluno cadastrado" else "Nenhum aluno encontrado",
                                subtitle = if (allStudents.isEmpty()) {
                                    "Cadastre os alunos do Centro Integrado Treinando Bem para controlar matrículas, contatos, frequência e relatórios."
                                } else {
                                    "Ajuste a busca ou os filtros de matrícula e modalidade."
                                },
                                actionLabel = if (allStudents.isEmpty() && canEditStudents) "Cadastrar Aluno" else null,
                                onActionClick = if (allStudents.isEmpty() && canEditStudents) onOpenAddDialog else null
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredStudents, key = { it.id }) { student ->
                                StudentCard(
                                    student = student,
                                    canAccessFinance = canAccessFinance,
                                    onClick = { detailStudent = student },
                                    onCheckIn = { onCheckInStudent(student) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDetail = detailStudent?.let { current ->
        allStudents.firstOrNull { it.id == current.id } ?: current
    }
    if (activeDetail != null) {
        StudentDetailSheet(
            student = activeDetail,
            managerName = managerName,
            canEditStudents = canEditStudents,
            canAccessFinance = canAccessFinance,
            workouts = workouts.filter { it.studentName.equals(activeDetail.name, ignoreCase = true) },
            assessments = assessments.filter { it.studentName.equals(activeDetail.name, ignoreCase = true) },
            enrolledClasses = classes.filter { cls ->
                cls.reservedStudentNames.any { it.equals(activeDetail.name, ignoreCase = true) }
            },
            waitlistedClasses = classes.filter { cls ->
                cls.waitlistStudentNames.any { it.equals(activeDetail.name, ignoreCase = true) }
            },
            transactions = transactions.filter { it.studentName.equals(activeDetail.name, ignoreCase = true) },
            onDismiss = { detailStudent = null },
            onEdit = {
                detailStudent = null
                onOpenEditDialog(activeDetail)
            },
            onCheckIn = { onCheckInStudent(activeDetail) },
            onUpdateStatus = { status -> onUpdateStatus(activeDetail.id, status) },
            onDelete = {
                onDeleteStudent(activeDetail.id)
                detailStudent = null
            },
            onNotify = onNotify
        )
    }

    if (showDialog && canEditStudents) {
        StudentFormDialog(
            initial = editingStudent,
            onDismiss = onDismissDialog,
            onConfirm = onSaveStudent
        )
    }

    if (showExportDialog && canEditStudents) {
        StudentReportExportDialog(
            allStudents = allStudents,
            filteredStudents = filteredStudents,
            currentFilterLabel = currentFilterLabel,
            managerName = managerName,
            onDismiss = { showExportDialog = false },
            onNotify = onNotify
        )
    }
}

@Composable
private fun StudentEnrollmentStatusStrip(
    students: List<Student>,
    selectedStatus: StudentStatus?,
    onSelectStatus: (StudentStatus) -> Unit
) {
    val metrics = listOf(
        Triple(StudentStatus.ATIVO, students.count { it.status == StudentStatus.ATIVO.name }, EmeraldPrimary),
        Triple(StudentStatus.PENDENTE, students.count { it.status == StudentStatus.PENDENTE.name }, AmberKinetic),
        Triple(StudentStatus.SUSPENSO, students.count { it.status == StudentStatus.SUSPENSO.name }, CoralAlert),
        Triple(StudentStatus.INATIVO, students.count { it.status == StudentStatus.INATIVO.name }, CobaltAccent)
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        metrics.forEach { (status, count, accent) ->
            val selected = selectedStatus == status
            Surface(
                onClick = { onSelectStatus(status) },
                color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentCard(
    student: Student,
    canAccessFinance: Boolean,
    onClick: () -> Unit,
    onCheckIn: () -> Unit
) {
    val initials = student.name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "TB" }

    val statusColor: Color = when (StudentStatus.fromRaw(student.status)) {
        StudentStatus.ATIVO -> EmeraldPrimary
        StudentStatus.PENDENTE -> AmberKinetic
        StudentStatus.SUSPENSO -> CoralAlert
        StudentStatus.INATIVO -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val code = student.enrollmentCode.ifBlank {
        if (student.id.isNotBlank()) "TB-${student.id.take(5).uppercase()}" else ""
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("student_card_${student.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.14f))
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (code.isNotBlank()) {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (canAccessFinance) {
                        "${student.planName} • ${formatCentsBrl(student.monthlyFeeCents)} (Venc. dia ${student.dueDay})"
                    } else {
                        "${student.planName} • ${Modality.fromRaw(student.modality).label}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val contactPreview = buildList {
                    if (student.phone.isNotBlank()) add(student.phone)
                    if (student.email.isNotBlank()) add(student.email)
                }.joinToString(" • ")

                if (contactPreview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (student.phone.isNotBlank()) Icons.Filled.Phone else Icons.Filled.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = contactPreview,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudentStatusBadge(student.status)
                    ModalityBadge(student.modality)
                    StatusPill(
                        label = "${student.checkInsCount}x check-in",
                        containerColor = EmeraldPrimary.copy(alpha = 0.12f),
                        contentColor = EmeraldPrimary
                    )
                }
            }
            IconButton(
                onClick = onCheckIn,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("student_checkin_${student.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.HowToReg,
                    contentDescription = "Registrar check-in de ${student.name}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
