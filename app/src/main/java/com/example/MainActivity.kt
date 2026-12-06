package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.AdminRepository
import com.example.data.repository.FollowXRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReferralScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.FollowXTheme
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.FollowXViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

sealed class FollowXRoute(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : FollowXRoute("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home)
    data object Tasks : FollowXRoute("tasks", R.string.nav_tasks, Icons.Rounded.AssignmentTurnedIn, Icons.Outlined.AssignmentTurnedIn)
    data object Rewards : FollowXRoute("rewards", R.string.nav_rewards, Icons.Rounded.CardGiftcard, Icons.Outlined.CardGiftcard)
    data object Profile : FollowXRoute("profile", R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
    data object Admin : FollowXRoute("admin", R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

private const val ROUTE_WALLET = "wallet"
private const val ROUTE_REFERRALS = "referrals"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { UserPreferencesStore(context.applicationContext) }
            val darkMode by prefs.darkModeEnabled.collectAsStateWithLifecycle(initialValue = true)
            FollowXTheme(darkTheme = darkMode) {
                AppContent()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Crossfade(targetState = currentUser, label = "auth_gate") { user ->
        if (user == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedFollowXShell(
                    currentUserId = uid,
                    firebaseUser = user,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = { currentUser = null }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedFollowXShell(
    currentUserId: String,
    firebaseUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val followXViewModel: FollowXViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                FollowXViewModel(
                    repository = FollowXRepository(db),
                    prefs = UserPreferencesStore(app),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val isAdmin by followXViewModel.isAdmin.collectAsStateWithLifecycle()
    val profileState by followXViewModel.userProfileState.collectAsStateWithLifecycle()
    val walletState by followXViewModel.walletState.collectAsStateWithLifecycle()
    val economyConfig by followXViewModel.economyConfigState.collectAsStateWithLifecycle()
    val tasksState by followXViewModel.tasksState.collectAsStateWithLifecycle()
    val completionsState by followXViewModel.completionsState.collectAsStateWithLifecycle()
    val submissionsState by followXViewModel.submissionsState.collectAsStateWithLifecycle()
    val startedTaskIds by followXViewModel.startedTaskIds.collectAsStateWithLifecycle()
    val rewardsState by followXViewModel.rewardsState.collectAsStateWithLifecycle()
    val promotionsState by followXViewModel.promotionsState.collectAsStateWithLifecycle()
    val referralsState by followXViewModel.referralsState.collectAsStateWithLifecycle()
    val transactionsState by followXViewModel.transactionsState.collectAsStateWithLifecycle()
    val redemptionsState by followXViewModel.redemptionsState.collectAsStateWithLifecycle()
    val notifications by followXViewModel.notificationsList.collectAsStateWithLifecycle()
    val insights by followXViewModel.instagramInsights.collectAsStateWithLifecycle()
    val demoPreview by followXViewModel.demoPreviewEnabled.collectAsStateWithLifecycle()
    val darkMode by followXViewModel.darkModeEnabled.collectAsStateWithLifecycle()
    val actionMessage by followXViewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by followXViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            followXViewModel.clearMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: FollowXRoute.Home.route

    val navItems = remember(isAdmin) {
        buildList {
            add(FollowXRoute.Home)
            add(FollowXRoute.Tasks)
            add(FollowXRoute.Rewards)
            add(FollowXRoute.Profile)
            if (isAdmin) add(FollowXRoute.Admin)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textMuted = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(bgColor)) {
        val useRail = maxWidth >= 600.dp
        val showChromeBars = currentRoute != ROUTE_WALLET && currentRoute != ROUTE_REFERRALS

        Scaffold(
            containerColor = bgColor,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && showChromeBars) {
                    NavigationBar(
                        containerColor = surfaceColor,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navItems.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricViolet,
                                    selectedTextColor = textPrimary,
                                    indicatorColor = RoyalPurple.copy(alpha = 0.2f),
                                    unselectedIconColor = textMuted,
                                    unselectedTextColor = textMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && showChromeBars) {
                    NavigationRail(containerColor = cardColor) {
                        navItems.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.route}"),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricViolet,
                                    selectedTextColor = textPrimary,
                                    indicatorColor = RoyalPurple.copy(alpha = 0.2f),
                                    unselectedIconColor = textMuted,
                                    unselectedTextColor = textMuted
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = FollowXRoute.Home.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(FollowXRoute.Home.route) {
                        HomeDashboardScreen(
                            profileState = profileState,
                            walletState = walletState,
                            economyConfig = economyConfig,
                            tasksState = tasksState,
                            transactionsState = transactionsState,
                            notifications = notifications,
                            insights = insights,
                            isBusy = isBusy,
                            onClaimDailyCheckIn = followXViewModel::claimDailyCheckIn,
                            onClaimRewardedAd = followXViewModel::claimRewardedAd,
                            onApplyReferralCode = followXViewModel::applyReferralCode,
                            onRetry = followXViewModel::retrySyncProfile,
                            onNavigateToTasks = { navigateToTab(FollowXRoute.Tasks.route) },
                            onNavigateToRewards = { navigateToTab(FollowXRoute.Rewards.route) },
                            onNavigateToProfile = { navigateToTab(FollowXRoute.Profile.route) },
                            onNavigateToWallet = { navController.navigate(ROUTE_WALLET) },
                            onNavigateToReferrals = { navController.navigate(ROUTE_REFERRALS) }
                        )
                    }
                    composable(FollowXRoute.Tasks.route) {
                        TasksScreen(
                            profileState = profileState,
                            walletState = walletState,
                            economyConfig = economyConfig,
                            tasksState = tasksState,
                            completionsState = completionsState,
                            submissionsState = submissionsState,
                            startedTaskIds = startedTaskIds,
                            isBusy = isBusy,
                            isTaskCompleted = followXViewModel::isTaskCompleted,
                            onStartTask = followXViewModel::markTaskStarted,
                            onSubmitTask = followXViewModel::submitTaskVerification,
                            onRetry = followXViewModel::retrySyncProfile
                        )
                    }
                    composable(FollowXRoute.Rewards.route) {
                        RewardsScreen(
                            profileState = profileState,
                            walletState = walletState,
                            rewardsState = rewardsState,
                            redemptionsState = redemptionsState,
                            isBusy = isBusy,
                            onRedeemReward = followXViewModel::redeemReward,
                            onRetry = followXViewModel::retrySyncProfile
                        )
                    }
                    composable(FollowXRoute.Profile.route) {
                        ProfileScreen(
                            profileState = profileState,
                            walletState = walletState,
                            transactionsState = transactionsState,
                            isAdmin = isAdmin,
                            demoPreviewEnabled = demoPreview,
                            darkModeEnabled = darkMode,
                            isBusy = isBusy,
                            onSaveProfile = followXViewModel::updateProfile,
                            onToggleDemoPreview = followXViewModel::setDemoInstagramPreview,
                            onToggleDarkMode = followXViewModel::setDarkModeEnabled,
                            onConnectMetaToken = followXViewModel::connectWithMetaAccessToken,
                            onNavigateToWallet = { navController.navigate(ROUTE_WALLET) },
                            onNavigateToReferrals = { navController.navigate(ROUTE_REFERRALS) },
                            onRetry = followXViewModel::retrySyncProfile,
                            onSignOut = onSignOut
                        )
                    }
                    composable(ROUTE_WALLET) {
                        WalletScreen(
                            profileState = profileState,
                            walletState = walletState,
                            economyConfig = economyConfig,
                            transactionsState = transactionsState,
                            submissionsState = submissionsState,
                            referralsState = referralsState,
                            promotionsState = promotionsState,
                            isBusy = isBusy,
                            onClaimPromoCode = followXViewModel::claimPromoCode,
                            onRetry = followXViewModel::retrySyncProfile,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    composable(ROUTE_REFERRALS) {
                        ReferralScreen(
                            profileState = profileState,
                            walletState = walletState,
                            economyConfig = economyConfig,
                            referralsState = referralsState,
                            isBusy = isBusy,
                            onApplyReferralCode = followXViewModel::applyReferralCode,
                            onClaimReferrerPayout = followXViewModel::claimReferrerPayout,
                            onRetry = followXViewModel::retrySyncProfile,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    if (isAdmin) {
                        composable(FollowXRoute.Admin.route) {
                            AdminDashboardRoute(
                                currentUserId = currentUserId,
                                snackbarHostState = snackbarHostState
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminDashboardRoute(
    currentUserId: String,
    snackbarHostState: SnackbarHostState
) {
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AdminViewModel(
                    adminRepository = AdminRepository(db),
                    followXRepository = FollowXRepository(db)
                )
            }
        }
    )

    val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
    val tasksState by adminViewModel.allTasksState.collectAsStateWithLifecycle()
    val submissionsState by adminViewModel.allSubmissionsState.collectAsStateWithLifecycle()
    val rewardsState by adminViewModel.allRewardsState.collectAsStateWithLifecycle()
    val promotionsState by adminViewModel.allPromotionsState.collectAsStateWithLifecycle()
    val referralsState by adminViewModel.allReferralsState.collectAsStateWithLifecycle()
    val transactionsState by adminViewModel.allTransactionsState.collectAsStateWithLifecycle()
    val redemptionsState by adminViewModel.allRedemptionsState.collectAsStateWithLifecycle()
    val alertsState by adminViewModel.alertsState.collectAsStateWithLifecycle()
    val auditLogsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()
    val economyConfig by adminViewModel.economyConfigState.collectAsStateWithLifecycle()
    val adminMessage by adminViewModel.adminMessage.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(adminMessage) {
        adminMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            adminViewModel.clearMessage()
        }
    }

    AdminDashboardScreen(
        usersState = usersState,
        tasksState = tasksState,
        submissionsState = submissionsState,
        rewardsState = rewardsState,
        promotionsState = promotionsState,
        referralsState = referralsState,
        transactionsState = transactionsState,
        redemptionsState = redemptionsState,
        alertsState = alertsState,
        auditLogsState = auditLogsState,
        economyConfig = economyConfig,
        isBusy = isBusy,
        adminViewModel = adminViewModel
    )
}
