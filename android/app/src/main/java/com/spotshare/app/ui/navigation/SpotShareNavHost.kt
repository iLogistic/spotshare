package com.spotshare.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spotshare.app.ui.auth.LoginScreen
import com.spotshare.app.ui.auth.RegisterScreen
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.GuestScreen
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.create.CreatePostScreen
import com.spotshare.app.ui.dashboard.DashboardScreen
import com.spotshare.app.ui.explore.ExploreScreen
import com.spotshare.app.ui.feed.FeedScreen
import com.spotshare.app.ui.lists.ListDetailScreen
import com.spotshare.app.ui.lists.ListsScreen
import com.spotshare.app.ui.messages.ChatScreen
import com.spotshare.app.ui.messages.ConversationsScreen
import com.spotshare.app.ui.notifications.NotificationsScreen
import com.spotshare.app.ui.post.PostDetailScreen
import com.spotshare.app.ui.profile.EditProfileScreen
import com.spotshare.app.ui.profile.ProfileScreen
import kotlinx.coroutines.flow.MutableStateFlow

object Routes {
    const val FEED = "feed"
    const val EXPLORE = "explore"
    const val CREATE = "create"
    const val INBOX = "inbox"
    const val ME = "me"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val POST = "post/{postId}"
    const val USER = "user/{userId}"
    const val EDIT_PROFILE = "edit_profile"
    const val DASHBOARD = "dashboard"
    const val LISTS = "lists"
    const val LIST = "list/{listId}"
    const val CHAT = "chat/{userId}/{username}"
    const val NOTIFICATIONS = "notifications"

    fun post(id: Int) = "post/$id"
    fun user(id: Int) = "user/$id"
    fun list(id: Int) = "list/$id"
    fun chat(id: Int, username: String) = "chat/$id/${Uri.encode(username)}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.FEED, "Home", Icons.Filled.Home),
    Tab(Routes.EXPLORE, "Explore", Icons.Filled.Explore),
    Tab(Routes.CREATE, "Post", Icons.Filled.AddCircle),
    Tab(Routes.INBOX, "Inbox", Icons.Filled.Forum),
    Tab(Routes.ME, "Profile", Icons.Filled.Person),
)

@Composable
fun SpotShareNavHost(openPostId: MutableStateFlow<Int?>) {
    val main = appViewModel {
        MainViewModel(it.session, it.notificationRepository, it.notificationHelper, it.networkMonitor)
    }
    val state by main.uiState.collectAsState()
    val navController = rememberNavController()

    if (!state.loaded) {
        LoadingBox()
        return
    }

    NotificationPermission(askNow = state.session != null)

    val pendingPost by openPostId.collectAsState()
    LaunchedEffect(pendingPost) {
        pendingPost?.let {
            navController.navigate(Routes.post(it))
            openPostId.value = null
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.openTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        Column(Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom)) {
            Box(Modifier.weight(1f)) {
                AppNavGraph(navController, state, onNotificationsSeen = main::refreshUnread)
            }
            if (!state.network.isOnline) {
                Banner("You're offline. Showing saved content.", Icons.Outlined.CloudOff, warning = true)
            }
        }
    }
}

private fun NavHostController.openTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun AppNavGraph(
    navController: NavHostController,
    state: MainUiState,
    onNotificationsSeen: () -> Unit,
) {
    val loggedIn = state.session != null
    val openPost: (Int) -> Unit = { navController.navigate(Routes.post(it)) }
    val openUser: (Int) -> Unit = { navController.navigate(Routes.user(it)) }
    val openLogin: () -> Unit = { navController.navigate(Routes.LOGIN) }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Routes.FEED) {

        composable(Routes.FEED) {
            FeedScreen(
                isLoggedIn = loggedIn,
                unread = state.unread,
                onPostClick = openPost,
                onUserClick = openUser,
                onNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onLogin = openLogin,
            )
        }
        composable(Routes.EXPLORE) {
            ExploreScreen(onPostClick = openPost, onUserClick = openUser)
        }
        composable(Routes.CREATE) {
            if (loggedIn) {
                CreatePostScreen(
                    isOnline = state.network.isOnline,
                    onPublished = { id ->
                        navController.navigate(Routes.post(id))
                    },
                )
            } else {
                GuestScreen("New spot", "Log in to share your own spots.", openLogin)
            }
        }
        composable(Routes.INBOX) {
            if (loggedIn) {
                ConversationsScreen(
                    unread = state.unread,
                    onOpenChat = { id, name -> navController.navigate(Routes.chat(id, name)) },
                    onNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                )
            } else {
                GuestScreen("Inbox", "Log in to send messages and see your notifications.", openLogin)
            }
        }
        composable(Routes.ME) {
            val session = state.session
            if (session != null) {
                ProfileScreen(
                    userId = session.userId,
                    onBack = null,
                    onPostClick = openPost,
                    onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                    onDashboard = { navController.navigate(Routes.DASHBOARD) },
                    onLists = { navController.navigate(Routes.LISTS) },
                    onMessage = { _, _ -> },
                    onLogin = openLogin,
                )
            } else {
                GuestScreen("Profile", "Log in to see your profile, dashboard and lists.", openLogin)
            }
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                onLoggedIn = back,
                onRegister = { navController.navigate(Routes.REGISTER) },
                onBack = back,
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                onRegistered = { navController.popBackStack(Routes.LOGIN, inclusive = true) },
                onBack = back,
            )
        }
        composable(Routes.EDIT_PROFILE) {
            EditProfileScreen(onDone = back)
        }

        composable(Routes.POST, arguments = listOf(navArgument("postId") { type = NavType.IntType })) { entry ->
            val postId = entry.arguments?.getInt("postId") ?: return@composable
            PostDetailScreen(
                postId = postId,
                isMetered = state.network.isMetered,
                onBack = back,
                onUserClick = openUser,
                onLogin = openLogin,
            )
        }
        composable(Routes.USER, arguments = listOf(navArgument("userId") { type = NavType.IntType })) { entry ->
            val userId = entry.arguments?.getInt("userId") ?: return@composable
            ProfileScreen(
                userId = userId,
                onBack = back,
                onPostClick = openPost,
                onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onDashboard = { navController.navigate(Routes.DASHBOARD) },
                onLists = { navController.navigate(Routes.LISTS) },
                onMessage = { id, name -> navController.navigate(Routes.chat(id, name)) },
                onLogin = openLogin,
            )
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(onBack = back, onPostClick = openPost)
        }
        composable(Routes.LISTS) {
            ListsScreen(onBack = back, onOpenList = { navController.navigate(Routes.list(it)) })
        }
        composable(Routes.LIST, arguments = listOf(navArgument("listId") { type = NavType.IntType })) { entry ->
            val listId = entry.arguments?.getInt("listId") ?: return@composable
            ListDetailScreen(listId = listId, onBack = back, onPostClick = openPost, onUserClick = openUser)
        }

        composable(
            Routes.CHAT,
            arguments = listOf(
                navArgument("userId") { type = NavType.IntType },
                navArgument("username") { type = NavType.StringType },
            ),
        ) { entry ->
            val userId = entry.arguments?.getInt("userId") ?: return@composable
            val username = entry.arguments?.getString("username").orEmpty()
            ChatScreen(
                otherUserId = userId,
                otherUsername = username,
                onBack = back,
                onPostClick = openPost,
                onUserClick = openUser,
            )
        }
        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                onBack = back,
                onPostClick = openPost,
                onUserClick = openUser,
                onSeen = onNotificationsSeen,
            )
        }
    }
}

@Composable
private fun NotificationPermission(askNow: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(askNow) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (askNow && !granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
