package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Comanda
import com.example.data.ComandaStatus
import com.example.data.FinancialTransaction
import com.example.data.PartnerServiceAttendance
import com.example.data.PaymentMethod
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.TransactionCategory
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.formatCentsBrl
import com.example.data.summarizeCashFlow
import com.example.data.summarizePartnerAttendances
import com.example.ui.components.CashFlowBarChart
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

private enum class FinanceSection(val label: String, val tag: String) {
    FLUXO("Fluxo de Caixa", "tab_fluxo"),
    MENSALIDADES("Mensalidades", "tab_mensalidades"),
    A_RECEBER("A Receber", "tab_receber"),
    A_PAGAR("A Pagar", "tab_pagar"),
    COMANDAS("Comandas", "tab_comandas")
}

@Composable
fun FinanceScreen(
    transactionsState: UiState<List<FinancialTransaction>>,
    comandasState: UiState<List<Comanda>>,
    students: List<Student>,
    partnerAttendances: List<PartnerServiceAttendance> = emptyList(),
    managerName: String,
    showTransactionDialog: Boolean,
    onOpenTransactionDialog: () -> Unit,
    onDismissTransactionDialog: () -> Unit,
    onAddTransaction: (FinancialTransaction) -> Unit,
    onUpdateTransaction: (FinancialTransaction) -> Unit,
    onSettleTransaction: (FinancialTransaction, TransactionStatus, PaymentMethod) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onGenerateMonthlyTuitions: (String) -> Unit,
    onReceiveStudentTuition: (Student, FinancialTransaction?, String, PaymentMethod) -> Unit,
    onAddComanda: (Comanda) -> Unit,
    onAddItemToComanda: (Comanda, String, Long) -> Unit,
    onCloseComanda: (Comanda, PaymentMethod) -> Unit,
    onDeleteComanda: (String) -> Unit,
    onOpenPartners: () -> Unit = {},
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(FinanceSection.FLUXO) }
    var accountStatusFilter by remember { mutableStateOf<TransactionStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var competenceMonth by remember { mutableStateOf(currentCompetenceMonth()) }

    var editingTransaction by remember { mutableStateOf<FinancialTransaction?>(null) }
    var defaultTxType by remember { mutableStateOf(TransactionType.RECEITA) }
    var settleTarget by remember { mutableStateOf<FinancialTransaction?>(null) }
    var tuitionTarget by remember { mutableStateOf<Pair<Student, FinancialTransaction?>?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    var showComandaDialog by remember { mutableStateOf(false) }
    var addItemTarget by remember { mutableStateOf<Comanda?>(null) }
    var closeComandaTarget by remember { mutableStateOf<Comanda?>(null) }

    val allTxs = (transactionsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (activeSection == FinanceSection.COMANDAS) {
                        showComandaDialog = true
                    } else {
                        editingTransaction = null
                        defaultTxType = if (activeSection == FinanceSection.A_PAGAR) {
                            TransactionType.DESPESA
                        } else {
                            TransactionType.RECEITA
                        }
                        onOpenTransactionDialog()
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("finance_add_fab")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (activeSection == FinanceSection.COMANDAS) "Nova comanda" else "Novo lançamento"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                TreinandoBemScreenHeader(title = "Financeiro Integrado")
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val summary = remember(allTxs) { summarizeCashFlow(allTxs) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saldo: ${formatCentsBrl(summary.realizedNetCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Projetado: ${formatCentsBrl(summary.projectedNetCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { showExportDialog = true },
                        enabled = allTxs.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("export_cashflow_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fluxo PDF/CSV", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FinanceSection.entries.forEach { section ->
                        FilterChip(
                            selected = activeSection == section,
                            onClick = {
                                activeSection = section
                                accountStatusFilter = null
                            },
                            label = { Text(section.label) },
                            modifier = Modifier.testTag(section.tag)
                        )
                    }
                }
            }

            when (activeSection) {
                FinanceSection.FLUXO -> {
                    when (transactionsState) {
                        is UiState.Loading -> LoadingStateBox()
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(transactionsState.message) }
                        is UiState.Success -> {
                            CashFlowOverviewContent(
                                transactions = allTxs,
                                partnerAttendances = partnerAttendances,
                                onEditTransaction = { tx ->
                                    editingTransaction = tx
                                    onOpenTransactionDialog()
                                },
                                onSettleOrReopen = { tx ->
                                    if (tx.status == TransactionStatus.PENDENTE.name) {
                                        settleTarget = tx
                                    } else {
                                        onSettleTransaction(tx, TransactionStatus.PENDENTE, PaymentMethod.fromRaw(tx.paymentMethod))
                                    }
                                },
                                onDeleteTransaction = onDeleteTransaction,
                                onOpenAdd = {
                                    editingTransaction = null
                                    defaultTxType = TransactionType.RECEITA
                                    onOpenTransactionDialog()
                                },
                                onOpenPartners = onOpenPartners
                            )
                        }
                    }
                }

                FinanceSection.MENSALIDADES -> {
                    when (transactionsState) {
                        is UiState.Loading -> LoadingStateBox()
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(transactionsState.message) }
                        is UiState.Success -> {
                            TuitionsManagementContent(
                                students = students,
                                transactions = allTxs,
                                competenceMonth = competenceMonth,
                                onCompetenceMonthChange = { competenceMonth = it },
                                onGenerateMonthlyTuitions = { onGenerateMonthlyTuitions(competenceMonth) },
                                onReceiveTuition = { st, pendingTx -> tuitionTarget = st to pendingTx }
                            )
                        }
                    }
                }

                FinanceSection.A_RECEBER, FinanceSection.A_PAGAR -> {
                    val targetType = if (activeSection == FinanceSection.A_RECEBER) {
                        TransactionType.RECEITA
                    } else {
                        TransactionType.DESPESA
                    }
                    when (transactionsState) {
                        is UiState.Loading -> LoadingStateBox()
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(transactionsState.message) }
                        is UiState.Success -> {
                            AccountsLedgerContent(
                                type = targetType,
                                transactions = allTxs.filter { it.type == targetType.name },
                                statusFilter = accountStatusFilter,
                                searchQuery = searchQuery,
                                onStatusFilterChange = { accountStatusFilter = it },
                                onSearchChange = { searchQuery = it },
                                onEdit = { tx ->
                                    editingTransaction = tx
                                    onOpenTransactionDialog()
                                },
                                onSettleOrReopen = { tx ->
                                    if (tx.status == TransactionStatus.PENDENTE.name) {
                                        settleTarget = tx
                                    } else {
                                        onSettleTransaction(tx, TransactionStatus.PENDENTE, PaymentMethod.fromRaw(tx.paymentMethod))
                                    }
                                },
                                onDelete = onDeleteTransaction,
                                onOpenAdd = {
                                    editingTransaction = null
                                    defaultTxType = targetType
                                    onOpenTransactionDialog()
                                }
                            )
                        }
                    }
                }

                FinanceSection.COMANDAS -> {
                    when (comandasState) {
                        is UiState.Loading -> LoadingStateBox()
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(comandasState.message) }
                        is UiState.Success -> {
                            if (comandasState.data.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Filled.ReceiptLong,
                                        title = "Nenhuma comanda aberta",
                                        subtitle = "Controle o consumo de bebidas, suplementos e acessórios no balcão.",
                                        actionLabel = "Abrir Comanda",
                                        onActionClick = { showComandaDialog = true }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(comandasState.data, key = { it.id }) { comanda ->
                                        ComandaCard(
                                            comanda = comanda,
                                            onAddItem = { addItemTarget = comanda },
                                            onClose = { closeComandaTarget = comanda },
                                            onDelete = { onDeleteComanda(comanda.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTransactionDialog) {
        TransactionFormDialog(
            initial = editingTransaction,
            defaultType = defaultTxType,
            students = students,
            onDismiss = {
                editingTransaction = null
                onDismissTransactionDialog()
            },
            onConfirm = { tx ->
                if (editingTransaction == null) {
                    onAddTransaction(tx)
                } else {
                    onUpdateTransaction(tx)
                    onDismissTransactionDialog()
                }
                editingTransaction = null
            }
        )
    }

    settleTarget?.let { target ->
        val isIncome = target.type == TransactionType.RECEITA.name
        SettleTransactionDialog(
            title = if (isIncome) "Dar Baixa em Recebimento" else "Confirmar Pagamento de Conta",
            subtitle = "${target.title} • ${formatCentsBrl(target.amountCents)}",
            initialMethod = PaymentMethod.fromRaw(target.paymentMethod),
            confirmLabel = if (isIncome) "Confirmar Recebimento" else "Confirmar Pagamento",
            onDismiss = { settleTarget = null },
            onConfirm = { method ->
                onSettleTransaction(target, TransactionStatus.PAGO, method)
                settleTarget = null
            }
        )
    }

    tuitionTarget?.let { (student, pendingTx) ->
        val amount = pendingTx?.amountCents ?: student.monthlyFeeCents
        SettleTransactionDialog(
            title = "Receber Mensalidade ($competenceMonth)",
            subtitle = "${student.name} • ${student.planName} • ${formatCentsBrl(amount)}",
            initialMethod = PaymentMethod.fromRaw(pendingTx?.paymentMethod ?: PaymentMethod.PIX.name),
            confirmLabel = "Confirmar Recebimento",
            onDismiss = { tuitionTarget = null },
            onConfirm = { method ->
                onReceiveStudentTuition(student, pendingTx, competenceMonth, method)
                tuitionTarget = null
            }
        )
    }

    if (showExportDialog) {
        CashFlowReportExportDialog(
            allTransactions = allTxs,
            managerName = managerName,
            onDismiss = { showExportDialog = false },
            onNotify = onNotify
        )
    }

    if (showComandaDialog) {
        ComandaFormDialog(
            onDismiss = { showComandaDialog = false },
            onConfirm = {
                onAddComanda(it)
                showComandaDialog = false
            }
        )
    }

    addItemTarget?.let { target ->
        AddComandaItemDialog(
            comanda = target,
            onDismiss = { addItemTarget = null },
            onConfirm = { label, cents ->
                onAddItemToComanda(target, label, cents)
                addItemTarget = null
            }
        )
    }

    closeComandaTarget?.let { target ->
        CloseComandaDialog(
            comanda = target,
            onDismiss = { closeComandaTarget = null },
            onConfirm = { method ->
                onCloseComanda(target, method)
                closeComandaTarget = null
            }
        )
    }
}

@Composable
private fun CashFlowOverviewContent(
    transactions: List<FinancialTransaction>,
    partnerAttendances: List<PartnerServiceAttendance>,
    onEditTransaction: (FinancialTransaction) -> Unit,
    onSettleOrReopen: (FinancialTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenPartners: () -> Unit
) {
    val summary = remember(transactions) { summarizeCashFlow(transactions) }
    val paidTxs = remember(transactions) { transactions.filter { it.status == TransactionStatus.PAGO.name } }
    val currentMonth = remember { currentCompetenceMonth() }
    val monthPartnerSummary = remember(partnerAttendances, currentMonth) {
        summarizePartnerAttendances(
            partnerAttendances.filter { it.competenceMonth.equals(currentMonth, ignoreCase = true) }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Entradas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCentsBrl(summary.realizedIncomeCents),
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saídas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCentsBrl(summary.realizedExpenseCents),
                                style = MaterialTheme.typography.titleSmall,
                                color = CoralAlert,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saldo Atual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCentsBrl(summary.realizedNetCents),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (summary.realizedNetCents >= 0) CobaltAccent else CoralAlert,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "A Receber",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatCentsBrl(summary.pendingReceivableCents),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberKinetic,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "A Pagar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatCentsBrl(summary.pendingPayableCents),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CoralAlert,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Projetado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatCentsBrl(summary.projectedNetCents),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            CashFlowBarChart(
                revenueCents = summary.realizedIncomeCents,
                expensesCents = summary.realizedExpenseCents,
                pendingCents = summary.pendingReceivableCents
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Handshake,
                                contentDescription = null,
                                tint = CobaltAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Repasses de Terceiros ($currentMonth)",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Massoterapia • Funcional • Musculação",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenPartners,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("finance_open_partners_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Abrir", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Atendimentos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text("${monthPartnerSummary.totalAttendances}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Repasse Estúdio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(
                                text = formatCentsBrl(monthPartnerSummary.totalStudioFeeCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text("Pendente", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(
                                text = formatCentsBrl(monthPartnerSummary.pendingStudioFeeCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (monthPartnerSummary.pendingStudioFeeCents > 0L) AmberKinetic else EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (paidTxs.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Fluxo Realizado por Forma de Pagamento", style = MaterialTheme.typography.titleMedium)
                        PaymentMethod.entries.forEach { method ->
                            val methodIn = paidTxs.filter { it.paymentMethod == method.name && it.type == TransactionType.RECEITA.name }.sumOf { it.amountCents }
                            val methodOut = paidTxs.filter { it.paymentMethod == method.name && it.type == TransactionType.DESPESA.name }.sumOf { it.amountCents }
                            if (methodIn > 0L || methodOut > 0L) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = method.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "+${formatCentsBrl(methodIn)} / -${formatCentsBrl(methodOut)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Movimentações Recentes (${transactions.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Payments,
                    title = "Nenhum lançamento registrado",
                    subtitle = "Registre mensalidades, receitas de planos ou contas a pagar da unidade.",
                    actionLabel = "Novo Lançamento",
                    onActionClick = onOpenAdd
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                TransactionCard(
                    tx = tx,
                    onEdit = { onEditTransaction(tx) },
                    onSettleOrReopen = { onSettleOrReopen(tx) },
                    onDelete = { onDeleteTransaction(tx.id) }
                )
            }
        }
    }
}

@Composable
private fun TuitionsManagementContent(
    students: List<Student>,
    transactions: List<FinancialTransaction>,
    competenceMonth: String,
    onCompetenceMonthChange: (String) -> Unit,
    onGenerateMonthlyTuitions: () -> Unit,
    onReceiveTuition: (Student, FinancialTransaction?) -> Unit
) {
    val billableStudents = remember(students) {
        students.filter { it.status == StudentStatus.ATIVO.name || it.status == StudentStatus.PENDENTE.name }
    }
    val monthTuitions = remember(transactions, competenceMonth) {
        transactions.filter {
            it.category == TransactionCategory.MENSALIDADE.name &&
                it.type == TransactionType.RECEITA.name &&
                (it.competenceMonth.equals(competenceMonth, ignoreCase = true) ||
                    it.title.contains(competenceMonth, ignoreCase = true))
        }
    }

    val expectedCents = billableStudents.sumOf { it.monthlyFeeCents }
    val receivedCents = monthTuitions.filter { it.status == TransactionStatus.PAGO.name }.sumOf { it.amountCents }
    val openCents = monthTuitions.filter { it.status == TransactionStatus.PENDENTE.name }.sumOf { it.amountCents }
    val compliancePercent = if (expectedCents > 0L) ((receivedCents * 100L) / expectedCents).toInt().coerceIn(0, 100) else 0

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = CobaltAccent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Controle de Mensalidades",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        OutlinedTextField(
                            value = competenceMonth,
                            onValueChange = { onCompetenceMonthChange(it.take(10)) },
                            label = { Text("Mês") },
                            singleLine = true,
                            modifier = Modifier.width(112.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Previsto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(formatCentsBrl(expectedCents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recebido", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(formatCentsBrl(receivedCents), style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text("Em Aberto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(formatCentsBrl(openCents), style = MaterialTheme.typography.titleSmall, color = AmberKinetic, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { compliancePercent / 100f },
                        color = EmeraldPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "Adimplência em $competenceMonth: $compliancePercent% (${billableStudents.size} alunos elegíveis)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onGenerateMonthlyTuitions,
                        enabled = billableStudents.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_monthly_tuitions_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gerar Cobranças de $competenceMonth")
                    }
                }
            }
        }

        if (billableStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Groups,
                    title = "Nenhum aluno ativo ou pendente",
                    subtitle = "Cadastre alunos com mensalidade na aba Alunos para controlar cobranças e baixas mensais."
                )
            }
        } else {
            items(billableStudents, key = { it.id }) { student ->
                val matchingTxs = monthTuitions.filter { it.studentName.equals(student.name, ignoreCase = true) }
                val paidTx = matchingTxs.firstOrNull { it.status == TransactionStatus.PAGO.name }
                val pendingTx = matchingTxs.firstOrNull { it.status == TransactionStatus.PENDENTE.name }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${student.planName} • ${formatCentsBrl(student.monthlyFeeCents)} (Venc. dia ${student.dueDay})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            when {
                                paidTx != null -> StatusPill(
                                    label = "Paga (${PaymentMethod.fromRaw(paidTx.paymentMethod).label})",
                                    containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                                    contentColor = EmeraldPrimary
                                )
                                pendingTx != null -> StatusPill(
                                    label = "Em aberto • Venc. ${pendingTx.dueDate.ifBlank { "dia ${student.dueDay}" }}",
                                    containerColor = AmberKinetic.copy(alpha = 0.16f),
                                    contentColor = AmberKinetic
                                )
                                else -> StatusPill(
                                    label = "Sem cobrança em $competenceMonth",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (paidTx == null) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onReceiveTuition(student, pendingTx) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("receive_tuition_${student.id}")
                            ) {
                                Text("Receber", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        } else {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Mensalidade paga",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountsLedgerContent(
    type: TransactionType,
    transactions: List<FinancialTransaction>,
    statusFilter: TransactionStatus?,
    searchQuery: String,
    onStatusFilterChange: (TransactionStatus?) -> Unit,
    onSearchChange: (String) -> Unit,
    onEdit: (FinancialTransaction) -> Unit,
    onSettleOrReopen: (FinancialTransaction) -> Unit,
    onDelete: (String) -> Unit,
    onOpenAdd: () -> Unit
) {
    val isReceivable = type == TransactionType.RECEITA
    val totalPaid = transactions.filter { it.status == TransactionStatus.PAGO.name }.sumOf { it.amountCents }
    val totalOpen = transactions.filter { it.status == TransactionStatus.PENDENTE.name }.sumOf { it.amountCents }

    val filtered = remember(transactions, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        transactions.filter { tx ->
            val matchesStatus = statusFilter == null || tx.status == statusFilter.name
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.studentName.lowercase().contains(q) ||
                TransactionCategory.fromRaw(tx.category).label.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isReceivable) "Em Aberto (A Receber)" else "Em Aberto (A Pagar)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatCentsBrl(totalOpen),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isReceivable) AmberKinetic else CoralAlert,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isReceivable) "Recebidos" else "Pagos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = formatCentsBrl(totalPaid),
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(if (isReceivable) "Buscar conta, aluno ou categoria..." else "Buscar conta, fornecedor ou categoria...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    label = { Text("Todas (${transactions.size})") }
                )
                FilterChip(
                    selected = statusFilter == TransactionStatus.PENDENTE,
                    onClick = {
                        onStatusFilterChange(if (statusFilter == TransactionStatus.PENDENTE) null else TransactionStatus.PENDENTE)
                    },
                    label = { Text("Em aberto (${transactions.count { it.status == TransactionStatus.PENDENTE.name }})") }
                )
                FilterChip(
                    selected = statusFilter == TransactionStatus.PAGO,
                    onClick = {
                        onStatusFilterChange(if (statusFilter == TransactionStatus.PAGO) null else TransactionStatus.PAGO)
                    },
                    label = { Text(if (isReceivable) "Recebidas" else "Pagas") }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Payments,
                    title = if (isReceivable) "Nenhuma conta a receber" else "Nenhuma conta a pagar",
                    subtitle = if (isReceivable) {
                        "Cadastre mensalidades, pacotes de planos ou recebimentos pendentes."
                    } else {
                        "Registre despesas fixas, folha de professores, manutenção e equipamentos."
                    },
                    actionLabel = if (isReceivable) "Nova Conta a Receber" else "Nova Conta a Pagar",
                    onActionClick = onOpenAdd
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                TransactionCard(
                    tx = tx,
                    onEdit = { onEdit(tx) },
                    onSettleOrReopen = { onSettleOrReopen(tx) },
                    onDelete = { onDelete(tx.id) }
                )
            }
        }
    }
}

@Composable
private fun TransactionCard(
    tx: FinancialTransaction,
    onEdit: () -> Unit,
    onSettleOrReopen: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = tx.type == TransactionType.RECEITA.name
    val isPaid = tx.status == TransactionStatus.PAGO.name
    val accent = if (isIncome) EmeraldPrimary else CoralAlert

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_card_${tx.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                        contentDescription = null,
                        tint = accent
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildList {
                            add(TransactionCategory.fromRaw(tx.category).label)
                            add(PaymentMethod.fromRaw(tx.paymentMethod).label)
                            if (tx.studentName.isNotBlank()) add(tx.studentName)
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.dueDate.isNotBlank() || tx.competenceMonth.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = buildList {
                                    if (tx.dueDate.isNotBlank()) add("Venc.: ${tx.dueDate}")
                                    if (tx.competenceMonth.isNotBlank()) add("Comp.: ${tx.competenceMonth}")
                                }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (if (isIncome) "+ " else "- ") + formatCentsBrl(tx.amountCents),
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StatusPill(
                        label = if (isPaid) (if (isIncome) "Recebido" else "Pago") else "Em aberto",
                        containerColor = if (isPaid) EmeraldPrimary.copy(alpha = 0.14f) else AmberKinetic.copy(alpha = 0.16f),
                        contentColor = if (isPaid) EmeraldPrimary else AmberKinetic
                    )
                }

                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isPaid) {
                        Button(
                            onClick = onSettleOrReopen,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isIncome) EmeraldPrimary else CobaltAccent)
                        ) {
                            Text(if (isIncome) "Dar Baixa" else "Pagar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    } else {
                        IconButton(onClick = onSettleOrReopen, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Reabrir como pendente",
                                tint = EmeraldPrimary
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar lançamento")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir lançamento",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComandaCard(
    comanda: Comanda,
    onAddItem: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit
) {
    val isOpen = comanda.status == ComandaStatus.ABERTA.name

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("comanda_card_${comanda.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comanda.studentName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${comanda.itemsCount} item(ns)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        label = if (isOpen) "Aberta" else "Fechada",
                        containerColor = if (isOpen) AmberKinetic.copy(alpha = 0.16f) else EmeraldPrimary.copy(alpha = 0.14f),
                        contentColor = if (isOpen) AmberKinetic else EmeraldPrimary
                    )
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir comanda",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = comanda.itemsSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Total: ${formatCentsBrl(comanda.totalCents)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (isOpen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAddItem,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Item", maxLines = 1)
                        }
                        Button(
                            onClick = onClose,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Fechar", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
