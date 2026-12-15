package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DayOfWeekBr
import com.example.data.FinancialTransaction
import com.example.data.GymClass
import com.example.data.Modality
import com.example.data.PhysicalAssessment
import com.example.data.ReportFormat
import com.example.data.Student
import com.example.data.StudentReportExporter
import com.example.data.StudentStatus
import com.example.data.TransactionStatus
import com.example.data.WorkoutPlan
import com.example.data.bmiClassification
import com.example.data.formatCentsBrl
import com.example.data.parseBrlInputToCents
import com.example.ui.components.ModalityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentStatusBadge
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun todayBrDate(): String =
    SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

private fun dialStudentPhone(context: Context, phone: String, onError: (String) -> Unit) {
    val digits = phone.filter { it.isDigit() || it == '+' }
    if (digits.isBlank()) {
        onError("Telefone inválido.")
        return
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    }.onFailure {
        onError("Não foi possível abrir o discador.")
    }
}

private fun emailStudent(context: Context, email: String, studentName: String, onError: (String) -> Unit) {
    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${email.trim()}")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "Centro Integrado Treinando Bem — Olá, $studentName")
        }
        context.startActivity(intent)
    }.onFailure {
        onError("Nenhum aplicativo de e-mail disponível.")
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentDetailSheet(
    student: Student,
    managerName: String,
    canEditStudents: Boolean,
    canAccessFinance: Boolean,
    workouts: List<WorkoutPlan>,
    assessments: List<PhysicalAssessment>,
    enrolledClasses: List<GymClass>,
    waitlistedClasses: List<GymClass>,
    transactions: List<FinancialTransaction>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCheckIn: () -> Unit,
    onUpdateStatus: (StudentStatus) -> Unit,
    onDelete: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val enrollmentCode = student.enrollmentCode.ifBlank {
        if (student.id.isNotBlank()) "TB-${student.id.take(5).uppercase()}" else "NOVA"
    }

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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = enrollmentCode,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StudentStatusBadge(student.status)
                        ModalityBadge(student.modality)
                    }
                }
                if (canEditStudents) {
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
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Matrícula e Plano
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Matrícula & Plano", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (canAccessFinance) {
                            "${student.planName} • ${formatCentsBrl(student.monthlyFeeCents)}/mês (Venc. dia ${student.dueDay})"
                        } else {
                            "${student.planName} • ${Modality.fromRaw(student.modality).label}"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (student.enrollmentDate.isNotBlank()) {
                        Text(
                            text = "Matriculado em: ${student.enrollmentDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Frequência acumulada: ${student.checkInsCount} check-in(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dados de Contato e Pessoais
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dados de Contato & Pessoais", style = MaterialTheme.typography.labelLarge, color = CobaltAccent)
                    ContactDetailRow(
                        icon = Icons.Filled.Phone,
                        label = "Telefone / WhatsApp",
                        value = student.phone.ifBlank { "Não informado" }
                    )
                    ContactDetailRow(
                        icon = Icons.Filled.Email,
                        label = "E-mail",
                        value = student.email.ifBlank { "Não informado" }
                    )
                    if (student.cpf.isNotBlank() || student.birthDate.isNotBlank()) {
                        val docLine = buildList {
                            if (student.cpf.isNotBlank()) add("CPF: ${student.cpf}")
                            if (student.birthDate.isNotBlank()) add("Nasc.: ${student.birthDate}")
                        }.joinToString(" • ")
                        ContactDetailRow(icon = Icons.Filled.Badge, label = "Documento", value = docLine)
                    }
                    if (student.address.isNotBlank()) {
                        ContactDetailRow(icon = Icons.Filled.LocationOn, label = "Endereço", value = student.address)
                    }
                    if (student.emergencyContact.isNotBlank()) {
                        ContactDetailRow(icon = Icons.Filled.Emergency, label = "Emergência", value = student.emergencyContact)
                    }
                    if (student.notes.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = "Observações: ${student.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (student.phone.isNotBlank() || student.email.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (student.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { dialStudentPhone(context, student.phone, onNotify) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ligar")
                                }
                            }
                            if (student.email.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { emailStudent(context, student.email, student.name, onNotify) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("E-mail")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (canEditStudents) {
                Text("Atualizar Status da Matrícula", style = MaterialTheme.typography.labelLarge)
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
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onCheckIn,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check-in", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (canEditStudents) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    StudentReportExporter.createShareableReportFile(
                                        context = context,
                                        students = listOf(student),
                                        format = ReportFormat.PDF,
                                        filterLabel = "Ficha Individual",
                                        managerName = managerName,
                                        prefix = "ficha_${student.name.lowercase().replace(" ", "_").take(20)}"
                                    )
                                }
                                res.onSuccess { file ->
                                    StudentReportExporter.launchShareIntent(
                                        context = context,
                                        file = file,
                                        format = ReportFormat.PDF,
                                        chooserTitle = "Exportar Ficha de ${student.name}"
                                    )
                                }.onFailure {
                                    onNotify(it.localizedMessage ?: "Falha ao gerar PDF da ficha.")
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_single_student_pdf")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ficha PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Acompanhamento integrado: Agenda, Financeiro, Treinos & Avaliações
            Text("Acompanhamento Integrado", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))

            if (enrolledClasses.isNotEmpty() || waitlistedClasses.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = CobaltAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Turmas na Agenda (${enrolledClasses.size} reservadas)", style = MaterialTheme.typography.labelLarge)
                }
                enrolledClasses.take(4).forEach { cls ->
                    Text(
                        text = "• ${cls.title} (${DayOfWeekBr.fromRaw(cls.dayOfWeek).label} ${cls.timeSlot} — ${cls.instructor})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                waitlistedClasses.take(2).forEach { cls ->
                    Text(
                        text = "• Lista de espera: ${cls.title} (${DayOfWeekBr.fromRaw(cls.dayOfWeek).label} ${cls.timeSlot})",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberKinetic,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (canAccessFinance && transactions.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Payments, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lançamentos Financeiros (${transactions.size})", style = MaterialTheme.typography.labelLarge)
                }
                transactions.take(3).forEach { tx ->
                    val statusLabel = TransactionStatus.fromRaw(tx.status).label
                    Text(
                        text = "• ${tx.title}: ${formatCentsBrl(tx.amountCents)} ($statusLabel)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Treinos (${workouts.size}) • Avaliações (${assessments.size})",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (workouts.isEmpty() && assessments.isEmpty()) {
                Text(
                    text = "Nenhum treino ou avaliação física vinculada ainda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                workouts.take(3).forEach { wk ->
                    Text(
                        text = "• Treino: ${wk.title} (${wk.durationMinutes} min)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                assessments.take(2).forEach { asmt ->
                    Text(
                        text = "• Avaliação: Peso ${"%.1f".format(asmt.weightKg)} kg • IMC ${"%.1f".format(asmt.bmi)} (${bmiClassification(asmt.bmi)}) • BF ${"%.1f".format(asmt.bodyFatPercent)}%",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ContactDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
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
    var enrollmentCode by remember { mutableStateOf(initial?.enrollmentCode ?: "") }
    var enrollmentDate by remember {
        mutableStateOf(initial?.enrollmentDate?.ifBlank { todayBrDate() } ?: todayBrDate())
    }
    var cpf by remember { mutableStateOf(initial?.cpf ?: "") }
    var birthDate by remember { mutableStateOf(initial?.birthDate ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var emergencyContact by remember { mutableStateOf(initial?.emergencyContact ?: "") }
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
        title = { Text(if (initial == null) "Cadastro de Aluno" else "Editar Ficha do Aluno") },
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

                Text(
                    text = "1. Identificação & Matrícula",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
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
                        value = enrollmentCode,
                        onValueChange = { enrollmentCode = it.take(24) },
                        label = { Text("Cód. matrícula") },
                        placeholder = { Text("Auto") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = enrollmentDate,
                        onValueChange = { enrollmentDate = it.take(20) },
                        label = { Text("Data matrícula") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cpf,
                        onValueChange = { cpf = it.take(20) },
                        label = { Text("CPF") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = { birthDate = it.take(20) },
                        label = { Text("Nascimento") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "2. Dados de Contato",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("Telefone / WhatsApp *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(100) },
                    label = { Text("E-mail") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_email_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(160) },
                    label = { Text("Endereço / Bairro") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it.take(100) },
                    label = { Text("Contato de emergência (Nome e tel.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "3. Status da Matrícula & Plano",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                ExposedDropdownMenuBox(
                    expanded = statusMenuOpen,
                    onExpandedChange = { statusMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = status.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status da matrícula") },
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
                ExposedDropdownMenuBox(
                    expanded = modalityMenuOpen,
                    onExpandedChange = { modalityMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = modality.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Modalidade principal") },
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
                    value = planName,
                    onValueChange = { planName = it.take(60) },
                    label = { Text("Plano") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Valor (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Dia venc.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Observações / Restrições / Objetivos") },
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
                                notes = notes.trim(),
                                enrollmentCode = enrollmentCode.trim(),
                                enrollmentDate = enrollmentDate.trim(),
                                cpf = cpf.trim(),
                                birthDate = birthDate.trim(),
                                address = address.trim(),
                                emergencyContact = emergencyContact.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text("Salvar Ficha")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun StudentReportExportDialog(
    allStudents: List<Student>,
    filteredStudents: List<Student>,
    currentFilterLabel: String,
    managerName: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFormatIndex by remember { mutableIntStateOf(0) } // 0 = PDF, 1 = CSV
    var scopeIndex by remember {
        mutableIntStateOf(if (filteredStudents.size < allStudents.size) 0 else 1)
    } // 0 = Filtrados, 1 = Todos
    var isWorking by remember { mutableStateOf(false) }

    val selectedFormat = if (selectedFormatIndex == 0) ReportFormat.PDF else ReportFormat.CSV
    val targetStudents = if (scopeIndex == 0) filteredStudents else allStudents
    val scopeLabel = if (scopeIndex == 0) currentFilterLabel else "Todos os alunos"

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType)
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                when (selectedFormat) {
                    ReportFormat.CSV -> StudentReportExporter.writeCsvToUri(
                        context, uri, targetStudents, scopeLabel, managerName
                    )
                    ReportFormat.PDF -> StudentReportExporter.writePdfToUri(
                        context, uri, targetStudents, scopeLabel, managerName
                    )
                }
            }
            isWorking = false
            result.onSuccess {
                onNotify("Relatório ${selectedFormat.extension.uppercase()} salvo com sucesso!")
                onDismiss()
            }.onFailure {
                onNotify(it.localizedMessage ?: "Não foi possível salvar o relatório.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Exportar Relatório de Alunos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Gere um relatório completo com status de matrícula, contatos, planos e frequência do Centro Integrado Treinando Bem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Formato do arquivo", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedFormatIndex == 0,
                        onClick = { selectedFormatIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("export_format_pdf")
                    ) {
                        Text("PDF", maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                    }
                    SegmentedButton(
                        selected = selectedFormatIndex == 1,
                        onClick = { selectedFormatIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("export_format_csv")
                    ) {
                        Text("CSV", maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                    }
                }

                Text("Base de alunos incluída", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = scopeIndex == 0,
                        onClick = { scopeIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text(
                            text = "Filtro (${filteredStudents.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    SegmentedButton(
                        selected = scopeIndex == 1,
                        onClick = { scopeIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text(
                            text = "Todos (${allStudents.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${targetStudents.size} aluno(s) serão exportados em ${selectedFormat.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        enabled = !isWorking && targetStudents.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            saveDocumentLauncher.launch(
                                StudentReportExporter.defaultFileName("alunos_treinando_bem", selectedFormat)
                            )
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("save_report_device_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salvar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    Button(
                        enabled = !isWorking && targetStudents.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            isWorking = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    StudentReportExporter.createShareableReportFile(
                                        context = context,
                                        students = targetStudents,
                                        format = selectedFormat,
                                        filterLabel = scopeLabel,
                                        managerName = managerName
                                    )
                                }
                                isWorking = false
                                res.onSuccess { file ->
                                    StudentReportExporter.launchShareIntent(context, file, selectedFormat)
                                    onDismiss()
                                }.onFailure {
                                    onNotify(it.localizedMessage ?: "Erro ao gerar relatório.")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("share_report_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Compartilhar",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}
