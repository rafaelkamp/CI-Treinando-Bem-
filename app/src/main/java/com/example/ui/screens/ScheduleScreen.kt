package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Room
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClassStatus
import com.example.data.DayOfWeekBr
import com.example.data.GymClass
import com.example.data.Modality
import com.example.data.Student
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ModalityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.UiState

@Composable
fun ScheduleScreen(
    classesState: UiState<List<GymClass>>,
    students: List<Student>,
    canManageSchedule: Boolean,
    defaultStudentName: String = "",
    showDialog: Boolean,
    editingClass: GymClass?,
    onOpenAddDialog: () -> Unit,
    onOpenEditDialog: (GymClass) -> Unit,
    onDismissDialog: () -> Unit,
    onSaveClass: (GymClass) -> Unit,
    onReserveSpot: (GymClass, String, Student?) -> Unit,
    onCancelReservation: (GymClass, String) -> Unit,
    onUpdateCapacityAndStatus: (GymClass, Long, ClassStatus) -> Unit,
    onDeleteClass: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDay by remember { mutableStateOf<DayOfWeekBr?>(null) }
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Reservas (Aluno), 1 = Capacidade (Instrutor)
    var reserveTarget by remember { mutableStateOf<GymClass?>(null) }
    var manageTarget by remember { mutableStateOf<GymClass?>(null) }

    val effectiveInstructorMode = canManageSchedule && selectedMode == 1

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (canManageSchedule) {
                FloatingActionButton(
                    onClick = onOpenAddDialog,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_class_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Nova Aula")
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
                TreinandoBemScreenHeader(
                    title = if (canManageSchedule) "Agenda, Reservas & Turmas" else "Agenda & Reservar Aulas"
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (canManageSchedule) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedMode == 0,
                            onClick = { selectedMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("schedule_mode_student")
                        ) {
                            Text(
                                text = "Reservar Vaga",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                        SegmentedButton(
                            selected = selectedMode == 1,
                            onClick = { selectedMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("schedule_mode_instructor")
                        ) {
                            Text(
                                text = "Modo Instrutor",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedDay == null,
                        onClick = { selectedDay = null },
                        label = { Text("Todos os dias") }
                    )
                    DayOfWeekBr.entries.forEach { day ->
                        FilterChip(
                            selected = selectedDay == day,
                            onClick = { selectedDay = if (selectedDay == day) null else day },
                            label = { Text(day.label) }
                        )
                    }
                }
            }

            when (classesState) {
                is UiState.Loading -> LoadingStateBox()
                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(classesState.message) }
                is UiState.Success -> {
                    val filtered = remember(classesState.data, selectedDay) {
                        if (selectedDay == null) classesState.data
                        else classesState.data.filter { it.dayOfWeek == selectedDay?.name }
                    }
                    if (filtered.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.CalendarMonth,
                                title = "Nenhuma aula agendada",
                                subtitle = if (canManageSchedule) {
                                    "Monte a grade de horários para que os alunos reservem vagas e os instrutores controlem a capacidade."
                                } else {
                                    "Ainda não há horários publicados na grade para este dia."
                                },
                                actionLabel = if (canManageSchedule) "Criar Horário de Aula" else null,
                                onActionClick = if (canManageSchedule) onOpenAddDialog else null
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { gymClass ->
                                GymClassCard(
                                    gymClass = gymClass,
                                    canManageSchedule = canManageSchedule,
                                    isInstructorMode = effectiveInstructorMode,
                                    onReserveClick = { reserveTarget = gymClass },
                                    onManageRosterClick = { manageTarget = gymClass },
                                    onAdjustCapacity = { delta ->
                                        val nextCap = (gymClass.maxCapacity + delta).coerceIn(1L, 200L)
                                        onUpdateCapacityAndStatus(
                                            gymClass,
                                            nextCap,
                                            ClassStatus.fromRaw(gymClass.classStatus)
                                        )
                                    },
                                    onEdit = { onOpenEditDialog(gymClass) },
                                    onDelete = { onDeleteClass(gymClass.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog && canManageSchedule) {
        GymClassFormDialog(
            initial = editingClass,
            onDismiss = onDismissDialog,
            onConfirm = onSaveClass
        )
    }

    reserveTarget?.let { target ->
        val freshTarget = (classesState as? UiState.Success)?.data?.firstOrNull { it.id == target.id } ?: target
        ReserveSpotDialog(
            gymClass = freshTarget,
            students = students,
            defaultStudentName = defaultStudentName,
            onDismiss = { reserveTarget = null },
            onConfirm = { studentName, matched ->
                onReserveSpot(freshTarget, studentName, matched)
                reserveTarget = null
            }
        )
    }

    manageTarget?.let { target ->
        val freshTarget = (classesState as? UiState.Success)?.data?.firstOrNull { it.id == target.id } ?: target
        ClassRosterAndCapacitySheet(
            gymClass = freshTarget,
            canManageSchedule = canManageSchedule,
            defaultStudentName = defaultStudentName,
            onDismiss = { manageTarget = null },
            onReserveAnother = {
                manageTarget = null
                reserveTarget = freshTarget
            },
            onCancelReservation = { studentName ->
                onCancelReservation(freshTarget, studentName)
            },
            onUpdateCapacityAndStatus = { newCap, newStatus ->
                onUpdateCapacityAndStatus(freshTarget, newCap, newStatus)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GymClassCard(
    gymClass: GymClass,
    canManageSchedule: Boolean,
    isInstructorMode: Boolean,
    onReserveClick: () -> Unit,
    onManageRosterClick: () -> Unit,
    onAdjustCapacity: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val enrolled = maxOf(gymClass.enrolledCount, gymClass.reservedStudentNames.size.toLong())
    val ratio = if (gymClass.maxCapacity > 0L) {
        (enrolled.toFloat() / gymClass.maxCapacity.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val status = ClassStatus.fromRaw(gymClass.classStatus)
    val isCancelled = status == ClassStatus.CANCELADA
    val isFull = enrolled >= gymClass.maxCapacity

    val progressColor = when {
        isCancelled -> MaterialTheme.colorScheme.onSurfaceVariant
        isFull -> CoralAlert
        ratio >= 0.8f -> AmberKinetic
        else -> EmeraldPrimary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onManageRosterClick)
            .testTag("class_card_${gymClass.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${DayOfWeekBr.fromRaw(gymClass.dayOfWeek).label} • ${gymClass.timeSlot}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        ModalityBadge(gymClass.modality)
                    }
                }
                if (canManageSchedule) {
                    Spacer(Modifier.width(4.dp))
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar aula")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Remover aula",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = gymClass.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                ClassStatusBadge(status)
            }

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = gymClass.instructor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (gymClass.room.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Room,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = gymClass.room,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (gymClass.wodDescription.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = gymClass.wodDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val spotsLeft = (gymClass.maxCapacity - enrolled).coerceAtLeast(0L)
                Text(
                    text = if (isFull) {
                        "Lotada ($enrolled/${gymClass.maxCapacity}) • ${gymClass.waitlistStudentNames.size} na espera"
                    } else {
                        "$spotsLeft vaga(s) livre(s) • $enrolled/${gymClass.maxCapacity} reservadas"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = progressColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(ratio * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = progressColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            if (gymClass.reservedStudentNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Reservados: ${gymClass.reservedStudentNames.take(3).joinToString(", ")}" +
                        if (gymClass.reservedStudentNames.size > 3) " +${gymClass.reservedStudentNames.size - 3}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (!isInstructorMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onManageRosterClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(0.75f)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Turma", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onReserveClick,
                        enabled = !isCancelled,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFull) AmberKinetic else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("reserve_spot_${gymClass.id}")
                    ) {
                        Icon(
                            if (isFull) Icons.Filled.HourglassTop else Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                isCancelled -> "Cancelada"
                                isFull -> "Lista de Espera"
                                else -> "Reservar Vaga"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onAdjustCapacity(-1L) },
                        enabled = gymClass.maxCapacity > maxOf(1L, enrolled),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("decrease_cap_${gymClass.id}")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Reduzir capacidade", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Vaga", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { onAdjustCapacity(1L) },
                        enabled = gymClass.maxCapacity < 200L,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("increase_cap_${gymClass.id}")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Aumentar capacidade", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Vaga", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onManageRosterClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manage_roster_${gymClass.id}")
                    ) {
                        Icon(Icons.Filled.EventSeat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gerenciar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassStatusBadge(status: ClassStatus) {
    val (bg, fg) = when (status) {
        ClassStatus.AGENDADA -> CobaltAccent.copy(alpha = 0.12f) to CobaltAccent
        ClassStatus.EM_ANDAMENTO -> EmeraldPrimary.copy(alpha = 0.14f) to EmeraldPrimary
        ClassStatus.CONCLUIDA -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ClassStatus.CANCELADA -> CoralAlert.copy(alpha = 0.14f) to CoralAlert
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg)
}

@Composable
private fun ReserveSpotDialog(
    gymClass: GymClass,
    students: List<Student>,
    defaultStudentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Student?) -> Unit
) {
    val availableStudents = remember(students, gymClass.reservedStudentNames, gymClass.waitlistStudentNames) {
        students.filter { st ->
            gymClass.reservedStudentNames.none { it.equals(st.name, ignoreCase = true) } &&
                gymClass.waitlistStudentNames.none { it.equals(st.name, ignoreCase = true) }
        }
    }
    var customName by remember(defaultStudentName) { mutableStateOf(defaultStudentName) }
    var selectedStudent by remember { mutableStateOf<Student?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val enrolled = maxOf(gymClass.enrolledCount, gymClass.reservedStudentNames.size.toLong())
    val isFull = enrolled >= gymClass.maxCapacity

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFull) "Entrar na Lista de Espera" else "Reservar Vaga na Turma") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "${gymClass.title} • ${DayOfWeekBr.fromRaw(gymClass.dayOfWeek).fullName} às ${gymClass.timeSlot}",
                    style = MaterialTheme.typography.titleSmall
                )
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (availableStudents.isNotEmpty()) {
                    Text(
                        text = "Selecione um aluno cadastrado:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        availableStudents.forEach { st ->
                            FilterChip(
                                selected = selectedStudent?.id == st.id,
                                onClick = {
                                    selectedStudent = if (selectedStudent?.id == st.id) null else st
                                    if (selectedStudent != null) customName = st.name
                                },
                                label = { Text(st.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customName,
                    onValueChange = {
                        customName = it
                        selectedStudent = students.firstOrNull { st -> st.name.equals(it.trim(), ignoreCase = true) }
                    },
                    label = { Text("Nome do aluno *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reserve_student_name_input")
                )
                if (isFull) {
                    Text(
                        text = "A turma atingiu o limite de ${gymClass.maxCapacity} vagas. O aluno será adicionado à lista de espera e promovido automaticamente se surgir vaga.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberKinetic
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = customName.trim()
                    if (clean.isEmpty()) {
                        errorText = "Informe ou selecione o aluno."
                    } else {
                        onConfirm(clean, selectedStudent)
                    }
                },
                modifier = Modifier.testTag("confirm_reserve_button")
            ) {
                Text(if (isFull) "Confirmar Fila" else "Confirmar Reserva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassRosterAndCapacitySheet(
    gymClass: GymClass,
    canManageSchedule: Boolean,
    defaultStudentName: String,
    onDismiss: () -> Unit,
    onReserveAnother: () -> Unit,
    onCancelReservation: (String) -> Unit,
    onUpdateCapacityAndStatus: (Long, ClassStatus) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val enrolled = maxOf(gymClass.enrolledCount, gymClass.reservedStudentNames.size.toLong())
    val minAllowedCap = maxOf(1L, enrolled)
    val currentStatus = ClassStatus.fromRaw(gymClass.classStatus)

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
            Text(
                text = gymClass.title,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${DayOfWeekBr.fromRaw(gymClass.dayOfWeek).fullName} • ${gymClass.timeSlot} • Prof. ${gymClass.instructor}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (canManageSchedule) {
                // Instructor capacity controls
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Gestão de Capacidade (Instrutor)", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "$enrolled ocupadas de ${gymClass.maxCapacity} vagas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (gymClass.maxCapacity > minAllowedCap) {
                                            onUpdateCapacityAndStatus(gymClass.maxCapacity - 1L, currentStatus)
                                        }
                                    },
                                    enabled = gymClass.maxCapacity > minAllowedCap,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Diminuir vagas")
                                }
                                Text(
                                    text = "${gymClass.maxCapacity}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = {
                                        if (gymClass.maxCapacity < 200L) {
                                            onUpdateCapacityAndStatus(gymClass.maxCapacity + 1L, currentStatus)
                                        }
                                    },
                                    enabled = gymClass.maxCapacity < 200L,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Aumentar vagas")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Status da turma", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            ClassStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = currentStatus == st,
                                    onClick = { onUpdateCapacityAndStatus(gymClass.maxCapacity, st) },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Vagas Reservadas (${gymClass.reservedStudentNames.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onReserveAnother) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reservar", maxLines = 1)
                }
            }

            if (gymClass.reservedStudentNames.isEmpty()) {
                Text(
                    text = "Nenhum aluno reservou vaga nesta turma ainda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                gymClass.reservedStudentNames.forEach { studentName ->
                    val canRemoveEntry = canManageSchedule ||
                        (defaultStudentName.isNotBlank() && studentName.equals(defaultStudentName, ignoreCase = true))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = studentName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (canRemoveEntry) {
                                IconButton(
                                    onClick = { onCancelReservation(studentName) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Cancelar reserva de $studentName",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (gymClass.waitlistStudentNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Lista de Espera (${gymClass.waitlistStudentNames.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberKinetic
                )
                Spacer(modifier = Modifier.height(6.dp))
                gymClass.waitlistStudentNames.forEachIndexed { idx, studentName ->
                    val canRemoveWaitlist = canManageSchedule ||
                        (defaultStudentName.isNotBlank() && studentName.equals(defaultStudentName, ignoreCase = true))
                    Surface(
                        color = AmberKinetic.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${idx + 1}º $studentName",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (canRemoveWaitlist) {
                                IconButton(
                                    onClick = { onCancelReservation(studentName) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remover da fila $studentName",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymClassFormDialog(
    initial: GymClass?,
    onDismiss: () -> Unit,
    onConfirm: (GymClass) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var modality by remember { mutableStateOf(Modality.fromRaw(initial?.modality ?: Modality.FUNCIONAL.name)) }
    var instructor by remember { mutableStateOf(initial?.instructor ?: "") }
    var dayOfWeek by remember { mutableStateOf(DayOfWeekBr.fromRaw(initial?.dayOfWeek ?: DayOfWeekBr.SEG.name)) }
    var timeSlot by remember { mutableStateOf(initial?.timeSlot ?: "07:00") }
    var room by remember { mutableStateOf(initial?.room ?: "Arena Principal") }
    var maxCapText by remember { mutableStateOf((initial?.maxCapacity ?: 16L).toString()) }
    var wodDescription by remember { mutableStateOf(initial?.wodDescription ?: "") }
    var modalityMenuOpen by remember { mutableStateOf(false) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nova Aula" else "Editar Aula") },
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
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título da aula *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("class_title_input")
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
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Professor / Treinador *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = dayMenuOpen,
                        onExpandedChange = { dayMenuOpen = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = dayOfWeek.fullName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Dia") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayMenuOpen) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dayMenuOpen,
                            onDismissRequest = { dayMenuOpen = false }
                        ) {
                            DayOfWeekBr.entries.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d.fullName) },
                                    onClick = {
                                        dayOfWeek = d
                                        dayMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Horário *") },
                        singleLine = true,
                        modifier = Modifier.width(105.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("Sala / Espaço") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxCapText,
                        onValueChange = { maxCapText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Vagas") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(92.dp)
                    )
                }
                OutlinedTextField(
                    value = wodDescription,
                    onValueChange = { wodDescription = it },
                    label = { Text("WOD / Foco da aula") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanInst = instructor.trim()
                    val cleanTime = timeSlot.trim()
                    val minCap = maxOf(1L, initial?.enrolledCount ?: 0L, initial?.reservedStudentNames?.size?.toLong() ?: 0L)
                    val cap = (maxCapText.toLongOrNull() ?: 16L).coerceIn(minCap, 200L)
                    when {
                        cleanTitle.isEmpty() -> errorText = "Informe o título da aula."
                        cleanInst.isEmpty() -> errorText = "Informe o professor."
                        cleanTime.isEmpty() -> errorText = "Informe o horário."
                        else -> onConfirm(
                            (initial ?: GymClass()).copy(
                                title = cleanTitle,
                                modality = modality.name,
                                instructor = cleanInst,
                                dayOfWeek = dayOfWeek.name,
                                timeSlot = cleanTime,
                                room = room.trim(),
                                maxCapacity = cap,
                                wodDescription = wodDescription.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_class_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
