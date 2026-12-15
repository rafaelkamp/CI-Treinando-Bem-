package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.GymClass
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.data.TreinandoBemRepository
import com.example.data.WorkoutPlan
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.TreinandoBemTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_STUDENTS = "students"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_FINANCE = "finance"
const val ROUTE_WORKOUTS = "workouts"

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
    NavDestinationItem(ROUTE_WORKOUTS, R.string.nav_workouts, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, "nav_workouts")
)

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
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Gestor"
        key(uid) {
            StudioAppShell(
                currentUserId = uid,
                managerName = displayName
            )
        }
    }
}

@Composable
fun StudioAppShell(
    currentUserId: String,
    managerName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(TreinandoBemRepository(db), currentUserId)
            }
        }
    )

    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val classesState by viewModel.classesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val comandasState by viewModel.comandasState.collectAsStateWithLifecycle()
    val workoutsState by viewModel.workoutsState.collectAsStateWithLifecycle()
    val assessmentsState by viewModel.assessmentsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    var showStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }

    var showClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<GymClass?>(null) }

    var showTransactionDialog by remember { mutableStateOf(false) }

    var showWorkoutDialog by remember { mutableStateOf(false) }
    var editingWorkout by remember { mutableStateOf<WorkoutPlan?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToRoute(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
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
                        studioDestinations.forEach { item ->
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
                                label = { Text(label, maxLines = 1) },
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
                        studioDestinations.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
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
                                managerName = managerName,
                                onQuickAddStudent = {
                                    editingStudent = null
                                    showStudentDialog = true
                                    navigateToRoute(ROUTE_STUDENTS)
                                },
                                onQuickAddTransaction = {
                                    showTransactionDialog = true
                                    navigateToRoute(ROUTE_FINANCE)
                                },
                                onQuickAddClass = {
                                    editingClass = null
                                    showClassDialog = true
                                    navigateToRoute(ROUTE_SCHEDULE)
                                },
                                onQuickAddWorkout = {
                                    editingWorkout = null
                                    showWorkoutDialog = true
                                    navigateToRoute(ROUTE_WORKOUTS)
                                },
                                onNavigateToTab = { idx ->
                                    studioDestinations.getOrNull(idx)?.let { navigateToRoute(it.route) }
                                },
                                onActivateStudent = { student ->
                                    viewModel.updateStudentStatus(student.id, StudentStatus.ATIVO)
                                },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }

                        composable(ROUTE_STUDENTS) {
                            StudentsScreen(
                                studentsState = studentsState,
                                workouts = (workoutsState as? UiState.Success)?.data.orEmpty(),
                                assessments = (assessmentsState as? UiState.Success)?.data.orEmpty(),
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
                                onDeleteStudent = { viewModel.deleteStudent(it) }
                            )
                        }

                        composable(ROUTE_SCHEDULE) {
                            ScheduleScreen(
                                classesState = classesState,
                                students = (studentsState as? UiState.Success)?.data.orEmpty(),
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
                            FinanceScreen(
                                transactionsState = transactionsState,
                                comandasState = comandasState,
                                showTransactionDialog = showTransactionDialog,
                                onOpenTransactionDialog = { showTransactionDialog = true },
                                onDismissTransactionDialog = { showTransactionDialog = false },
                                onAddTransaction = { tx ->
                                    viewModel.addTransaction(tx)
                                    showTransactionDialog = false
                                },
                                onToggleTransactionPaid = { viewModel.toggleTransactionPaid(it) },
                                onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                onAddComanda = { viewModel.addComanda(it) },
                                onAddItemToComanda = { cmd, label, cents ->
                                    viewModel.addItemToComanda(cmd, label, cents)
                                },
                                onCloseComanda = { cmd, method ->
                                    viewModel.closeComanda(cmd, method)
                                },
                                onDeleteComanda = { viewModel.deleteComanda(it) }
                            )
                        }

                        composable(ROUTE_WORKOUTS) {
                            WorkoutsScreen(
                                workoutsState = workoutsState,
                                assessmentsState = assessmentsState,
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
                    }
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
