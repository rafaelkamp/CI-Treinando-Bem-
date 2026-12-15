package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Modality
import com.example.data.PhysicalAssessment
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.WorkoutPlan
import com.example.data.formatCentsBrl
import com.example.data.parseBrlInputToCents
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ModalityBadge
import com.example.ui.components.StudentStatusBadge
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.viewmodel.UiState

@Composable
fun StudentsScreen(
    studentsState: UiState<List<Student>>,
    workouts: List<WorkoutPlan>,
    assessments: List<PhysicalAssessment>,
    showDialog: Boolean,
    editingStudent: Student?,
    onOpenAddDialog: () -> Unit,
    onOpenEditDialog: (Student) -> Unit,
    onDismissDialog: () -> Unit,
    onSaveStudent: (Student) -> Unit,
    onCheckInStudent: (Student) -> Unit,
    onUpdateStatus: (String, StudentStatus) -> Unit,
    onDeleteStudent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<StudentStatus?>(null) }
    var detailStudent by remember { mutableStateOf<Student?>(null) }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAddDialog,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Novo Aluno")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar por nome, plano ou modalidade...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = { Text("Todos") }
                    )
                    StudentStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = {
                                selectedStatus = if (selectedStatus == status) null else status
                            },
                            label = { Text(status.label) }
                        )
                    }
                }
            }

            when (studentsState) {
                is UiState.Loading -> LoadingStateBox()
                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(studentsState.message) }
                is UiState.Success -> {
                    val filtered = remember(studentsState.data, searchQuery, selectedStatus) {
                        studentsState.data.filter { student ->
                            val matchesStatus = selectedStatus == null || student.status == selectedStatus?.name
                            val q = searchQuery.trim().lowercase()
                            val matchesQuery = q.isEmpty() ||
                                student.name.lowercase().contains(q) ||
                                student.planName.lowercase().contains(q) ||
                                Modality.fromRaw(student.modality).label.lowercase().contains(q)
                            matchesStatus && matchesQuery
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.Groups,
                                title = if (studentsState.data.isEmpty()) "Nenhum aluno cadastrado" else "Nenhum aluno encontrado",
                                subtitle = if (studentsState.data.isEmpty()) {
                                    "Cadastre os alunos do Centro Integrado Treinando Bem para gerenciar contratos, check-ins e evolução."
                                } else {
                                    "Ajuste a busca ou o filtro de situação."
                                },
                                actionLabel = if (studentsState.data.isEmpty()) "Cadastrar Aluno" else null,
                                onActionClick = if (studentsState.data.isEmpty()) onOpenAddDialog else null
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { student ->
                                StudentCard(
                                    student = student,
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
        (studentsState as? UiState.Success)?.data?.firstOrNull { it.id == current.id } ?: current
    }
    if (activeDetail != null) {
        StudentDetailSheet(
            student = activeDetail,
            workouts = workouts.filter { it.studentName.equals(activeDetail.name, ignoreCase = true) },
            assessments = assessments.filter { it.studentName.equals(activeDetail.name, ignoreCase = true) },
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
            }
        )
    }

    if (showDialog) {
        StudentFormDialog(
            initial = editingStudent,
            onDismiss = onDismissDialog,
            onConfirm = onSaveStudent
        )
    }
}

@Composable
private fun StudentCard(
    student: Student,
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
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${student.planName} • ${formatCentsBrl(student.monthlyFeeCents)} (Dia ${student.dueDay})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudentStatusBadge(student.status)
                    ModalityBadge(student.modality)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentDetailSheet(
    student: Student,
    workouts: List<WorkoutPlan>,
    assessments: List<PhysicalAssessment>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCheckIn: () -> Unit,
    onUpdateStatus: (StudentStatus) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudentStatusBadge(student.status)
                        ModalityBadge(student.modality)
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar aluno")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir aluno",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${student.planName} • ${formatCentsBrl(student.monthlyFeeCents)}/mês (Venc. dia ${student.dueDay})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Check-ins acumulados: ${student.checkInsCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (student.phone.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(student.phone, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (student.email.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(student.email, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (student.notes.isNotBlank()) {
                        Text(
                            text = "Obs.: ${student.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text("Situação rápida", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                StudentStatus.entries.forEach { st ->
                    FilterChip(
                        selected = student.status == st.name,
                        onClick = { onUpdateStatus(st) },
                        leadingIcon = if (student.status == st.name) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(st.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onCheckIn,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check-in")
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar Ficha")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Treinos vinculados (${workouts.size}) • Avaliações (${assessments.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            workouts.take(3).forEach { wk ->
                Text(
                    text = "• ${wk.title} (${wk.durationMinutes} min)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            assessments.take(2).forEach { asmt ->
                Text(
                    text = "• Peso ${"%.1f".format(asmt.weightKg)} kg • IMC ${"%.1f".format(asmt.bmi)} • BF ${"%.1f".format(asmt.bodyFatPercent)}%",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentFormDialog(
    initial: Student?,
    onDismiss: () -> Unit,
    onConfirm: (Student) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var modality by remember { mutableStateOf(Modality.fromRaw(initial?.modality ?: Modality.MUSCULACAO.name)) }
    var status by remember { mutableStateOf(StudentStatus.fromRaw(initial?.status ?: StudentStatus.ATIVO.name)) }
    var planName by remember { mutableStateOf(initial?.planName ?: "Plano Mensal") }
    var feeText by remember {
        mutableStateOf(
            if (initial != null && initial.monthlyFeeCents > 0L) {
                (initial.monthlyFeeCents / 100.0).toString().replace(".", ",")
            } else "169,90"
        )
    }
    var dueDayText by remember { mutableStateOf((initial?.dueDay ?: 10L).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var modalityMenuOpen by remember { mutableStateOf(false) }
    var statusMenuOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo Aluno" else "Editar Aluno") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome completo *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Telefone / WhatsApp") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Dia venc.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(92.dp)
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("E-mail") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = modalityMenuOpen,
                    onExpandedChange = { modalityMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = modality.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Modalidade") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modalityMenuOpen) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = modalityMenuOpen,
                        onDismissRequest = { modalityMenuOpen = false }
                    ) {
                        Modality.entries.forEach { mod ->
                            DropdownMenuItem(
                                text = { Text(mod.label) },
                                onClick = {
                                    modality = mod
                                    modalityMenuOpen = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = statusMenuOpen,
                    onExpandedChange = { statusMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = status.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Situação") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusMenuOpen) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = statusMenuOpen,
                        onDismissRequest = { statusMenuOpen = false }
                    ) {
                        StudentStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    status = st
                                    statusMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = planName,
                        onValueChange = { planName = it },
                        label = { Text("Plano") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Valor (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações / Objetivos") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    val cents = parseBrlInputToCents(feeText)
                    val due = dueDayText.toLongOrNull()?.coerceIn(1L, 31L) ?: 10L
                    when {
                        trimmed.isEmpty() -> errorText = "Informe o nome do aluno."
                        cents == null -> errorText = "Valor da mensalidade inválido."
                        else -> onConfirm(
                            (initial ?: Student()).copy(
                                name = trimmed,
                                phone = phone.trim(),
                                email = email.trim(),
                                modality = modality.name,
                                status = status.name,
                                planName = planName.trim().ifEmpty { "Plano Mensal" },
                                monthlyFeeCents = cents,
                                dueDay = due,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
