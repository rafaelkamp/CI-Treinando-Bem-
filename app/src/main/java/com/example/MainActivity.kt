package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppUpdateManagerHelper
import com.example.data.AppUpdatePreferences
import com.example.data.GitHubApkDownloadStatus
import com.example.data.GitHubApkDownloader
import com.example.data.GitHubApkInstallResult
import com.example.data.GitHubUpdateStatus
import com.example.data.GymClass
import com.example.data.PartnerServiceAttendance
import com.example.data.PlayUpdateStatus
import com.example.data.ResolvedSession
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.TreinandoBemRepository
import com.example.data.UserRole
import com.example.data.WorkoutPlan
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.EmailVerificationScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.AppUpdateBanner
import com.example.ui.screens.AppUpdateSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.PartnerServicesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.screens.UsersScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.AmberKinetic
import com.example.ui.theme.TreinandoBemTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_STUDENTS = "students"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_FINANCE = "finance"
const val ROUTE_WORKOUTS = "workouts"
const val ROUTE_PARTNERS = "partners"
const val ROUTE_USERS = "users"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val studioDestinations = listOf(
    NavDestinationItem(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavDestinationItem(ROUTE_STUDENTS, R.string.nav_students, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_students"),
    NavDestinationItem(ROUTE_SCHEDULE, R.string.nav_schedule, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    NavDestinationItem(ROUTE_FINANCE, R.string.nav_finance, Icons.Filled.Payments, Icons.Outlined.Payments, "nav_finance"),
    NavDestinationItem(ROUTE_WORKOUTS, R.string.nav_workouts, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, "nav_workouts"),
    NavDestinationItem(ROUTE_PARTNERS, R.string.nav_partners, Icons.Filled.Handshake, Icons.Outlined.Handshake, "nav_partners"),
    NavDestinationItem(ROUTE_USERS, R.string.nav_users, Icons.Filled.ManageAccounts, Icons.Outlined.ManageAccounts, "nav_users")
)

private fun isRouteAllowedForRole(route: String, role: UserRole): Boolean =
    when (route) {
        ROUTE_DASHBOARD, ROUTE_SCHEDULE, ROUTE_WORKOUTS -> true
        ROUTE_STUDENTS, ROUTE_PARTNERS -> role.canViewStudents
        ROUTE_FINANCE -> role.canAccessFinance
        ROUTE_USERS -> role.canManageUsers
        else -> false
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TreinandoBemTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var emailVerified by remember {
        mutableStateOf(Firebase.auth.currentUser?.isEmailVerified == true)
    }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            emailVerified = auth.currentUser?.isEmailVerified == true
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                emailVerified = Firebase.auth.currentUser?.isEmailVerified == true
            }
        )
    } else if (!emailVerified) {
        EmailVerificationScreen(
            email = user.email.orEmpty(),
            onVerified = {
                currentUser = Firebase.auth.currentUser
                emailVerified = true
            },
            onSignOut = {
                currentUser = null
                emailVerified = false
            }
        )
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "Usuário"
        var retryTick by remember(uid) { mutableIntStateOf(0) }
        var sessionState by remember(uid) { mutableStateOf<UiState<ResolvedSession>>(UiState.Loading) }

        LaunchedEffect(uid, email, retryTick) {
            sessionState = UiState.Loading
            val databaseId = context.getString(R.string.firestore_database_id)
            val repo = TreinandoBemRepository(FirebaseFirestore.getInstance(databaseId))
            repo.observeUserSession(
                uid = uid,
                email = email,
                displayName = displayName
            ).collect { result ->
                sessionState = result.fold(
                    onSuccess = { UiState.Success(it) },
                    onFailure = {
                        UiState.Error(it.localizedMessage ?: "Não foi possível validar suas permissões de acesso.")
                    }
                )
            }
        }

        when (val state = sessionState) {
            is UiState.Loading -> {
                SessionStatusScaffold {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Carregando perfil de acesso...",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = email.ifBlank { displayName },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Error -> {
                SessionStatusScaffold {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Falha ao validar perfil",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                            modifier = Modifier.weight(0.75f)
                        ) {
                            Text("Sair", maxLines = 1)
                        }
                        Button(
                            onClick = { retryTick += 1 },
                            modifier = Modifier.weight(1.25f)
                        ) {
                            Text("Tentar novamente", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            is UiState.Success -> {
                val session = state.data
                if (!session.isActive) {
                    SessionStatusScaffold {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Acesso Temporariamente Bloqueado",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "A conta ${session.currentEmail} está com o acesso inativo no Centro Integrado Treinando Bem. Solicite a reativação ao Administrador Total.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                            modifier = Modifier.testTag("blocked_sign_out_button")
                        ) {
                            Text("Sair da conta")
                        }
                    }
                } else {
                    key("${session.currentUid}:${session.workspaceOwnerUid}:${session.role.name}") {
                        StudioAppShell(session = session)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionStatusScaffold(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun StudioAppShell(session: ResolvedSession) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val appUpdatePreferences = remember(context) { AppUpdatePreferences(context) }
    val appUpdateHelper = remember(context) { AppUpdateManagerHelper(context) }

    val viewModel: StudioViewModel = viewModel(
        key = "${session.currentUid}:${session.workspaceOwnerUid}:${session.role.name}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(
                    repository = TreinandoBemRepository(db),
                    appUpdatePreferences = AppUpdatePreferences(app.applicationContext),
                    session = session
                )
            }
        }
    )

    val effectiveRole by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val previewRole by viewModel.previewRole.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val classesState by viewModel.classesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val comandasState by viewModel.comandasState.collectAsStateWithLifecycle()
    val workoutsState by viewModel.workoutsState.collectAsStateWithLifecycle()
    val assessmentsState by viewModel.assessmentsState.collectAsStateWithLifecycle()
    val partnerAttendancesState by viewModel.partnerAttendancesState.collectAsStateWithLifecycle()
    val studioUsersState by viewModel.studioUsersState.collectAsStateWithLifecycle()
    val pendingRegistrationsCount by viewModel.pendingRegistrationsCount.collectAsStateWithLifecycle()
    val autoUpdateSettings by viewModel.autoUpdateSettings.collectAsStateWithLifecycle()
    val playUpdateStatus by appUpdateHelper.status.collectAsStateWithLifecycle()
    val githubUpdateStatus by viewModel.githubUpdateStatus.collectAsStateWithLifecycle()
    val githubApkDownloader = remember(context) { GitHubApkDownloader(context) }
    var githubApkDownloadStatus by remember(githubApkDownloader) {
        mutableStateOf(githubApkDownloader.currentStatus())
    }
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()

    val canManageUsers = viewModel.baseRole.canManageUsers
    val effectiveCanManageUsers = effectiveRole.canManageUsers
    val visiblePendingRegistrations = if (effectiveCanManageUsers) pendingRegistrationsCount else 0
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    val bottomDestinations = remember(effectiveRole) {
        studioDestinations.filter { item ->
            item.route != ROUTE_USERS &&
                item.route != ROUTE_PARTNERS &&
                isRouteAllowedForRole(item.route, effectiveRole)
        }
    }

    val railDestinations = remember(effectiveRole) {
        studioDestinations.filter { item ->
            isRouteAllowedForRole(item.route, effectiveRole)
        }
    }

    var showStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }

    var showClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<GymClass?>(null) }

    var showTransactionDialog by remember { mutableStateOf(false) }

    var showWorkoutDialog by remember { mutableStateOf(false) }
    var editingWorkout by remember { mutableStateOf<WorkoutPlan?>(null) }

    var showPartnerDialog by remember { mutableStateOf(false) }
    var editingPartnerAttendance by remember { mutableStateOf<PartnerServiceAttendance?>(null) }

    var showUpdateSheet by remember { mutableStateOf(false) }
    var autoOpenedGitHubTag by remember { mutableStateOf<String?>(null) }
    var autoStartedGitHubTag by remember { mutableStateOf<String?>(null) }

    val hasAppUpdateAvailable = playUpdateStatus is PlayUpdateStatus.Available ||
        playUpdateStatus is PlayUpdateStatus.Downloaded ||
        playUpdateStatus is PlayUpdateStatus.Downloading ||
        (!appUpdateHelper.installedFromPlayStore && githubUpdateStatus is GitHubUpdateStatus.UpdateAvailable)

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            scope.launch {
                snackbarHostState.showSnackbar("Atualização adiada. O aplicativo tentará novamente automaticamente.")
            }
        }
    }

    DisposableEffect(appUpdateHelper) {
        appUpdateHelper.registerListener()
        onDispose { appUpdateHelper.unregisterListener() }
    }

    fun triggerUpdateCheck(autoTrigger: Boolean, forceRestartAutoAttempt: Boolean = false) {
        if (appUpdateHelper.installedFromPlayStore) {
            val networkOk = appUpdatePreferences.isNetworkSuitableForAutoUpdate(autoUpdateSettings.wifiOnlyUpdates)
            val shouldAutoStart = autoTrigger && autoUpdateSettings.autoUpdateEnabled && networkOk
            appUpdateHelper.checkForPlayUpdate(
                autoTriggerIfAvailable = shouldAutoStart,
                forceRestartAutoAttempt = forceRestartAutoAttempt,
                launcher = playUpdateLauncher
            )
            viewModel.markUpdateCheckedNow()
        } else {
            viewModel.checkGitHubUpdates(force = forceRestartAutoAttempt)
        }
    }

    fun downloadAvailableGitHubUpdate() {
        val release = (githubUpdateStatus as? GitHubUpdateStatus.UpdateAvailable)?.release ?: return
        scope.launch {
            githubApkDownloadStatus = withContext(Dispatchers.IO) {
                githubApkDownloader.startDownload(
                    release = release,
                    wifiOnly = autoUpdateSettings.wifiOnlyUpdates
                )
            }
        }
    }

    fun installDownloadedGitHubUpdate() {
        val downloadId = githubApkDownloadStatus.downloadId ?: return
        when (val result = githubApkDownloader.install(downloadId)) {
            GitHubApkInstallResult.Started -> Unit
            GitHubApkInstallResult.PermissionRequired -> {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Permita instalações por esta fonte nas configurações e toque em Instalar novamente."
                    )
                }
            }
            is GitHubApkInstallResult.Failed -> {
                scope.launch { snackbarHostState.showSnackbar(result.message) }
            }
        }
    }

    LaunchedEffect(
        githubUpdateStatus,
        autoUpdateSettings.autoUpdateEnabled,
        autoUpdateSettings.wifiOnlyUpdates,
        autoUpdateSettings.dismissedReleaseTag
    ) {
        val available = githubUpdateStatus as? GitHubUpdateStatus.UpdateAvailable ?: return@LaunchedEffect
        githubApkDownloadStatus = withContext(Dispatchers.IO) {
            githubApkDownloader.statusForRelease(available.release.tagName)
        }
        if (!appUpdateHelper.installedFromPlayStore &&
            autoUpdateSettings.autoUpdateEnabled &&
            autoUpdateSettings.dismissedReleaseTag != available.release.tagName
        ) {
            val networkSuitable = appUpdatePreferences.isNetworkSuitableForAutoUpdate(
                wifiOnly = autoUpdateSettings.wifiOnlyUpdates
            )
            if (networkSuitable && autoStartedGitHubTag != available.release.tagName) {
                val downloadStatus = withContext(Dispatchers.IO) {
                    githubApkDownloader.startDownload(
                        release = available.release,
                        wifiOnly = autoUpdateSettings.wifiOnlyUpdates
                    )
                }
                githubApkDownloadStatus = downloadStatus
                autoStartedGitHubTag = if (downloadStatus is GitHubApkDownloadStatus.Failed) {
                    null
                } else {
                    available.release.tagName
                }
            }
            if (autoOpenedGitHubTag != available.release.tagName) {
                autoOpenedGitHubTag = available.release.tagName
                showUpdateSheet = true
            }
        }
    }

    LaunchedEffect(githubApkDownloadStatus.downloadId) {
        val downloadId = githubApkDownloadStatus.downloadId ?: return@LaunchedEffect
        while (isActive) {
            val status = withContext(Dispatchers.IO) {
                githubApkDownloader.queryStatus(downloadId)
            }
            githubApkDownloadStatus = status
            if (status !is GitHubApkDownloadStatus.Waiting &&
                status !is GitHubApkDownloadStatus.Downloading
            ) {
                break
            }
            delay(1_000L)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (autoUpdateSettings.autoUpdateEnabled) {
            triggerUpdateCheck(autoTrigger = true)
        }
    }

    // Instala automaticamente em segundo plano ao minimizar se uma atualização Play já tiver sido baixada
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (autoUpdateSettings.autoUpdateEnabled && playUpdateStatus is PlayUpdateStatus.Downloaded) {
            appUpdateHelper.completeFlexibleUpdate()
        }
    }

    // Verificação automática contínua enquanto o app estiver aberto
    LaunchedEffect(autoUpdateSettings.autoUpdateEnabled, autoUpdateSettings.wifiOnlyUpdates) {
        if (autoUpdateSettings.autoUpdateEnabled) {
            while (isActive) {
                delay(5 * 60 * 1000L)
                triggerUpdateCheck(autoTrigger = true)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToRoute(route: String) {
        if (!isRouteAllowedForRole(route, effectiveRole)) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(currentRoute, effectiveRole) {
        if (!isRouteAllowedForRole(currentRoute, effectiveRole)) {
            navigateToRoute(ROUTE_DASHBOARD)
        }
    }

    val defaultStudentName = remember(session) {
        session.linkedStudentName.ifBlank {
            if (session.role == UserRole.ALUNO) session.displayName else ""
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        bottomDestinations.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        header = {
                            ColumnHeaderLogo()
                        }
                    ) {
                        railDestinations.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (item.route == ROUTE_USERS && visiblePendingRegistrations > 0) {
                                                Badge { Text(visiblePendingRegistrations.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (previewRole != null && canManageUsers) {
                        Surface(
                            color = AmberKinetic.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("role_preview_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Preview,
                                        contentDescription = null,
                                        tint = AmberKinetic,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Simulando perfil: ${effectiveRole.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    onClick = { viewModel.setPreviewRole(null) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("exit_role_preview_button")
                                ) {
                                    Text("Voltar", maxLines = 1)
                                }
                            }
                        }
                    }

                    AppUpdateBanner(
                        playStatus = playUpdateStatus,
                        githubStatus = githubUpdateStatus,
                        githubApkDownloadStatus = githubApkDownloadStatus,
                        dismissedVersionCode = autoUpdateSettings.dismissedVersionCode,
                        dismissedReleaseTag = autoUpdateSettings.dismissedReleaseTag,
                        onCheckOrOpenSheet = { showUpdateSheet = true },
                        onDownloadGitHubUpdate = { downloadAvailableGitHubUpdate() },
                        onInstallGitHubUpdate = { installDownloadedGitHubUpdate() },
                        onInstallPlayDownloaded = { appUpdateHelper.completeFlexibleUpdate() },
                        onStartPlayUpdate = { available ->
                            appUpdateHelper.startUpdateFlow(
                                launcher = playUpdateLauncher,
                                appUpdateInfo = available.updateInfo,
                                isImmediate = available.isHighPriority
                            )
                        },
                        onDismiss = { code -> viewModel.dismissUpdateBanner(code) },
                        onDismissGitHub = { tag -> viewModel.dismissGitHubUpdateBanner(tag) }
                    )

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD,
                            modifier = Modifier
                                .widthIn(max = 900.dp)
                                .fillMaxSize()
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    metrics = metrics,
                                    managerName = session.displayName,
                                    effectiveRole = effectiveRole,
                                    canManageUsers = effectiveCanManageUsers,
                                    pendingRegistrationsCount = visiblePendingRegistrations,
                                    classes = (classesState as? UiState.Success)?.data.orEmpty(),
                                    partnerAttendances = (partnerAttendancesState as? UiState.Success)?.data.orEmpty(),
                                    onQuickAddStudent = {
                                        if (effectiveRole.canEditStudents) {
                                            editingStudent = null
                                            showStudentDialog = true
                                            navigateToRoute(ROUTE_STUDENTS)
                                        }
                                    },
                                    onQuickAddTransaction = {
                                        if (effectiveRole.canAccessFinance) {
                                            showTransactionDialog = true
                                            navigateToRoute(ROUTE_FINANCE)
                                        }
                                    },
                                    onQuickAddClass = {
                                        if (effectiveRole.canManageSchedule) {
                                            editingClass = null
                                            showClassDialog = true
                                            navigateToRoute(ROUTE_SCHEDULE)
                                        }
                                    },
                                    onQuickAddWorkout = {
                                        if (effectiveRole.canEditWorkouts) {
                                            editingWorkout = null
                                            showWorkoutDialog = true
                                            navigateToRoute(ROUTE_WORKOUTS)
                                        }
                                    },
                                    onQuickAddPartner = {
                                        if (effectiveRole.canViewStudents) {
                                            editingPartnerAttendance = null
                                            showPartnerDialog = true
                                            navigateToRoute(ROUTE_PARTNERS)
                                        }
                                    },
                                    onOpenPartners = { navigateToRoute(ROUTE_PARTNERS) },
                                    onNavigateToRoute = { route -> navigateToRoute(route) },
                                    onOpenUsers = { navigateToRoute(ROUTE_USERS) },
                                    onOpenAppUpdates = { showUpdateSheet = true },
                                    hasAppUpdateAvailable = hasAppUpdateAvailable,
                                    onActivateStudent = { student ->
                                        if (effectiveRole.canEditStudents) {
                                            viewModel.updateStudentStatus(student.id, StudentStatus.ATIVO)
                                        }
                                    },
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }

                            composable(ROUTE_STUDENTS) {
                                if (!effectiveRole.canViewStudents) {
                                    RestrictedAccessScreen(
                                        moduleTitle = "Gestão de Alunos",
                                        onBackToDashboard = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                } else {
                                    StudentsScreen(
                                        studentsState = studentsState,
                                        workouts = (workoutsState as? UiState.Success)?.data.orEmpty(),
                                        assessments = (assessmentsState as? UiState.Success)?.data.orEmpty(),
                                        classes = (classesState as? UiState.Success)?.data.orEmpty(),
                                        transactions = (transactionsState as? UiState.Success)?.data.orEmpty(),
                                        managerName = session.displayName,
                                        canEditStudents = effectiveRole.canEditStudents,
                                        canAccessFinance = effectiveRole.canAccessFinance,
                                        showDialog = showStudentDialog,
                                        editingStudent = editingStudent,
                                        onOpenAddDialog = {
                                            editingStudent = null
                                            showStudentDialog = true
                                        },
                                        onOpenEditDialog = { student ->
                                            editingStudent = student
                                            showStudentDialog = true
                                        },
                                        onDismissDialog = { showStudentDialog = false },
                                        onSaveStudent = { student ->
                                            viewModel.saveStudent(student)
                                            showStudentDialog = false
                                        },
                                        onCheckInStudent = { viewModel.recordStudentCheckIn(it) },
                                        onUpdateStatus = { id, status -> viewModel.updateStudentStatus(id, status) },
                                        onDeleteStudent = { viewModel.deleteStudent(it) },
                                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                    )
                                }
                            }

                            composable(ROUTE_SCHEDULE) {
                                ScheduleScreen(
                                    classesState = classesState,
                                    students = (studentsState as? UiState.Success)?.data.orEmpty(),
                                    canManageSchedule = effectiveRole.canManageSchedule,
                                    defaultStudentName = defaultStudentName,
                                    showDialog = showClassDialog,
                                    editingClass = editingClass,
                                    onOpenAddDialog = {
                                        editingClass = null
                                        showClassDialog = true
                                    },
                                    onOpenEditDialog = { gymClass ->
                                        editingClass = gymClass
                                        showClassDialog = true
                                    },
                                    onDismissDialog = { showClassDialog = false },
                                    onSaveClass = { gymClass ->
                                        viewModel.saveGymClass(gymClass)
                                        showClassDialog = false
                                    },
                                    onReserveSpot = { gymClass, studentName, matched ->
                                        viewModel.reserveClassSpot(gymClass, studentName, matched)
                                    },
                                    onCancelReservation = { gymClass, studentName ->
                                        viewModel.cancelClassReservation(gymClass, studentName)
                                    },
                                    onUpdateCapacityAndStatus = { gymClass, newCap, newStatus ->
                                        viewModel.updateClassCapacityAndStatus(gymClass, newCap, newStatus)
                                    },
                                    onDeleteClass = { viewModel.deleteGymClass(it) }
                                )
                            }

                            composable(ROUTE_FINANCE) {
                                if (!effectiveRole.canAccessFinance) {
                                    RestrictedAccessScreen(
                                        moduleTitle = "Módulo Financeiro",
                                        onBackToDashboard = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                } else {
                                    FinanceScreen(
                                        transactionsState = transactionsState,
                                        comandasState = comandasState,
                                        students = (studentsState as? UiState.Success)?.data.orEmpty(),
                                        partnerAttendances = (partnerAttendancesState as? UiState.Success)?.data.orEmpty(),
                                        managerName = session.displayName,
                                        showTransactionDialog = showTransactionDialog,
                                        onOpenTransactionDialog = { showTransactionDialog = true },
                                        onDismissTransactionDialog = { showTransactionDialog = false },
                                        onAddTransaction = { tx ->
                                            viewModel.addTransaction(tx)
                                            showTransactionDialog = false
                                        },
                                        onUpdateTransaction = { tx ->
                                            viewModel.updateTransaction(tx)
                                        },
                                        onSettleTransaction = { tx, status, method ->
                                            viewModel.settleTransaction(tx, status, method)
                                        },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onGenerateMonthlyTuitions = { month ->
                                            viewModel.generateMonthlyTuitions(month)
                                        },
                                        onReceiveStudentTuition = { student, pendingTx, month, method ->
                                            viewModel.receiveStudentTuition(student, pendingTx, month, method)
                                        },
                                        onAddComanda = { viewModel.addComanda(it) },
                                        onAddItemToComanda = { cmd, label, cents ->
                                            viewModel.addItemToComanda(cmd, label, cents)
                                        },
                                        onCloseComanda = { cmd, method ->
                                            viewModel.closeComanda(cmd, method)
                                        },
                                        onDeleteComanda = { viewModel.deleteComanda(it) },
                                        onOpenPartners = { navigateToRoute(ROUTE_PARTNERS) },
                                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                    )
                                }
                            }

                            composable(ROUTE_WORKOUTS) {
                                WorkoutsScreen(
                                    workoutsState = workoutsState,
                                    assessmentsState = assessmentsState,
                                    canEditWorkouts = effectiveRole.canEditWorkouts,
                                    showWorkoutDialog = showWorkoutDialog,
                                    editingWorkout = editingWorkout,
                                    onOpenAddWorkout = {
                                        editingWorkout = null
                                        showWorkoutDialog = true
                                    },
                                    onOpenEditWorkout = { workout ->
                                        editingWorkout = workout
                                        showWorkoutDialog = true
                                    },
                                    onDismissWorkoutDialog = { showWorkoutDialog = false },
                                    onSaveWorkout = { workout ->
                                        viewModel.saveWorkout(workout)
                                        showWorkoutDialog = false
                                    },
                                    onDeleteWorkout = { viewModel.deleteWorkout(it) },
                                    onSaveAssessment = { viewModel.saveAssessment(it) },
                                    onDeleteAssessment = { viewModel.deleteAssessment(it) }
                                )
                            }

                            composable(ROUTE_PARTNERS) {
                                if (!effectiveRole.canViewStudents) {
                                    RestrictedAccessScreen(
                                        moduleTitle = "Serviços Terceiros & Espaço",
                                        onBackToDashboard = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                } else {
                                    PartnerServicesScreen(
                                        attendancesState = partnerAttendancesState,
                                        students = (studentsState as? UiState.Success)?.data.orEmpty(),
                                        managerName = session.displayName,
                                        canAccessFinance = effectiveRole.canAccessFinance,
                                        canDelete = effectiveRole.canEditStudents,
                                        showFormDialog = showPartnerDialog,
                                        editingAttendance = editingPartnerAttendance,
                                        onOpenAddDialog = {
                                            editingPartnerAttendance = null
                                            showPartnerDialog = true
                                        },
                                        onOpenEditDialog = { attendance ->
                                            editingPartnerAttendance = attendance
                                            showPartnerDialog = true
                                        },
                                        onDismissFormDialog = { showPartnerDialog = false },
                                        onSaveAttendance = { attendance ->
                                            viewModel.savePartnerAttendance(attendance)
                                            showPartnerDialog = false
                                        },
                                        onToggleSettlement = { attendance ->
                                            viewModel.togglePartnerSettlement(attendance)
                                        },
                                        onSettleMonthBatch = { month, provider, recordInCashFlow, method ->
                                            viewModel.settlePartnerMonthBatch(
                                                competenceMonth = month,
                                                providerFilter = provider,
                                                recordInCashFlow = recordInCashFlow,
                                                paymentMethod = method
                                            )
                                        },
                                        onDeleteAttendance = { viewModel.deletePartnerAttendance(it) },
                                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                        onBack = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                }
                            }

                            composable(ROUTE_USERS) {
                                if (!effectiveCanManageUsers) {
                                    RestrictedAccessScreen(
                                        moduleTitle = "Gestão de Perfis e Acessos",
                                        onBackToDashboard = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                } else {
                                    UsersScreen(
                                        usersState = studioUsersState,
                                        currentEmail = session.currentEmail,
                                        workspaceOwnerUid = session.workspaceOwnerUid,
                                        previewRole = previewRole,
                                        onSelectPreviewRole = { viewModel.setPreviewRole(it) },
                                        onSaveUser = { viewModel.saveStudioUser(it) },
                                        onDeleteUser = { viewModel.deleteStudioUser(it) },
                                        onBack = { navigateToRoute(ROUTE_DASHBOARD) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUpdateSheet) {
        AppUpdateSheet(
            settings = autoUpdateSettings,
            playStatus = playUpdateStatus,
            githubStatus = githubUpdateStatus,
            githubApkDownloadStatus = githubApkDownloadStatus,
            installedFromPlayStore = appUpdateHelper.installedFromPlayStore,
            onToggleAutoUpdate = { enabled ->
                viewModel.setAutoUpdateEnabled(enabled)
                if (enabled) {
                    triggerUpdateCheck(autoTrigger = true, forceRestartAutoAttempt = true)
                }
            },
            onToggleWifiOnly = { viewModel.setWifiOnlyUpdates(it) },
            onCheckNow = {
                triggerUpdateCheck(
                    autoTrigger = autoUpdateSettings.autoUpdateEnabled,
                    forceRestartAutoAttempt = true
                )
            },
            onStartPlayUpdate = { available ->
                appUpdateHelper.startUpdateFlow(
                    launcher = playUpdateLauncher,
                    appUpdateInfo = available.updateInfo,
                    isImmediate = available.isHighPriority
                )
            },
            onCompletePlayUpdate = { appUpdateHelper.completeFlexibleUpdate() },
            onDownloadGitHubUpdate = { downloadAvailableGitHubUpdate() },
            onInstallGitHubUpdate = { installDownloadedGitHubUpdate() },
            onDismiss = { showUpdateSheet = false }
        )
    }
}

@Composable
private fun RestrictedAccessScreen(
    moduleTitle: String,
    onBackToDashboard: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Acesso Restrito",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "O seu perfil atual não tem permissão para acessar $moduleTitle.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBackToDashboard) {
                    Text("Voltar ao Painel")
                }
            }
        }
    }
}

@Composable
private fun ColumnHeaderLogo() {
    Spacer(modifier = Modifier.height(8.dp))
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 2.dp,
        modifier = Modifier.padding(bottom = 12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_treinando_bem_dumbbell),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.Black),
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .size(width = 36.dp, height = 22.dp)
        )
    }
}
