package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Comanda
import com.example.data.ComandaStatus
import com.example.data.FinancialTransaction
import com.example.data.PaymentMethod
import com.example.data.TransactionCategory
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.formatCentsBrl
import com.example.data.parseBrlInputToCents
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
fun FinanceScreen(
    transactionsState: UiState<List<FinancialTransaction>>,
    comandasState: UiState<List<Comanda>>,
    showTransactionDialog: Boolean,
    onOpenTransactionDialog: () -> Unit,
    onDismissTransactionDialog: () -> Unit,
    onAddTransaction: (FinancialTransaction) -> Unit,
    onToggleTransactionPaid: (FinancialTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddComanda: (Comanda) -> Unit,
    onAddItemToComanda: (Comanda, String, Long) -> Unit,
    onCloseComanda: (Comanda, PaymentMethod) -> Unit,
    onDeleteComanda: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var txFilter by remember { mutableStateOf<TransactionType?>(null) }
    var showComandaDialog by remember { mutableStateOf(false) }
    var addItemTarget by remember { mutableStateOf<Comanda?>(null) }
    var closeComandaTarget by remember { mutableStateOf<Comanda?>(null) }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedSegment == 0) onOpenTransactionDialog() else showComandaDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("finance_add_fab")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (selectedSegment == 0) "Novo lançamento" else "Nova comanda"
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
                TreinandoBemScreenHeader(title = "Financeiro & Comandas")
                Spacer(modifier = Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedSegment == 0,
                        onClick = { selectedSegment = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_caixa")
                    ) {
                        Text("Caixa")
                    }
                    SegmentedButton(
                        selected = selectedSegment == 1,
                        onClick = { selectedSegment = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_comandas")
                    ) {
                        Text("Comandas")
                    }
                }
            }

            if (selectedSegment == 0) {
                when (transactionsState) {
                    is UiState.Loading -> LoadingStateBox()
                    is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(transactionsState.message) }
                    is UiState.Success -> {
                        val allTxs = transactionsState.data
                        val paidIncome = allTxs.filter {
                            it.type == TransactionType.RECEITA.name && it.status == TransactionStatus.PAGO.name
                        }.sumOf { it.amountCents }
                        val paidExpense = allTxs.filter {
                            it.type == TransactionType.DESPESA.name && it.status == TransactionStatus.PAGO.name
                        }.sumOf { it.amountCents }

                        val filtered = remember(allTxs, txFilter) {
                            if (txFilter == null) allTxs else allTxs.filter { it.type == txFilter?.name }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                FinanceSummaryBanner(
                                    incomeCents = paidIncome,
                                    expenseCents = paidExpense
                                )
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = txFilter == null,
                                        onClick = { txFilter = null },
                                        label = { Text("Todas") }
                                    )
                                    FilterChip(
                                        selected = txFilter == TransactionType.RECEITA,
                                        onClick = {
                                            txFilter = if (txFilter == TransactionType.RECEITA) null else TransactionType.RECEITA
                                        },
                                        label = { Text("Receitas") }
                                    )
                                    FilterChip(
                                        selected = txFilter == TransactionType.DESPESA,
                                        onClick = {
                                            txFilter = if (txFilter == TransactionType.DESPESA) null else TransactionType.DESPESA
                                        },
                                        label = { Text("Despesas") }
                                    )
                                }
                            }

                            if (filtered.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Filled.Payments,
                                        title = "Nenhum lançamento no caixa",
                                        subtitle = "Registre mensalidades, vendas de planos, avaliações ou despesas da unidade.",
                                        actionLabel = "Novo Lançamento",
                                        onActionClick = onOpenTransactionDialog
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { tx ->
                                    TransactionCard(
                                        tx = tx,
                                        onTogglePaid = { onToggleTransactionPaid(tx) },
                                        onDelete = { onDeleteTransaction(tx.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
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

    if (showTransactionDialog) {
        TransactionFormDialog(
            onDismiss = onDismissTransactionDialog,
            onConfirm = onAddTransaction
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
private fun FinanceSummaryBanner(
    incomeCents: Long,
    expenseCents: Long
) {
    val net = incomeCents - expenseCents
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column {
                Text("Entradas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCentsBrl(incomeCents), style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Saídas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCentsBrl(expenseCents), style = MaterialTheme.typography.titleMedium, color = CoralAlert, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Saldo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatCentsBrl(net),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (net >= 0) CobaltAccent else CoralAlert,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TransactionCard(
    tx: FinancialTransaction,
    onTogglePaid: () -> Unit,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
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
                    text = "${TransactionCategory.fromRaw(tx.category).label} • ${PaymentMethod.fromRaw(tx.paymentMethod).label}" +
                        if (tx.studentName.isNotBlank()) " • ${tx.studentName}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        label = if (isPaid) "Pago" else "Pendente",
                        containerColor = if (isPaid) EmeraldPrimary.copy(alpha = 0.14f) else AmberKinetic.copy(alpha = 0.16f),
                        contentColor = if (isPaid) EmeraldPrimary else AmberKinetic
                    )
                    Text(
                        text = (if (isIncome) "+ " else "- ") + formatCentsBrl(tx.amountCents),
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onTogglePaid, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = if (isPaid) "Marcar como pendente" else "Marcar como pago",
                        tint = if (isPaid) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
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
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${comanda.itemsCount} item(ns)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Total: ${formatCentsBrl(comanda.totalCents)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (isOpen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onAddItem) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Item")
                        }
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Fechar")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    onDismiss: () -> Unit,
    onConfirm: (FinancialTransaction) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var studentName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.RECEITA) }
    var category by remember { mutableStateOf(TransactionCategory.MENSALIDADE) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.PIX) }
    var status by remember { mutableStateOf(TransactionStatus.PAGO) }
    var catMenu by remember { mutableStateOf(false) }
    var methodMenu by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Lançamento") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                    FilterChip(
                        selected = status == TransactionStatus.PAGO,
                        onClick = {
                            status = if (status == TransactionStatus.PAGO) TransactionStatus.PENDENTE else TransactionStatus.PAGO
                        },
                        label = { Text(status.label) }
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Descrição *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor (R$) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_amount_input")
                )
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Aluno / Pagador (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                            FinancialTransaction(
                                title = cleanTitle,
                                category = category.name,
                                type = type.name,
                                amountCents = cents,
                                status = status.name,
                                paymentMethod = paymentMethod.name,
                                studentName = studentName.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_tx_button")
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ComandaFormDialog(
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
private fun AddComandaItemDialog(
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
private fun CloseComandaDialog(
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
