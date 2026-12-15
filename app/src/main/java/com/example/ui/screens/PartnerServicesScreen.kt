package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PartnerMonthlyDashboardSummary
import com.example.data.PartnerProviderBreakdown
import com.example.data.PartnerServiceAttendance
import com.example.data.PartnerServiceType
import com.example.data.PartnerSettlementStatus
import com.example.data.PaymentMethod
import com.example.data.Student
import com.example.data.formatCentsBrl
import com.example.data.summarizePartnerAttendances
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusPill
import com.example.ui.components.TreinandoBemScreenHeader
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartnerServicesScreen(
    attendancesState: UiState<List<PartnerServiceAttendance>>,
    students: List<Student>,
    managerName: String,
    canAccessFinance: Boolean,
    canDelete: Boolean,
    showFormDialog: Boolean,
    editingAttendance: PartnerServiceAttendance?,
    onOpenAddDialog: () -> Unit,
    onOpenEditDialog: (PartnerServiceAttendance) -> Unit,
    onDismissFormDialog: () -> Unit,
    onSaveAttendance: (PartnerServiceAttendance) -> Unit,
    onToggleSettlement: (PartnerServiceAttendance) -> Unit,
    onSettleMonthBatch: (competenceMonth: String, providerFilter: String?, recordInCashFlow: Boolean, paymentMethod: PaymentMethod) -> Unit,
    onDeleteAttendance: (String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allAttendances = (attendancesState as? UiState.Success)?.data.orEmpty()
    val defaultMonth = remember { currentCompetenceMonth() }

    var selectedMonth by remember { mutableStateOf<String?>(defaultMonth) }
    var selectedService by remember { mutableStateOf<PartnerServiceType?>(null) }
    var selectedProvider by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showReportDialog by remember { mutableStateOf(false) }
    var reportProviderTarget by remember { mutableStateOf<String?>(null) }
    var batchSettleTarget by remember { mutableStateOf<PartnerProviderBreakdown?>(null) }
    var showGlobalBatchSettle by remember { mutableStateOf(false) }

    val availableMonths = remember(allAttendances, defaultMonth) {
        (listOf(defaultMonth) + allAttendances.map { it.competenceMonth.trim() }.filter { it.isNotEmpty() })
            .distinct()
    }

    val knownProviders = remember(allAttendances) {
        allAttendances.map { it.providerName.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    val scopedAttendances = remember(allAttendances, selectedMonth, selectedService, selectedProvider, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allAttendances.filter { item ->
            val matchMonth = selectedMonth == null || item.competenceMonth.equals(selectedMonth, ignoreCase = true)
            val matchService = selectedService == null || item.serviceType == selectedService?.name
            val matchProvider = selectedProvider == null || item.providerName.equals(selectedProvider, ignoreCase = true)
            val matchQuery = q.isEmpty() ||
                item.providerName.lowercase().contains(q) ||
                item.clientName.lowercase().contains(q) ||
                item.roomOrSpace.lowercase().contains(q) ||
                PartnerServiceType.fromRaw(item.serviceType).label.lowercase().contains(q)
            matchMonth && matchService && matchProvider && matchQuery
        }
    }

    val summary = remember(scopedAttendances) { summarizePartnerAttendances(scopedAttendances) }

    val scopeLabel = remember(selectedMonth, selectedService, selectedProvider) {
        buildList {
            add(selectedMonth ?: "Todos os meses")
            selectedService?.let { add(it.label) }
            selectedProvider?.let { add("Prof.: $it") }
        }.joinToString(" • ")
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAddDialog,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_partner_attendance_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Registrar atendimento de terceiro")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("partners_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    TreinandoBemScreenHeader(
                        title = "Serviços Terceiros",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Massoterapia • Funcional • Musculação",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Competência: ${selectedMonth ?: "Todos os meses"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            reportProviderTarget = selectedProvider
                            showReportDialog = true
                        },
                        enabled = scopedAttendances.isNotEmpty() || allAttendances.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("open_partner_report_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Enviar Mensal", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            // Month competence chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    availableMonths.forEach { month ->
                        FilterChip(
                            selected = selectedMonth.equals(month, ignoreCase = true),
                            onClick = { selectedMonth = month },
                            label = { Text(month) }
                        )
                    }
                    FilterChip(
                        selected = selectedMonth == null,
                        onClick = { selectedMonth = null },
                        label = { Text("Todos os meses") }
                    )
                }
            }

            // Service filter chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedService == null,
                        onClick = { selectedService = null },
                        label = { Text("Todos Serviços") }
                    )
                    PartnerServiceType.entries.forEach { svc ->
                        FilterChip(
                            selected = selectedService == svc,
                            onClick = { selectedService = if (selectedService == svc) null else svc },
                            label = { Text(svc.shortLabel) },
                            modifier = Modifier.testTag("filter_partner_${svc.name}")
                        )
                    }
                }
            }

            when (attendancesState) {
                is UiState.Loading -> item { LoadingStateBox() }
                is UiState.Error -> item { ErrorStateCard(attendancesState.message) }
                is UiState.Success -> {
                    item {
                        PartnerMonthlyDashboardCard(
                            summary = summary,
                            competenceLabel = selectedMonth ?: "Geral",
                            canAccessFinance = canAccessFinance,
                            hasPendingToSettle = canAccessFinance && selectedMonth != null && summary.pendingAttendancesCount > 0,
                            onOpenExport = {
                                reportProviderTarget = selectedProvider
                                showReportDialog = true
                            },
                            onSettleMonth = { showGlobalBatchSettle = true }
                        )
                    }

                    if (summary.byProvider.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Fechamento por Parceiro (${summary.byProvider.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selectedProvider != null) {
                                    TextButton(onClick = { selectedProvider = null }) {
                                        Text("Ver todos", maxLines = 1)
                                    }
                                }
                            }
                        }

                        items(summary.byProvider, key = { "prov_${it.providerName.lowercase()}" }) { prov ->
                            PartnerProviderSummaryCard(
                                provider = prov,
                                isSelected = selectedProvider.equals(prov.providerName, ignoreCase = true),
                                canAccessFinance = canAccessFinance,
                                onFilterProvider = {
                                    selectedProvider = if (selectedProvider.equals(prov.providerName, ignoreCase = true)) {
                                        null
                                    } else {
                                        prov.providerName
                                    }
                                },
                                onSendProviderReport = {
                                    reportProviderTarget = prov.providerName
                                    showReportDialog = true
                                },
                                onSettleProvider = {
                                    batchSettleTarget = prov
                                }
                            )
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar profissional, cliente ou sala...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Limpar busca")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("partner_search_input")
                        )
                    }

                    item {
                        Text(
                            text = "Atendimentos Registrados (${scopedAttendances.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (scopedAttendances.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Handshake,
                                title = "Nenhum atendimento neste filtro",
                                subtitle = "Registre atendimentos de Massoterapia, Treino Funcional ou Musculação realizados por terceiros para gerar o fechamento e enviar o Dashboard mensal.",
                                actionLabel = "Registrar Atendimento",
                                onActionClick = onOpenAddDialog
                            )
                        }
                    } else {
                        items(scopedAttendances, key = { it.id }) { item ->
                            PartnerAttendanceCard(
                                item = item,
                                canAccessFinance = canAccessFinance,
                                canDelete = canDelete,
                                onEdit = { onOpenEditDialog(item) },
                                onToggleSettlement = { onToggleSettlement(item) },
                                onDelete = { onDeleteAttendance(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        PartnerAttendanceFormDialog(
            initial = editingAttendance,
            knownProviders = knownProviders,
            students = students,
            canAccessFinance = canAccessFinance,
            defaultCompetenceMonth = selectedMonth ?: defaultMonth,
            onDismiss = onDismissFormDialog,
            onConfirm = { attendance ->
                onSaveAttendance(attendance)
                onDismissFormDialog()
            }
        )
    }

    if (showReportDialog) {
        val targetAttendances = remember(allAttendances, scopedAttendances, selectedMonth, reportProviderTarget) {
            when {
                reportProviderTarget != null -> allAttendances.filter {
                    (selectedMonth == null || it.competenceMonth.equals(selectedMonth, ignoreCase = true)) &&
                        it.providerName.equals(reportProviderTarget, ignoreCase = true)
                }
                else -> scopedAttendances
            }
        }
        val effectiveScope = if (reportProviderTarget != null) {
            "${selectedMonth ?: "Todos os meses"} • Prof. $reportProviderTarget"
        } else {
            scopeLabel
        }
        PartnerMonthlyReportDialog(
            scopedAttendances = targetAttendances,
            allAttendances = allAttendances,
            competenceMonth = selectedMonth ?: defaultMonth,
            scopeLabel = effectiveScope,
            managerName = managerName,
            includeFinance = canAccessFinance,
            onDismiss = {
                showReportDialog = false
                reportProviderTarget = null
            },
            onNotify = onNotify
        )
    }

    if (showGlobalBatchSettle && selectedMonth != null) {
        PartnerBatchSettleDialog(
            title = "Fechar Repasses ($selectedMonth)",
            subtitle = "${summary.pendingAttendancesCount} atendimento(s) pendente(s) • Repasse total de ${formatCentsBrl(summary.pendingStudioFeeCents)}",
            onDismiss = { showGlobalBatchSettle = false },
            onConfirm = { recordInCashFlow, method ->
                onSettleMonthBatch(selectedMonth!!, selectedProvider, recordInCashFlow, method)
                showGlobalBatchSettle = false
            }
        )
    }

    batchSettleTarget?.let { prov ->
        val monthToSettle = selectedMonth ?: defaultMonth
        PartnerBatchSettleDialog(
            title = "Acertar ${prov.providerName}",
            subtitle = "${prov.pendingCount} atendimento(s) pendente(s) em $monthToSettle • Repasse de ${formatCentsBrl(prov.pendingFeeCents)}",
            onDismiss = { batchSettleTarget = null },
            onConfirm = { recordInCashFlow, method ->
                onSettleMonthBatch(monthToSettle, prov.providerName, recordInCashFlow, method)
                batchSettleTarget = null
            }
        )
    }
}

@Composable
private fun PartnerMonthlyDashboardCard(
    summary: PartnerMonthlyDashboardSummary,
    competenceLabel: String,
    canAccessFinance: Boolean,
    hasPendingToSettle: Boolean,
    onOpenExport: () -> Unit,
    onSettleMonth: () -> Unit
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_monthly_dashboard_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        imageVector = Icons.Filled.Spa,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Dashboard Mensal ($competenceLabel)",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = "${summary.totalAttendances} atend.",
                    containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                    contentColor = EmeraldPrimary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Atendimentos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "${summary.totalAttendances}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${summary.uniqueClients} clientes",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Parceiros Ativos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "${summary.uniqueProviders}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CobaltAccent
                        )
                        Text(
                            text = "${summary.byService.size} serviços usados",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (canAccessFinance) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = CobaltAccent.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Bruto Parceiros",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCentsBrl(summary.totalGrossCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = CobaltAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Líq. parceiro: ${formatCentsBrl(summary.totalProviderNetCents)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Repasse Espaço",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCentsBrl(summary.totalStudioFeeCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (summary.pendingStudioFeeCents > 0L) {
                                    "Pendente: ${formatCentsBrl(summary.pendingStudioFeeCents)}"
                                } else {
                                    "Tudo acertado"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.pendingStudioFeeCents > 0L) AmberKinetic else EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (summary.byService.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Uso do Espaço por Serviço",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val maxCount = summary.byService.maxOf { it.count }.coerceAtLeast(1).toFloat()
                summary.byService.forEach { svc ->
                    val svcColor = serviceColor(svc.serviceType)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${svc.serviceType.label} (${svc.count})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (canAccessFinance) {
                                    "${svc.sharePercentOfAttendances}% • ${formatCentsBrl(svc.studioFeeCents)}"
                                } else {
                                    "${svc.sharePercentOfAttendances}%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = svcColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        val fraction = (svc.count / maxCount).coerceIn(0f, 1f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                        ) {
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset.Zero,
                                size = Size(size.width, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                            if (fraction > 0f) {
                                drawRoundRect(
                                    color = svcColor,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width * fraction, size.height),
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenExport,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Planilha / PDF / Enviar", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (hasPendingToSettle) {
                    Button(
                        onClick = onSettleMonth,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("settle_partner_month_button")
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Acertar Mês", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerProviderSummaryCard(
    provider: PartnerProviderBreakdown,
    isSelected: Boolean,
    canAccessFinance: Boolean,
    onFilterProvider: () -> Unit,
    onSendProviderReport: () -> Unit,
    onSettleProvider: () -> Unit
) {
    val svcColor = serviceColor(provider.primaryService)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onFilterProvider)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = provider.providerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${provider.primaryService.label} • ${provider.count} atendimento(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = "${provider.count}x",
                    containerColor = svcColor.copy(alpha = 0.14f),
                    contentColor = svcColor
                )
            }

            if (canAccessFinance) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(
                        label = "Bruto: ${formatCentsBrl(provider.grossCents)}",
                        containerColor = CobaltAccent.copy(alpha = 0.12f),
                        contentColor = CobaltAccent
                    )
                    StatusPill(
                        label = "Espaço: ${formatCentsBrl(provider.studioFeeCents)}",
                        containerColor = EmeraldPrimary.copy(alpha = 0.12f),
                        contentColor = EmeraldPrimary
                    )
                    StatusPill(
                        label = "Parceiro: ${formatCentsBrl(provider.providerNetCents)}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (provider.pendingCount > 0) {
                        StatusPill(
                            label = "${provider.pendingCount} pendente(s)",
                            containerColor = AmberKinetic.copy(alpha = 0.16f),
                            contentColor = AmberKinetic
                        )
                    } else {
                        StatusPill(
                            label = "Acertado",
                            containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                            contentColor = EmeraldPrimary
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onSendProviderReport,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enviar p/ Parceiro", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (canAccessFinance && provider.pendingCount > 0) {
                    FilledTonalButton(
                        onClick = onSettleProvider,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Acertar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerAttendanceCard(
    item: PartnerServiceAttendance,
    canAccessFinance: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onToggleSettlement: () -> Unit,
    onDelete: () -> Unit
) {
    val service = PartnerServiceType.fromRaw(item.serviceType)
    val svcColor = serviceColor(service)
    val isSettled = item.settlementStatus == PartnerSettlementStatus.ACERTADO.name

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_attendance_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.providerName} → ${item.clientName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(item.serviceDate)
                            if (item.timeSlot.isNotBlank()) append(" • ${item.timeSlot}")
                            if (item.roomOrSpace.isNotBlank()) append(" • ${item.roomOrSpace}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar atendimento")
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Excluir atendimento",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusPill(
                    label = service.label,
                    containerColor = svcColor.copy(alpha = 0.14f),
                    contentColor = svcColor
                )
                StatusPill(
                    label = "Comp. ${item.competenceMonth}",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canAccessFinance) {
                    StatusPill(
                        label = "Bruto ${formatCentsBrl(item.grossAmountCents)}",
                        containerColor = CobaltAccent.copy(alpha = 0.12f),
                        contentColor = CobaltAccent
                    )
                    StatusPill(
                        label = "Espaço ${formatCentsBrl(item.studioFeeCents)} (${item.studioSharePercent}%)",
                        containerColor = EmeraldPrimary.copy(alpha = 0.12f),
                        contentColor = EmeraldPrimary
                    )
                }
            }

            if (canAccessFinance) {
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
                            imageVector = if (isSettled) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (isSettled) EmeraldPrimary else AmberKinetic,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isSettled) {
                                "Repasse acertado • Líq. parceiro ${formatCentsBrl(item.providerNetCents)}"
                            } else {
                                "Repasse pendente • Líq. parceiro ${formatCentsBrl(item.providerNetCents)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.clickable(onClick = onToggleSettlement)) {
                        StatusPill(
                            label = if (isSettled) "Acertado" else "Pendente",
                            containerColor = if (isSettled) EmeraldPrimary.copy(alpha = 0.14f) else AmberKinetic.copy(alpha = 0.16f),
                            contentColor = if (isSettled) EmeraldPrimary else AmberKinetic
                        )
                    }
                }
            }

            if (item.notes.isNotBlank()) {
                Text(
                    text = "Obs.: ${item.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun serviceColor(service: PartnerServiceType): Color = when (service) {
    PartnerServiceType.MASSOTERAPIA -> EmeraldPrimary
    PartnerServiceType.TREINO_FUNCIONAL -> CobaltAccent
    PartnerServiceType.MUSCULACAO -> AmberKinetic
    PartnerServiceType.OUTROS -> Color(0xFF7C3AED)
}
