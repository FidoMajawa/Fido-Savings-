package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.FidoSavingsTheme
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RedError

object FidoRoutes {
    const val LOGIN = "auth_login"
    const val REGISTER = "auth_register"
    const val OTP = "auth_otp"
    const val FORGOT_PASSWORD = "auth_forgot_password"

    const val HOME = "main_home"
    const val GROUPS = "main_groups"
    const val TRANSACTIONS = "main_transactions"
    const val REPORTS = "main_reports"
    const val PROFILE = "main_profile"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    BottomNavTab(FidoRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavTab(FidoRoutes.GROUPS, "Groups", Icons.Rounded.Groups, Icons.Outlined.Groups),
    BottomNavTab(FidoRoutes.TRANSACTIONS, "Transactions", Icons.Rounded.SwapHoriz, Icons.Outlined.SwapHoriz),
    BottomNavTab(FidoRoutes.REPORTS, "Reports", Icons.Rounded.Description, Icons.Outlined.Description),
    BottomNavTab(FidoRoutes.PROFILE, "Profile", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FidoSavingsTheme {
                FidoSavingsRoot()
            }
        }
    }
}

@Composable
fun FidoSavingsRoot(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingOtpPhone by viewModel.pendingOtpPhone.collectAsStateWithLifecycle()
    val demoOtpBanner by viewModel.demoOtpBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NavyPrimary)
        }
        return
    }

    val isAuthenticated = !uiState.session.userId.isNullOrBlank() && uiState.currentUser != null

    if (!isAuthenticated) {
        val authNavController = rememberNavController()
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            NavHost(
                navController = authNavController,
                startDestination = FidoRoutes.LOGIN,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(FidoRoutes.LOGIN) {
                    LoginScreen(
                        onLogin = { phone, pass ->
                            viewModel.login(phone, pass) {
                                authNavController.navigate(FidoRoutes.OTP)
                            }
                        },
                        onNavigateToRegister = { authNavController.navigate(FidoRoutes.REGISTER) },
                        onNavigateToForgotPassword = { authNavController.navigate(FidoRoutes.FORGOT_PASSWORD) },
                        onLoadDemoWorkspace = { viewModel.loadDemoWorkspace() }
                    )
                }
                composable(FidoRoutes.REGISTER) {
                    RegisterScreen(
                        onRegister = { name, phone, email, pass ->
                            viewModel.register(name, phone, email, pass) {
                                authNavController.navigate(FidoRoutes.OTP)
                            }
                        },
                        onBack = { authNavController.popBackStack() }
                    )
                }
                composable(FidoRoutes.OTP) {
                    OtpVerificationScreen(
                        phone = pendingOtpPhone ?: uiState.session.pendingOtpPhone ?: "",
                        demoOtpCode = demoOtpBanner ?: uiState.session.pendingOtpCode,
                        onVerifyOtp = { code ->
                            val targetPhone = pendingOtpPhone ?: uiState.session.pendingOtpPhone ?: ""
                            viewModel.verifyOtp(targetPhone, code) {}
                        },
                        onResendOtp = {
                            val targetPhone = pendingOtpPhone ?: uiState.session.pendingOtpPhone ?: ""
                            viewModel.resendOtp(targetPhone)
                        },
                        onBack = { authNavController.popBackStack() }
                    )
                }
                composable(FidoRoutes.FORGOT_PASSWORD) {
                    ForgotPasswordScreen(
                        demoOtpCode = demoOtpBanner ?: uiState.session.pendingOtpCode,
                        onRequestReset = { phone, onSent ->
                            viewModel.requestPasswordReset(phone, onSent)
                        },
                        onConfirmReset = { phone, otp, newPass ->
                            viewModel.resetPassword(phone, otp, newPass) {
                                authNavController.popBackStack(FidoRoutes.LOGIN, inclusive = false)
                            }
                        },
                        onBack = { authNavController.popBackStack() }
                    )
                }
            }
        }
    } else {
        val mainNavController = rememberNavController()
        val navBackStackEntry by mainNavController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: FidoRoutes.HOME

        fun navigateTab(route: String) {
            mainNavController.navigate(route) {
                popUpTo(mainNavController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                    icon = {
                                        val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                        if (tab.route == FidoRoutes.PROFILE && uiState.unreadNotificationsCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = RedError) {
                                                        Text("${uiState.unreadNotificationsCount}", color = Color.White)
                                                    }
                                                }
                                            ) {
                                                Icon(icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NavyPrimary,
                                        selectedTextColor = NavyPrimary,
                                        indicatorColor = NavyContainer
                                    )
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
                    if (useNavRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = mainNavController,
                        startDestination = FidoRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(FidoRoutes.HOME) {
                            HomeScreen(
                                state = uiState,
                                onTogglePersonalMode = { viewModel.setPersonalDashboardMode(it) },
                                onSyncNow = { viewModel.syncNow() },
                                onNavigateToGroups = { navigateTab(FidoRoutes.GROUPS) },
                                onNavigateToTransactions = { navigateTab(FidoRoutes.TRANSACTIONS) },
                                onNavigateToReports = { navigateTab(FidoRoutes.REPORTS) },
                                onNavigateToNotifications = { navigateTab(FidoRoutes.PROFILE) }
                            )
                        }
                        composable(FidoRoutes.GROUPS) {
                            GroupsScreen(
                                state = uiState,
                                viewModel = viewModel
                            )
                        }
                        composable(FidoRoutes.TRANSACTIONS) {
                            TransactionsScreen(
                                state = uiState,
                                viewModel = viewModel,
                                onNavigateToGroups = { navigateTab(FidoRoutes.GROUPS) }
                            )
                        }
                        composable(FidoRoutes.REPORTS) {
                            ReportsScreen(
                                state = uiState,
                                viewModel = viewModel,
                                onNavigateToGroups = { navigateTab(FidoRoutes.GROUPS) }
                            )
                        }
                        composable(FidoRoutes.PROFILE) {
                            ProfileScreen(
                                state = uiState,
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }
}
