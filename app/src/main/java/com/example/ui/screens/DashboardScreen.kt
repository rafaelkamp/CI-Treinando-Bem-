package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import com.example.ROUTE_FINANCE
import com.example.ROUTE_PARTNERS
import com.example.ROUTE_SCHEDULE
import com.example.ROUTE_STUDENTS
import com.example.ROUTE_USERS
import com.example.ROUTE_WORKOUTS
import com.example.data.ClassStatus
import com.example.data.DayOfWeekBr
import com.example.data.GymClass
import com.example.data.Modality
import com.example.data.PartnerServiceAttendance
import com.example.data.PartnerServiceType
import com.example.data.Student
import com.example.data.UserRole
import com.example.data.bmiClassification
import com.example.data.formatCentsBrl
import com.example.data.summarizePartnerAttendances
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentStatusBadge
import com.example.ui.components.WeeklyOccupancyChart
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianSlate
import com.example.ui.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    managerName: String,
    effectiveRole: UserRole,
    canManageUsers: Boolean,
    pendingRegistrationsCount: Int = 0,
    classes: List<GymClass>,
    partnerAttendances: List<PartnerServiceAttendance> = emptyList(),
    onQuickAddStudent: () -> Unit,
    onQuickAddTransaction: () -> Unit,
    onQuickAddClass: () -> Unit,
    onQuickAddWorkout: () -> Unit,
    onQuickAddPartner: () -> Unit = {},
    onOpenPartners: () -> Unit = {},
    onNavigateToRoute: (String) -> Unit,
    onOpenUsers: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    hasAppUpdateAvailable: Boolean = false,
    onActivateStudent: (Student) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioHeroHeader(
                managerName = managerName,
                effectiveRole = effectiveRole,
                canManageUsers = canManageUsers,
                pendingRegistrationsCount = pendingRegistrationsCount,
                netBalanceCents = metrics.netBalanceCents,
                activeStudents = metrics.activeStudents,
                profitMarginPercent = metrics.profitMarginPercent,
                occupancyPercent = metrics.occupancyPercent,
                totalCheckIns = metrics.totalCheckIns,
                classesCount = metrics.classesCount,
                workoutsCount = metrics.workoutsCount,
                hasAppUpdateAvailable = hasAppUpdateAvailable,
                onOpenAppUpdates = onOpenAppUpdates,
                onOpenUsers = onOpenUsers,
                onSignOut = onSignOut
            )
        }

        if (canManageUsers && pendingRegistrationsCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberKinetic.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenUsers)
                        .testTag("pending_registrations_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AmberKinetic.copy(alpha = 0.22f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ManageAccounts,
                                    contentDescription = null,
                                    tint = AmberKinetic
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$pendingRegistrationsCount novo(s) cadastro(s) aguardando revisão",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Toque para promover para Professor, Administrativo ou vincular como Aluno.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onOpenUsers,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("Revisar e Promover", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        item {
            QuickActionsRow(
                effectiveRole = effectiveRole,
                onAddStudent = onQuickAddStudent,
                onAddTransaction = onQuickAddTransaction,
                onAddClass = onQuickAddClass,
                onAddWorkout = onQuickAddWorkout,
                onOpenSchedule = { onNavigateToRoute(ROUTE_SCHEDULE) },
                onOpenWorkouts = { onNavigateToRoute(ROUTE_WORKOUTS) }
            )
        }

        if (effectiveRole == UserRole.ALUNO) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiStatCard(
                        title = "Aulas na Grade",
                        value = "${metrics.classesCount}",
                        subtitle = "${metrics.occupancyPercent}% vagas preenchidas",
                        icon = Icons.Filled.CalendarMonth,
                        accentColor = EmeraldPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToRoute(ROUTE_SCHEDULE) }
                            .testTag("kpi_student_classes_card")
                    )
                    KpiStatCard(
                        title = "Treinos & Avaliações",
                        value = "${metrics.workoutsCount}",
                        subtitle = "${metrics.assessmentsCount} avaliações físicas",
                        icon = Icons.Filled.FitnessCenter,
                        accentColor = CobaltAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToRoute(ROUTE_WORKOUTS) }
                            .testTag("kpi_student_workouts_card")
                    )
                }
            }

            item {
                WeeklyOccupancyChart(days = metrics.weeklyOccupancy)
            }

            val activeClasses = classes.filter { it.classStatus != ClassStatus.CANCELADA.name }.take(4)
            if (activeClasses.isNotEmpty()) {
                item {
                    StudentUpcomingClassesCard(
                        classes = activeClasses,
                        onOpenSchedule = { onNavigateToRoute(ROUTE_SCHEDULE) }
                    )
                }
            }

            item {
                TrainingEvolutionCard(
                    metrics = metrics,
                    onOpenWorkouts = { onNavigateToRoute(ROUTE_WORKOUTS) }
                )
            }
        } else {
            // KPI Grid — Frequência & Alunos (Visível para equipe)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiStatCard(
                        title = "Frequência Total",
                        value = "${metrics.totalCheckIns}",
                        subtitle = "Média ${"%.1f".format(metrics.averageCheckInsPerStudent)}/aluno • ${metrics.occupancyPercent}% vagas",
                        icon = Icons.Filled.HowToReg,
                        accentColor = EmeraldPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToRoute(ROUTE_SCHEDULE) }
                            .testTag("kpi_attendance_card")
                    )
                    KpiStatCard(
                        title = "Alunos Ativos",
                        value = "${metrics.activeStudents}",
                        subtitle = "${metrics.totalStudents} cadastrados • ${metrics.pendingStudentsCount} alertas",
                        icon = Icons.Filled.Groups,
                        accentColor = CobaltAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToRoute(ROUTE_STUDENTS) }
                            .testTag("kpi_students_card")
                    )
                }
            }

            // KPIs Financeiros — Apenas Administrador Total
            if (effectiveRole.canAccessFinance) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KpiStatCard(
                            title = "Receita Paga",
                            value = formatCentsBrl(metrics.revenuePaidCents),
                            subtitle = "Ticket: ${formatCentsBrl(metrics.averageTicketCents)}",
                            icon = Icons.Filled.TrendingUp,
                            accentColor = EmeraldPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateToRoute(ROUTE_FINANCE) }
                                .testTag("kpi_revenue_card")
                        )
                        KpiStatCard(
                            title = "Comandas & Espera",
                            value = "${metrics.openComandasCount} / ${metrics.totalWaitlistCount}",
                            subtitle = "${formatCentsBrl(metrics.openComandasTotalCents)} em aberto",
                            icon = Icons.Filled.ReceiptLong,
                            accentColor = AmberKinetic,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateToRoute(ROUTE_FINANCE) }
                                .testTag("kpi_comandas_card")
                        )
                    }
                }
            }

            // Card de Serviços Terceiros (Massoterapia, Funcional, Musculação)
            item {
                PartnerServicesShortcutCard(
                    attendances = partnerAttendances,
                    canAccessFinance = effectiveRole.canAccessFinance,
                    onQuickAdd = onQuickAddPartner,
                    onOpenDashboard = onOpenPartners
                )
            }

            // Pillar 1: Frequência Semanal nas Turmas + Top Alunos Mais Frequentes
            item {
                WeeklyOccupancyChart(days = metrics.weeklyOccupancy)
            }

            if (metrics.topFrequentStudents.isNotEmpty()) {
                item {
                    TopFrequencyCard(
                        students = metrics.topFrequentStudents,
                        onOpenStudents = { onNavigateToRoute(ROUTE_STUDENTS) }
                    )
                }
            }

            // Pillar 2: Evolução de Treinos & Avaliações Físicas
            item {
                TrainingEvolutionCard(
                    metrics = metrics,
                    onOpenWorkouts = { onNavigateToRoute(ROUTE_WORKOUTS) }
                )
            }

            // Pillar 3: Resumo Financeiro — Apenas Administrador Total
            if (effectiveRole.canAccessFinance) {
                item {
                    CashFlowBarChart(
                        revenueCents = metrics.revenuePaidCents,
                        expensesCents = metrics.expensesPaidCents,
                        pendingCents = metrics.pendingReceivablesCents
                    )
                }
            }

            if (metrics.modalityCounts.isNotEmpty()) {
                item {
                    ModalityBreakdownCard(modalityCounts = metrics.modalityCounts)
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Alertas de Retenção & Frequência",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (metrics.retentionAlerts.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { onNavigateToRoute(ROUTE_STUDENTS) }) {
                            Text("Ver todos", maxLines = 1)
                        }
                    }
                }
            }

            if (metrics.retentionAlerts.isEmpty() && metrics.totalStudents == 0) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.FitnessCenter,
                        title = "Painel Integrado Treinando Bem pronto!",
                        subtitle = if (effectiveRole.canEditStudents) {
                            "Cadastre seus primeiros alunos, monte a grade de turmas com vagas e acompanhe a evolução em tempo real."
                        } else {
                            "Gerencie as turmas, registre presenças e prescreva treinos e avaliações físicas."
                        },
                        actionLabel = if (effectiveRole.canEditStudents) "Cadastrar Primeiro Aluno" else "Abrir Agenda de Aulas",
                        onActionClick = if (effectiveRole.canEditStudents) onQuickAddStudent else {
                            { onNavigateToRoute(ROUTE_SCHEDULE) }
                        }
                    )
                }
            } else if (metrics.retentionAlerts.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPrimary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "100% em dia e frequentes!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Todos os alunos estão ativos e com check-ins registrados.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(metrics.retentionAlerts.take(5), key = { it.id }) { student ->
                    RetentionAlertCard(
                        student = student,
                        canEditStudents = effectiveRole.canEditStudents,
                        canAccessFinance = effectiveRole.canAccessFinance,
                        onActivate = { onActivateStudent(student) },
                        onOpenStudents = { onNavigateToRoute(ROUTE_STUDENTS) }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioHeroHeader(
    managerName: String,
    effectiveRole: UserRole,
    canManageUsers: Boolean,
    pendingRegistrationsCount: Int,
    netBalanceCents: Long,
    activeStudents: Int,
    profitMarginPercent: Int,
    occupancyPercent: Int,
    totalCheckIns: Long,
    classesCount: Int,
    workoutsCount: Int,
    hasAppUpdateAvailable: Boolean,
    onOpenAppUpdates: () -> Unit,
    onOpenUsers: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero),
            contentDescription = "Centro Integrado Treinando Bem",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianSlate.copy(alpha = 0.72f),
                            ObsidianSlate.copy(alpha = 0.94f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    com.example.ui.components.TreinandoBemBrandLogo(
                        height = 36.dp,
                        onWhiteBadge = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "CENTRO INTEGRADO",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            color = EmeraldBright.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = effectiveRole.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Olá, $managerName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAppUpdates,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_app_updates_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (hasAppUpdateAvailable) {
                                    Badge(containerColor = AmberKinetic)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = "Atualizações automáticas do aplicativo",
                                tint = if (hasAppUpdateAvailable) AmberKinetic else Color.White
                            )
                        }
                    }
                    if (canManageUsers) {
                        IconButton(
                            onClick = onOpenUsers,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_users_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (pendingRegistrationsCount > 0) {
                                        Badge(containerColor = AmberKinetic) {
                                            Text(pendingRegistrationsCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ManageAccounts,
                                    contentDescription = "Gerenciar perfis e acessos",
                                    tint = if (pendingRegistrationsCount > 0) AmberKinetic else EmeraldBright
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sair da conta",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    when {
                        effectiveRole.canAccessFinance -> {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Saldo Líquido (Margem $profitMarginPercent%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatCentsBrl(netBalanceCents),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                color = EmeraldBright.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$activeStudents ativos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        effectiveRole == UserRole.ALUNO -> {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Portal do Aluno • Treinando Bem",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$classesCount aula(s) • $workoutsCount treino(s)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldBright,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                color = EmeraldBright.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Acesso Aluno",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        else -> {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Operação • Frequência & Grade",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$occupancyPercent% ocupação • $totalCheckIns check-ins",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldBright,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                color = EmeraldBright.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$activeStudents ativos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopFrequencyCard(
    students: List<Student>,
    onOpenStudents: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenStudents)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = AmberKinetic,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ranking de Frequência",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Check-ins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            students.forEachIndexed { index, student ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == 0) AmberKinetic else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = "${student.checkInsCount}x",
                        containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                        contentColor = EmeraldPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingEvolutionCard(
    metrics: DashboardMetrics,
    onOpenWorkouts: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenWorkouts)
            .testTag("training_evolution_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        tint = CobaltAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Evolução de Treinos & Avaliações",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onOpenWorkouts) {
                    Text("Abrir", maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Treinos ativos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${metrics.workoutsCount}",
                        style = MaterialTheme.typography.titleLarge,
                        color = CobaltAccent
                    )
                    Text(
                        text = "Média ${metrics.averageWorkoutMinutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avaliações",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${metrics.assessmentsCount}",
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldPrimary
                    )
                    Text(
                        text = if (metrics.assessmentsCount > 0) {
                            "IMC ${"%.1f".format(metrics.averageBmi)} • BF ${"%.1f".format(metrics.averageBodyFat)}%"
                        } else {
                            "Sem avaliações"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (metrics.workoutModalityCounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    metrics.workoutModalityCounts.take(3).forEach { (mod, count) ->
                        StatusPill(
                            label = "${mod.label}: $count",
                            containerColor = CobaltAccent.copy(alpha = 0.12f),
                            contentColor = CobaltAccent
                        )
                    }
                }
            }

            metrics.recentAssessments.firstOrNull()?.let { latest ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Última avaliação: ${latest.studentName} — ${"%.1f".format(latest.weightKg)} kg • IMC ${"%.1f".format(latest.bmi)} (${bmiClassification(latest.bmi)})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionsRow(
    effectiveRole: UserRole,
    onAddStudent: () -> Unit,
    onAddTransaction: () -> Unit,
    onAddClass: () -> Unit,
    onAddWorkout: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (effectiveRole == UserRole.ALUNO) {
            QuickActionButton(
                icon = Icons.Filled.CalendarMonth,
                label = "Reservar Aula",
                onClick = onOpenSchedule,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_student_schedule")
            )
            QuickActionButton(
                icon = Icons.Filled.FitnessCenter,
                label = "Meus Treinos",
                onClick = onOpenWorkouts,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_student_workouts")
            )
        } else {
            if (effectiveRole.canEditStudents) {
                QuickActionButton(
                    icon = Icons.Filled.AddCircle,
                    label = "Aluno",
                    onClick = onAddStudent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_student")
                )
            }
            if (effectiveRole.canAccessFinance) {
                QuickActionButton(
                    icon = Icons.Filled.PointOfSale,
                    label = "Venda",
                    onClick = onAddTransaction,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_transaction")
                )
            }
            QuickActionButton(
                icon = Icons.Filled.CalendarMonth,
                label = "Aula",
                onClick = onAddClass,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_class")
            )
            QuickActionButton(
                icon = Icons.Filled.FitnessCenter,
                label = "Treino",
                onClick = onAddWorkout,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_workout")
            )
        }
    }
}

@Composable
private fun StudentUpcomingClassesCard(
    classes: List<GymClass>,
    onOpenSchedule: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSchedule)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Próximas Aulas & Vagas",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onOpenSchedule) {
                    Text("Reservar", maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            classes.forEach { cls ->
                val enrolled = maxOf(cls.enrolledCount, cls.reservedStudentNames.size.toLong())
                val freeSpots = (cls.maxCapacity - enrolled).coerceAtLeast(0L)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cls.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${DayOfWeekBr.fromRaw(cls.dayOfWeek).label} • ${cls.timeSlot} • Prof. ${cls.instructor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (freeSpots > 0L) "$freeSpots vagas" else "Espera",
                        containerColor = if (freeSpots > 0L) EmeraldPrimary.copy(alpha = 0.14f) else AmberKinetic.copy(alpha = 0.16f),
                        contentColor = if (freeSpots > 0L) EmeraldPrimary else AmberKinetic
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModalityBreakdownCard(modalityCounts: List<Pair<Modality, Int>>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Alunos por Modalidade",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            modalityCounts.forEach { (modality, count) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = modality.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = CobaltAccent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "$count aluno(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = CobaltAccent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RetentionAlertCard(
    student: Student,
    canEditStudents: Boolean,
    canAccessFinance: Boolean,
    onActivate: () -> Unit,
    onOpenStudents: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenStudents)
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
                    .background(AmberKinetic.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = AmberKinetic
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StudentStatusBadge(student.status)
                    Text(
                        text = when {
                            student.checkInsCount == 0L -> "0 check-ins"
                            canAccessFinance -> formatCentsBrl(student.monthlyFeeCents)
                            else -> Modality.fromRaw(student.modality).label
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            if (canEditStudents) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onActivate,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(
                        imageVector = if (canAccessFinance) Icons.Filled.AttachMoney else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (canAccessFinance) "Regularizar" else "Ativar",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerServicesShortcutCard(
    attendances: List<PartnerServiceAttendance>,
    canAccessFinance: Boolean,
    onQuickAdd: () -> Unit,
    onOpenDashboard: () -> Unit
) {
    val currentMonth = remember { currentCompetenceMonth() }
    val monthItems = remember(attendances, currentMonth) {
        attendances.filter { it.competenceMonth.equals(currentMonth, ignoreCase = true) }
    }
    val summary = remember(monthItems) { summarizePartnerAttendances(monthItems) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDashboard)
            .testTag("dashboard_partner_services_card")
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CobaltAccent.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Handshake,
                            contentDescription = null,
                            tint = CobaltAccent
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Serviços Terceiros ($currentMonth)",
                            style = MaterialTheme.typography.titleMedium,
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
                StatusPill(
                    label = "${summary.totalAttendances} atend.",
                    containerColor = EmeraldPrimary.copy(alpha = 0.14f),
                    contentColor = EmeraldPrimary
                )
            }

            if (summary.byService.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    summary.byService.forEach { svc ->
                        StatusPill(
                            label = "${svc.serviceType.shortLabel}: ${svc.count}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (canAccessFinance && summary.totalAttendances > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Repasse Estúdio",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCentsBrl(summary.totalStudioFeeCents),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pendente Acerto",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCentsBrl(summary.pendingStudioFeeCents),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.pendingStudioFeeCents > 0L) AmberKinetic else EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onQuickAdd,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_add_partner")
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Registrar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenDashboard,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("dashboard_open_partners_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Dashboard / Enviar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

