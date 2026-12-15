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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Comanda
import com.example.data.ComandaStatus
import com.example.data.FinanceReportExporter
import com.example.data.FinancialTransaction
import com.example.data.PaymentMethod
import com.example.data.ReportFormat
import com.example.data.Student
import com.example.data.TransactionCategory
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.formatCentsBrl
import com.example.data.parseBrlInputToCents
import com.example.data.summarizeCashFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun currentCompetenceMonth(): String =
    SimpleDateFormat("MM/yyyy", Locale("pt", "BR")).format(Date())

fun currentBrDate(): String =
    SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormDialog(
    initial: FinancialTransaction? = null,
    defaultType: TransactionType = TransactionType.RECEITA,
    students: List<Student> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (FinancialTransaction) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (initial != null && initial.amountCents > 0L) {
                (initial.amountCents / 100.0).toString().replace(".", ",")
            } else ""
        )
    }
    var type by remember {
        mutableStateOf(
            if (initial != null) TransactionType.fromRaw(initial.type) else defaultType
        )
    }
    var category by remember {
        mutableStateOf(
            if (initial != null) TransactionCategory.fromRaw(initial.category)
            else if (defaultType == TransactionType.DESPESA) TransactionCategory.DESPESA_FIXA
            else TransactionCategory.MENSALIDADE
        )
    }
    var paymentMethod by remember {
        mutableStateOf(PaymentMethod.fromRaw(initial?.paymentMethod ?: PaymentMethod.PIX.name))
    }
    var status by remember {
        mutableStateOf(TransactionStatus.fromRaw(initial?.status ?: TransactionStatus.PAGO.name))
    }
    var dueDate by remember {
        mutableStateOf(initial?.dueDate?.ifBlank { currentBrDate() } ?: currentBrDate())
    }
    var competenceMonth by remember {
        mutableStateOf(initial?.competenceMonth?.ifBlank { currentCompetenceMonth() } ?: currentCompetenceMonth())
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var catMenu by remember { mutableStateOf(false) }
    var methodMenu by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo Lançamento Financeiro" else "Editar Lançamento") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (initial == null) {
                                    category = if (t == TransactionType.DESPESA) {
                                        TransactionCategory.DESPESA_FIXA
                                    } else {
                                        TransactionCategory.MENSALIDADE
                                    }
                                }
                            },
                            label = { Text(if (t == TransactionType.RECEITA) "A Receber / Receita" else "A Pagar / Despesa") }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TransactionStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(if (st == TransactionStatus.PAGO) "Já liquidado (Pago)" else "Em aberto (Pendente)") }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Descrição *") },
                    placeholder = {
                        Text(if (type == TransactionType.RECEITA) "Ex.: Mensalidade, Plano Trimestral" else "Ex.: Aluguel, Energia, Folha Prof.")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Valor (R$) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_amount_input")
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it.take(20) },
                        label = { Text("Vencimento") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = it.take(80) },
                        label = { Text(if (type == TransactionType.RECEITA) "Aluno / Pagador" else "Fornecedor / Favorecido") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = competenceMonth,
                        onValueChange = { competenceMonth = it.take(16) },
                        label = { Text("Comp.") },
                        placeholder = { Text("mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                if (type == TransactionType.RECEITA && students.isNotEmpty() && studentName.isBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        students.take(6).forEach { st ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    studentName = st.name
                                    if (title.isBlank()) title = "Mensalidade $competenceMonth - ${st.name}"
                                    if (amountText.isBlank() && st.monthlyFeeCents > 0L) {
                                        amountText = (st.monthlyFeeCents / 100.0).toString().replace(".", ",")
                                    }
                                },
                                label = { Text(st.name) }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = catMenu, onExpandedChange = { catMenu = it }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoria") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenu) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                        TransactionCategory.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.label) },
                                onClick = {
                                    category = c
                                    catMenu = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = methodMenu, onExpandedChange = { methodMenu = it }) {
                    OutlinedTextField(
                        value = paymentMethod.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Forma de pagamento") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodMenu) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                        PaymentMethod.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.label) },
                                onClick = {
                                    paymentMethod = m
                                    methodMenu = false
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
                    val cleanTitle = title.trim()
                    val cents = parseBrlInputToCents(amountText)
                    when {
                        cleanTitle.isEmpty() -> errorText = "Informe a descrição."
                        cents == null || cents <= 0L -> errorText = "Informe um valor maior que zero."
                        else -> onConfirm(
                            (initial ?: FinancialTransaction()).copy(
                                title = cleanTitle,
                                category = category.name,
                                type = type.name,
                                amountCents = cents,
                                status = status.name,
                                paymentMethod = paymentMethod.name,
                                studentName = studentName.trim(),
                                dueDate = dueDate.trim(),
                                competenceMonth = competenceMonth.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_tx_button")
            ) {
                Text(if (initial == null) "Registrar" else "Atualizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun SettleTransactionDialog(
    title: String,
    subtitle: String,
    initialMethod: PaymentMethod = PaymentMethod.PIX,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod) -> Unit
) {
    var method by remember { mutableStateOf(initialMethod) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Selecione a forma de pagamento:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(method) },
                modifier = Modifier.testTag("confirm_settle_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun CashFlowReportExportDialog(
    allTransactions: List<FinancialTransaction>,
    managerName: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var formatIndex by remember { mutableIntStateOf(0) } // 0 = PDF, 1 = CSV
    var scopeIndex by remember { mutableIntStateOf(0) } // 0 = Completo, 1 = Realizados, 2 = Em aberto, 3 = Mensalidades
    var isWorking by remember { mutableStateOf(false) }

    val selectedFormat = if (formatIndex == 0) ReportFormat.PDF else ReportFormat.CSV
    val (targetList, scopeLabel) = remember(allTransactions, scopeIndex) {
        when (scopeIndex) {
            1 -> allTransactions.filter { it.status == TransactionStatus.PAGO.name } to "Somente Realizados (Pagos)"
            2 -> allTransactions.filter { it.status == TransactionStatus.PENDENTE.name } to "Contas em Aberto (A Pagar/Receber)"
            3 -> allTransactions.filter { it.category == TransactionCategory.MENSALIDADE.name } to "Somente Mensalidades"
            else -> allTransactions to "Fluxo Completo"
        }
    }
    val summary = remember(targetList) { summarizeCashFlow(targetList) }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType)
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                when (selectedFormat) {
                    ReportFormat.CSV -> FinanceReportExporter.writeCsvToUri(
                        context, uri, targetList, scopeLabel, managerName
                    )
                    ReportFormat.PDF -> FinanceReportExporter.writePdfToUri(
                        context, uri, targetList, scopeLabel, managerName
                    )
                }
            }
            isWorking = false
            res.onSuccess {
                onNotify("Relatório de fluxo de caixa salvo com sucesso!")
                onDismiss()
            }.onFailure {
                onNotify(it.localizedMessage ?: "Falha ao salvar relatório.")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text("Exportar Fluxo de Caixa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Emita o relatório gerencial de entradas, saídas, contas em aberto e saldo projetado da Treinando Bem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Formato", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = formatIndex == 0,
                        onClick = { formatIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("cashflow_export_pdf")
                    ) { Text("PDF", maxLines = 1, softWrap = false, textAlign = TextAlign.Center) }
                    SegmentedButton(
                        selected = formatIndex == 1,
                        onClick = { formatIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("cashflow_export_csv")
                    ) { Text("CSV", maxLines = 1, softWrap = false, textAlign = TextAlign.Center) }
                }

                Text("Escopo dos lançamentos", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        0 to "Completo",
                        1 to "Pagos",
                        2 to "Em aberto",
                        3 to "Mensalidades"
                    ).forEach { (idx, label) ->
                        FilterChip(
                            selected = scopeIndex == idx,
                            onClick = { scopeIndex = idx },
                            label = { Text(label) }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${targetList.size} lançamento(s) • Saldo realizado: ${formatCentsBrl(summary.realizedNetCents)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "A receber: ${formatCentsBrl(summary.pendingReceivableCents)} • A pagar: ${formatCentsBrl(summary.pendingPayableCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            createDocLauncher.launch(FinanceReportExporter.defaultFileName(selectedFormat))
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("save_cashflow_device_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salvar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    Button(
                        enabled = !isWorking && targetList.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        onClick = {
                            isWorking = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    FinanceReportExporter.createShareableReportFile(
                                        context = context,
                                        transactions = targetList,
                                        format = selectedFormat,
                                        scopeLabel = scopeLabel,
                                        managerName = managerName
                                    )
                                }
                                isWorking = false
                                res.onSuccess { file ->
                                    FinanceReportExporter.launchShareIntent(context, file, selectedFormat)
                                    onDismiss()
                                }.onFailure {
                                    onNotify(it.localizedMessage ?: "Falha ao gerar relatório.")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("share_cashflow_button")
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@Composable
fun ComandaFormDialog(
    onDismiss: () -> Unit,
    onConfirm: (Comanda) -> Unit
) {
    var studentName by remember { mutableStateOf("") }
    var itemLabel by remember { mutableStateOf("Água Mineral 500ml") }
    var priceText by remember { mutableStateOf("6,00") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Abrir Comanda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Aluno / Cliente *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = itemLabel,
                    onValueChange = { itemLabel = it },
                    label = { Text("Primeiro item *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Valor (R$) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanStudent = studentName.trim()
                    val cleanItem = itemLabel.trim()
                    val cents = parseBrlInputToCents(priceText)
                    when {
                        cleanStudent.isEmpty() -> errorText = "Informe o aluno."
                        cleanItem.isEmpty() -> errorText = "Informe o item."
                        cents == null || cents < 0L -> errorText = "Valor inválido."
                        else -> onConfirm(
                            Comanda(
                                studentName = cleanStudent,
                                itemsSummary = cleanItem,
                                itemsCount = 1L,
                                totalCents = cents,
                                status = ComandaStatus.ABERTA.name
                            )
                        )
                    }
                }
            ) { Text("Abrir") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddComandaItemDialog(
    comanda: Comanda,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var itemLabel by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar item • ${comanda.studentName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = itemLabel,
                    onValueChange = { itemLabel = it },
                    label = { Text("Produto ou serviço *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Valor (R$) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanItem = itemLabel.trim()
                    val cents = parseBrlInputToCents(priceText)
                    when {
                        cleanItem.isEmpty() -> errorText = "Informe o produto."
                        cents == null || cents <= 0L -> errorText = "Informe um valor maior que zero."
                        else -> onConfirm(cleanItem, cents)
                    }
                }
            ) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun CloseComandaDialog(
    comanda: Comanda,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.PIX) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fechar Comanda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${comanda.studentName} • Total: ${formatCentsBrl(comanda.totalCents)}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Escolha a forma de pagamento para registrar automaticamente no caixa:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedMethod) }) {
                Text("Confirmar Recebimento")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
