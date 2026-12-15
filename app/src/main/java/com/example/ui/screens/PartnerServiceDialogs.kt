package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.PartnerReportExporter
import com.example.data.PartnerServiceAttendance
import com.example.data.PartnerServiceType
import com.example.data.PartnerSettlementStatus
import com.example.data.PaymentMethod
import com.example.data.ReportFormat
import com.example.data.Student
import com.example.data.formatCentsBrl
import com.example.data.parseBrlInputToCents
import com.example.data.summarizePartnerAttendances
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

private fun deriveMonthFromBrDate(dateStr: String, fallback: String): String {
    val parts = dateStr.trim().split("/")
    return if (parts.size == 3 && parts[1].length == 2 && parts[2].length == 4) {
        "${parts[1]}/${parts[2]}"
    } else {
        fallback
    }
}

private fun centsToInput(cents: Long): String =
    if (cents > 0L) String.format(java.util.Locale("pt", "BR"), "%.2f", cents / 100.0) else ""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartnerAttendanceFormDialog(
    initial: PartnerServiceAttendance?,
    knownProviders: List<String>,
    students: List<Student>,
    canAccessFinance: Boolean,
    defaultCompetenceMonth: String,
    onDismiss: () -> Unit,
    onConfirm: (PartnerServiceAttendance) -> Unit
) {
    val isEditing = initial != null
    var serviceType by remember {
        mutableStateOf(PartnerServiceType.fromRaw(initial?.serviceType ?: PartnerServiceType.MASSOTERAPIA.name))
    }
    var providerName by remember { mutableStateOf(initial?.providerName ?: "") }
    var clientName by remember { mutableStateOf(initial?.clientName ?: "") }
    var serviceDate by remember { mutableStateOf(initial?.serviceDate?.ifBlank { currentBrDate() } ?: currentBrDate()) }
    var competenceMonth by remember {
        mutableStateOf(initial?.competenceMonth?.ifBlank { defaultCompetenceMonth } ?: defaultCompetenceMonth)
    }
    var timeSlot by remember { mutableStateOf(initial?.timeSlot?.ifBlank { "14:00" } ?: "14:00") }
    var roomOrSpace by remember {
        mutableStateOf(initial?.roomOrSpace?.ifBlank { serviceType.defaultSpace } ?: serviceType.defaultSpace)
    }
    var grossText by remember { mutableStateOf(centsToInput(initial?.grossAmountCents ?: 0L)) }
    var sharePercent by remember {
        mutableIntStateOf((initial?.studioSharePercent ?: serviceType.defaultSharePercent).toInt())
    }
    var studioFeeText by remember { mutableStateOf(centsToInput(initial?.studioFeeCents ?: 0L)) }
    var settlementStatus by remember {
        mutableStateOf(PartnerSettlementStatus.fromRaw(initial?.settlementStatus ?: PartnerSettlementStatus.PENDENTE.name))
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedGross = parseBrlInputToCents(grossText) ?: 0L
    val parsedFee = parseBrlInputToCents(studioFeeText) ?: 0L
    val previewPartnerNet = (parsedGross - parsedFee).coerceAtLeast(0L)

    fun recalcFeeFromPercent(gross: Long, pct: Int) {
        val fee = ((gross * pct) / 100.0).roundToLong()
        studioFeeText = centsToInput(fee)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEditing) "Editar Atendimento" else "Registrar Serviço Terceiro")
        },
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

                Text("Serviço utilizado", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PartnerServiceType.entries.forEach { svc ->
                        FilterChip(
                            selected = serviceType == svc,
                            onClick = {
                                val previousDefault = serviceType.defaultSpace
                                serviceType = svc
                                if (roomOrSpace.isBlank() || roomOrSpace == previousDefault) {
                                    roomOrSpace = svc.defaultSpace
                                }
                                if (initial == null) {
                                    sharePercent = svc.defaultSharePercent.toInt()
                                    if (parsedGross > 0L) {
                                        recalcFeeFromPercent(parsedGross, sharePercent)
                                    }
                                }
                            },
                            label = { Text(svc.shortLabel) },
                            modifier = Modifier.testTag("form_service_${svc.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = providerName,
                    onValueChange = { providerName = it.take(80) },
                    label = { Text("Profissional / Parceiro *") },
                    placeholder = { Text("Ex.: Ana Paula (Masso), Prof. Lucas") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partner_provider_input")
                )

                if (knownProviders.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        knownProviders.take(6).forEach { prov ->
                            FilterChip(
                                selected = providerName.equals(prov, ignoreCase = true),
                                onClick = { providerName = prov },
                                label = { Text(prov) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it.take(80) },
                    label = { Text("Cliente / Aluno atendido *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partner_client_input")
                )

                if (students.isNotEmpty() && clientName.isBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        students.take(6).forEach { st ->
                            FilterChip(
                                selected = false,
                                onClick = { clientName = st.name },
                                label = { Text(st.name) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serviceDate,
                        onValueChange = { next ->
                            serviceDate = next.take(20)
                            val derived = deriveMonthFromBrDate(next, "")
                            if (derived.isNotEmpty()) competenceMonth = derived
                        },
                        label = { Text("Data *") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it.take(20) },
                        label = { Text("Horário") },
                        placeholder = { Text("14:00") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = competenceMonth,
                        onValueChange = { competenceMonth = it.take(16) },
                        label = { Text("Competência *") },
                        placeholder = { Text("mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = roomOrSpace,
                        onValueChange = { roomOrSpace = it.take(40) },
                        label = { Text("Espaço / Sala") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }

                if (canAccessFinance) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = grossText,
                            onValueChange = { next ->
                                grossText = next
                                val cents = parseBrlInputToCents(next)
                                if (cents != null) {
                                    recalcFeeFromPercent(cents, sharePercent)
                                }
                            },
                            label = { Text("Valor Bruto (R$)") },
                            placeholder = { Text("120,00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("partner_gross_input")
                        )
                        OutlinedTextField(
                            value = studioFeeText,
                            onValueChange = { next ->
                                studioFeeText = next
                                val fee = parseBrlInputToCents(next)
                                if (fee != null && parsedGross > 0L) {
                                    sharePercent = ((fee * 100.0) / parsedGross).toInt().coerceIn(0, 100)
                                }
                            },
                            label = { Text("Repasse Espaço") },
                            placeholder = { Text("36,00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("partner_fee_input")
                        )
                    }

                    Text("Percentual rápido do espaço", style = MaterialTheme.typography.labelMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(0, 20, 25, 30, 40, 50).forEach { pct ->
                            FilterChip(
                                selected = sharePercent == pct,
                                onClick = {
                                    sharePercent = pct
                                    if (parsedGross > 0L) {
                                        recalcFeeFromPercent(parsedGross, pct)
                                    }
                                },
                                label = { Text("$pct%") }
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Espaço Treinando Bem: ${formatCentsBrl(parsedFee)}  •  Líquido Parceiro: ${formatCentsBrl(previewPartnerNet)}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PartnerSettlementStatus.entries.forEach { st ->
                            FilterChip(
                                selected = settlementStatus == st,
                                onClick = { settlementStatus = st },
                                label = {
                                    Text(if (st == PartnerSettlementStatus.ACERTADO) "Repasse Acertado" else "Repasse Pendente")
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Observações (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanProvider = providerName.trim()
                    val cleanClient = clientName.trim()
                    val cleanDate = serviceDate.trim()
                    val cleanMonth = competenceMonth.trim()
                    when {
                        cleanProvider.isEmpty() -> errorText = "Informe o profissional terceiro."
                        cleanClient.isEmpty() -> errorText = "Informe o cliente ou aluno atendido."
                        cleanDate.length < 4 -> errorText = "Informe a data (dd/mm/aaaa)."
                        cleanMonth.length < 4 -> errorText = "Informe a competência (mm/aaaa)."
                        else -> {
                            onConfirm(
                                (initial ?: PartnerServiceAttendance()).copy(
                                    providerName = cleanProvider,
                                    serviceType = serviceType.name,
                                    clientName = cleanClient,
                                    serviceDate = cleanDate,
                                    competenceMonth = cleanMonth,
                                    timeSlot = timeSlot.trim(),
                                    roomOrSpace = roomOrSpace.trim().ifEmpty { serviceType.defaultSpace },
                                    grossAmountCents = if (canAccessFinance) parsedGross.coerceAtLeast(0L) else 0L,
                                    studioSharePercent = if (canAccessFinance) sharePercent.toLong().coerceIn(0L, 100L) else serviceType.defaultSharePercent,
                                    studioFeeCents = if (canAccessFinance) parsedFee.coerceAtLeast(0L) else 0L,
                                    settlementStatus = if (canAccessFinance) settlementStatus.name else PartnerSettlementStatus.PENDENTE.name,
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_partner_attendance_button")
            ) {
                Text(if (isEditing) "Atualizar" else "Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun PartnerMonthlyReportDialog(
    scopedAttendances: List<PartnerServiceAttendance>,
    allAttendances: List<PartnerServiceAttendance>,
    competenceMonth: String,
    scopeLabel: String,
    managerName: String,
    includeFinance: Boolean,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var formatIndex by remember { mutableIntStateOf(0) } // 0 = PDF Dashboard, 1 = Planilha CSV
    var useAllRecords by remember { mutableStateOf(false) }
    var recipientEmail by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }

    val selectedFormat = if (formatIndex == 0) ReportFormat.PDF else ReportFormat.CSV
    val targetList = if (useAllRecords) allAttendances else scopedAttendances
    val effectiveMonth = if (useAllRecords) "Geral" else competenceMonth
    val effectiveScope = if (useAllRecords) "Histórico Completo" else scopeLabel
    val summary = remember(targetList) { summarizePartnerAttendances(targetList) }

    val whatsappMessage = remember(targetList, effectiveMonth, effectiveScope, managerName, includeFinance) {
        PartnerReportExporter.buildStructuredShareMessage(
            attendances = targetList,
            competenceMonth = effectiveMonth,
            scopeLabel = effectiveScope,
            managerName = managerName,
            includeFinance = includeFinance,
            forWhatsApp = true
        )
    }

    val emailMessage = remember(targetList, effectiveMonth, effectiveScope, managerName, includeFinance) {
        PartnerReportExporter.buildStructuredShareMessage(
            attendances = targetList,
            competenceMonth = effectiveMonth,
            scopeLabel = effectiveScope,
            managerName = managerName,
            includeFinance = includeFinance,
            forWhatsApp = false
        )
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType)
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                when (selectedFormat) {
                    ReportFormat.CSV -> PartnerReportExporter.writeCsvToUri(
                        context, uri, targetList, effectiveMonth, effectiveScope, managerName, includeFinance
                    )
                    ReportFormat.PDF -> PartnerReportExporter.writePdfToUri(
                        context, uri, targetList, effectiveMonth, effectiveScope, managerName, includeFinance
                    )
                }
            }
            isWorking = false
            res.onSuccess {
                onNotify("Relatório de serviços terceiros salvo!")
                onDismiss()
            }.onFailure {
                onNotify(it.localizedMessage ?: "Falha ao salvar relatório.")
            }
        }
    }

    fun generateAndSend(action: (java.io.File) -> Unit) {
        isWorking = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                PartnerReportExporter.createShareableReportFile(
                    context = context,
                    attendances = targetList,
                    format = selectedFormat,
                    competenceMonth = effectiveMonth,
                    scopeLabel = effectiveScope,
                    managerName = managerName,
                    includeFinance = includeFinance
                )
            }
            isWorking = false
            res.onSuccess { file ->
                action(file)
                onDismiss()
            }.onFailure {
                onNotify(it.localizedMessage ?: "Falha ao gerar arquivo para envio.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text("Dashboard & Envio Mensal") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Gere a planilha ou o Dashboard PDF dos atendimentos de terceiros e encaminhe direto por WhatsApp ou E-mail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Formato do arquivo anexo", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = formatIndex == 0,
                        onClick = { formatIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("partner_export_pdf")
                    ) { Text("PDF", maxLines = 1, softWrap = false, textAlign = TextAlign.Center) }
                    SegmentedButton(
                        selected = formatIndex == 1,
                        onClick = { formatIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("partner_export_csv")
                    ) { Text("Planilha", maxLines = 1, softWrap = false, textAlign = TextAlign.Center) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useAllRecords,
                        onClick = { useAllRecords = false },
                        label = { Text("Filtro atual (${scopedAttendances.size})") }
                    )
                    FilterChip(
                        selected = useAllRecords,
                        onClick = { useAllRecords = true },
                        label = { Text("Tudo (${allAttendances.size})") }
                    )
                }

                OutlinedTextField(
                    value = recipientEmail,
                    onValueChange = { recipientEmail = it.trim() },
                    label = { Text("E-mail do destinatário (opcional)") },
                    placeholder = { Text("parceiro@exemplo.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Prévia da mensagem estruturada", style = MaterialTheme.typography.labelLarge)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = emailMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (includeFinance) {
                    Text(
                        text = "${summary.totalAttendances} atend. • Bruto ${formatCentsBrl(summary.totalGrossCents)} • Espaço ${formatCentsBrl(summary.totalStudioFeeCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            generateAndSend { file ->
                                PartnerReportExporter.launchWhatsAppShare(
                                    context = context,
                                    file = file,
                                    format = selectedFormat,
                                    messageText = whatsappMessage
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_partner_whatsapp_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    Button(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            generateAndSend { file ->
                                PartnerReportExporter.launchEmailShare(
                                    context = context,
                                    file = file,
                                    format = selectedFormat,
                                    subject = "Fechamento Mensal Treinando Bem ($effectiveMonth) — Serviços Terceiros",
                                    messageText = emailMessage,
                                    recipientEmail = recipientEmail
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_partner_email_button")
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("E-mail", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            createDocLauncher.launch(
                                PartnerReportExporter.defaultFileName(effectiveMonth, selectedFormat)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_partner_report_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salvar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            generateAndSend { file ->
                                PartnerReportExporter.launchGeneralShare(
                                    context = context,
                                    file = file,
                                    format = selectedFormat,
                                    subject = "Fechamento Mensal Treinando Bem ($effectiveMonth)",
                                    messageText = emailMessage
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Compartilhar", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@Composable
fun PartnerBatchSettleDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirm: (recordInCashFlow: Boolean, paymentMethod: PaymentMethod) -> Unit
) {
    var recordInCashFlow by remember { mutableStateOf(true) }
    var method by remember { mutableStateOf(PaymentMethod.PIX) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lançar entrada no Caixa", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Registra automaticamente a soma dos repasses no Fluxo de Caixa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = recordInCashFlow, onCheckedChange = { recordInCashFlow = it })
                }
                if (recordInCashFlow) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        PaymentMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(recordInCashFlow, method) }) {
                Text("Confirmar Acerto")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
