package com.example.ui.screens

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PhysicalAssessment
import com.example.data.WorkoutLevel
import com.example.data.WorkoutModality
import com.example.data.WorkoutPlan
import com.example.data.bmiClassification
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusPill
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.UiState

@Composable
fun WorkoutsScreen(
    workoutsState: UiState<List<WorkoutPlan>>,
    assessmentsState: UiState<List<PhysicalAssessment>>,
    canEditWorkouts: Boolean,
    showWorkoutDialog: Boolean,
    editingWorkout: WorkoutPlan?,
    onOpenAddWorkout: () -> Unit,
    onOpenEditWorkout: (WorkoutPlan) -> Unit,
    onDismissWorkoutDialog: () -> Unit,
    onSaveWorkout: (WorkoutPlan) -> Unit,
    onDeleteWorkout: (String) -> Unit,
    onSaveAssessment: (PhysicalAssessment) -> Unit,
    onDeleteAssessment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var modalityFilter by remember { mutableStateOf<WorkoutModality?>(null) }
    var showAssessmentDialog by remember { mutableStateOf(false) }
    var editingAssessment by remember { mutableStateOf<PhysicalAssessment?>(null) }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (canEditWorkouts) {
                FloatingActionButton(
                    onClick = {
                        if (selectedSegment == 0) {
                            onOpenAddWorkout()
                        } else {
                            editingAssessment = null
                            showAssessmentDialog = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("workouts_add_fab")
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = if (selectedSegment == 0) "Novo Treino" else "Nova Avaliação"
                    )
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
                TreinandoBemScreenHeader(title = "Treinos & Avaliações")
                Spacer(modifier = Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedSegment == 0,
                        onClick = { selectedSegment = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_treinos")
                    ) {
                        Text(
                            text = "Treinos / WOD",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    SegmentedButton(
                        selected = selectedSegment == 1,
                        onClick = { selectedSegment = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_avaliacoes")
                    ) {
                        Text(
                            text = "Avaliações",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (selectedSegment == 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    FilterChip(
                        selected = modalityFilter == null,
                        onClick = { modalityFilter = null },
                        label = { Text("Todos") }
                    )
                    WorkoutModality.entries.forEach { m ->
                        FilterChip(
                            selected = modalityFilter == m,
                            onClick = { modalityFilter = if (modalityFilter == m) null else m },
                            label = { Text(m.label) }
                        )
                    }
                }

                when (workoutsState) {
                    is UiState.Loading -> LoadingStateBox()
                    is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(workoutsState.message) }
                    is UiState.Success -> {
                        val filtered = remember(workoutsState.data, modalityFilter) {
                            if (modalityFilter == null) workoutsState.data
                            else workoutsState.data.filter { it.modality == modalityFilter?.name }
                        }
                        if (filtered.isEmpty()) {
                            Box(Modifier.padding(16.dp)) {
                                EmptyStateCard(
                                    icon = Icons.Filled.FitnessCenter,
                                    title = "Nenhum treino prescrito",
                                    subtitle = if (canEditWorkouts) {
                                        "Crie fichas de hipertrofia, WODs, funcional ou reabilitação para seus alunos."
                                    } else {
                                        "Os treinos e WODs publicados pelos professores aparecerão aqui."
                                    },
                                    actionLabel = if (canEditWorkouts) "Prescrever Treino" else null,
                                    onActionClick = if (canEditWorkouts) onOpenAddWorkout else null
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.id }) { workout ->
                                    WorkoutCard(
                                        workout = workout,
                                        canEditWorkouts = canEditWorkouts,
                                        onEdit = { onOpenEditWorkout(workout) },
                                        onDelete = { onDeleteWorkout(workout.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (assessmentsState) {
                    is UiState.Loading -> LoadingStateBox()
                    is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(assessmentsState.message) }
                    is UiState.Success -> {
                        if (assessmentsState.data.isEmpty()) {
                            Box(Modifier.padding(16.dp)) {
                                EmptyStateCard(
                                    icon = Icons.Filled.MonitorWeight,
                                    title = "Nenhuma avaliação física",
                                    subtitle = if (canEditWorkouts) {
                                        "Registre peso, estatura, % de gordura e circunferência abdominal com cálculo automático de IMC."
                                    } else {
                                        "Suas avaliações físicas registradas pelos profissionais aparecerão aqui."
                                    },
                                    actionLabel = if (canEditWorkouts) "Nova Avaliação" else null,
                                    onActionClick = if (canEditWorkouts) {
                                        {
                                            editingAssessment = null
                                            showAssessmentDialog = true
                                        }
                                    } else null
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(assessmentsState.data, key = { it.id }) { assessment ->
                                    AssessmentCard(
                                        assessment = assessment,
                                        canEditWorkouts = canEditWorkouts,
                                        onEdit = {
                                            editingAssessment = assessment
                                            showAssessmentDialog = true
                                        },
                                        onDelete = { onDeleteAssessment(assessment.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWorkoutDialog && canEditWorkouts) {
        WorkoutFormDialog(
            initial = editingWorkout,
            onDismiss = onDismissWorkoutDialog,
            onConfirm = onSaveWorkout
        )
    }

    if (showAssessmentDialog && canEditWorkouts) {
        AssessmentFormDialog(
            initial = editingAssessment,
            onDismiss = { showAssessmentDialog = false },
            onConfirm = {
                onSaveAssessment(it)
                showAssessmentDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkoutCard(
    workout: WorkoutPlan,
    canEditWorkouts: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (workout.studentName.isNotBlank()) {
                        Text(
                            text = "Aluno: ${workout.studentName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (canEditWorkouts) {
                    Spacer(Modifier.width(4.dp))
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar treino")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Excluir treino",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    label = WorkoutModality.fromRaw(workout.modality).label,
                    containerColor = CobaltAccent.copy(alpha = 0.12f),
                    contentColor = CobaltAccent
                )
                StatusPill(
                    label = WorkoutLevel.fromRaw(workout.level).label,
                    containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                    contentColor = EmeraldPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Icon(
                        Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${workout.durationMinutes} min",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = workout.exercisesText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun AssessmentCard(
    assessment: PhysicalAssessment,
    canEditWorkouts: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bmi = assessment.bmi
    val bmiLabel = bmiClassification(bmi)
    val bmiColor = when {
        bmi < 18.5 -> CobaltAccent
        bmi < 25.0 -> EmeraldPrimary
        bmi < 30.0 -> AmberKinetic
        else -> CoralAlert
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assessment_card_${assessment.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = assessment.studentName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        label = "IMC ${"%.1f".format(bmi)} • $bmiLabel",
                        containerColor = bmiColor.copy(alpha = 0.14f),
                        contentColor = bmiColor
                    )
                }
                if (canEditWorkouts) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar avaliação")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Excluir avaliação",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricMiniBlock("Peso", "${"%.1f".format(assessment.weightKg)} kg", Modifier.weight(1f))
                MetricMiniBlock("Altura", "${"%.0f".format(assessment.heightCm)} cm", Modifier.weight(1f))
                MetricMiniBlock("% Gordura", "${"%.1f".format(assessment.bodyFatPercent)}%", Modifier.weight(1f))
                MetricMiniBlock("Cintura", "${"%.0f".format(assessment.waistCm)} cm", Modifier.weight(1f))
            }

            if (assessment.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = assessment.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricMiniBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutFormDialog(
    initial: WorkoutPlan?,
    onDismiss: () -> Unit,
    onConfirm: (WorkoutPlan) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var modality by remember { mutableStateOf(WorkoutModality.fromRaw(initial?.modality ?: WorkoutModality.HIPERTROFIA.name)) }
    var level by remember { mutableStateOf(WorkoutLevel.fromRaw(initial?.level ?: WorkoutLevel.INTERMEDIARIO.name)) }
    var durationText by remember { mutableStateOf((initial?.durationMinutes ?: 50L).toString()) }
    var exercisesText by remember { mutableStateOf(initial?.exercisesText ?: "") }
    var modMenu by remember { mutableStateOf(false) }
    var levelMenu by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Prescrever Treino" else "Editar Treino") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título do treino / WOD *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workout_title_input")
                )
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Aluno (ou deixe vazio para modelo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = modMenu, onExpandedChange = { modMenu = it }) {
                    OutlinedTextField(
                        value = modality.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Modalidade") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modMenu) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = modMenu, onDismissRequest = { modMenu = false }) {
                        WorkoutModality.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.label) },
                                onClick = {
                                    modality = m
                                    modMenu = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = levelMenu,
                        onExpandedChange = { levelMenu = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = level.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Nível") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelMenu) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
                            WorkoutLevel.entries.forEach { l ->
                                DropdownMenuItem(
                                    text = { Text(l.label) },
                                    onClick = {
                                        level = l
                                        levelMenu = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Minutos") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(96.dp)
                    )
                }
                OutlinedTextField(
                    value = exercisesText,
                    onValueChange = { exercisesText = it },
                    label = { Text("Exercícios, séries e cargas *") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workout_exercises_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanEx = exercisesText.trim()
                    val duration = durationText.toLongOrNull()?.coerceIn(5L, 240L) ?: 50L
                    when {
                        cleanTitle.isEmpty() -> errorText = "Informe o título do treino."
                        cleanEx.isEmpty() -> errorText = "Descreva os exercícios."
                        else -> onConfirm(
                            (initial ?: WorkoutPlan()).copy(
                                title = cleanTitle,
                                studentName = studentName.trim(),
                                modality = modality.name,
                                level = level.name,
                                durationMinutes = duration,
                                exercisesText = cleanEx
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_workout_button")
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AssessmentFormDialog(
    initial: PhysicalAssessment?,
    onDismiss: () -> Unit,
    onConfirm: (PhysicalAssessment) -> Unit
) {
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var weightText by remember { mutableStateOf((initial?.weightKg ?: 70.0).toString()) }
    var heightText by remember { mutableStateOf((initial?.heightCm ?: 172.0).toString()) }
    var bfText by remember { mutableStateOf((initial?.bodyFatPercent ?: 18.0).toString()) }
    var waistText by remember { mutableStateOf((initial?.waistCm ?: 78.0).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nova Avaliação Física" else "Editar Avaliação") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Nome do aluno *") },
                    singleLine = true,
                    enabled = initial == null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.replace(",", ".") },
                        label = { Text("Peso (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.replace(",", ".") },
                        label = { Text("Altura (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bfText,
                        onValueChange = { bfText = it.replace(",", ".") },
                        label = { Text("% Gordura") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = waistText,
                        onValueChange = { waistText = it.replace(",", ".") },
                        label = { Text("Cintura (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações / Metas") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanStudent = studentName.trim()
                    val w = weightText.toDoubleOrNull()
                    val h = heightText.toDoubleOrNull()
                    val bf = bfText.toDoubleOrNull()
                    val waist = waistText.toDoubleOrNull()
                    when {
                        cleanStudent.isEmpty() -> errorText = "Informe o nome do aluno."
                        w == null || w !in 20.0..350.0 -> errorText = "Peso deve estar entre 20 e 350 kg."
                        h == null || h !in 80.0..250.0 -> errorText = "Altura deve estar entre 80 e 250 cm."
                        bf == null || bf !in 2.0..70.0 -> errorText = "% Gordura deve estar entre 2 e 70%."
                        waist == null || waist !in 30.0..200.0 -> errorText = "Cintura deve estar entre 30 e 200 cm."
                        else -> onConfirm(
                            (initial ?: PhysicalAssessment()).copy(
                                studentName = cleanStudent,
                                weightKg = w,
                                heightCm = h,
                                bodyFatPercent = bf,
                                waistCm = waist,
                                notes = notes.trim()
                            )
                        )
                    }
                }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
