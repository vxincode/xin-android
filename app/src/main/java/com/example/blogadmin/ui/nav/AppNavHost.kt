package com.example.blogadmin.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.blogadmin.AppContainer
import com.example.blogadmin.ui.categories.CategoriesScreen
import com.example.blogadmin.ui.categories.CategoriesViewModel
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppToastHost
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.ToastHostState
import com.example.blogadmin.ui.components.appViewModel
import com.example.blogadmin.ui.dashboard.DashboardScreen
import com.example.blogadmin.ui.dashboard.DashboardViewModel
import com.example.blogadmin.ui.links.LinksScreen
import com.example.blogadmin.ui.links.LinksViewModel
import com.example.blogadmin.ui.login.LoginScreen
import com.example.blogadmin.ui.login.LoginViewModel
import com.example.blogadmin.ui.messages.MessagesScreen
import com.example.blogadmin.ui.messages.MessagesViewModel
import com.example.blogadmin.ui.moments.MomentEditorScreen
import com.example.blogadmin.ui.moments.MomentEditorViewModel
import com.example.blogadmin.ui.moments.MomentsScreen
import com.example.blogadmin.ui.moments.MomentsViewModel
import com.example.blogadmin.ui.ops.OpsScreen
import com.example.blogadmin.ui.ops.OpsViewModel
import com.example.blogadmin.ui.posts.PostEditorScreen
import com.example.blogadmin.ui.posts.PostEditorViewModel
import com.example.blogadmin.ui.posts.PostsScreen
import com.example.blogadmin.ui.posts.PostsViewModel
import com.example.blogadmin.ui.settings.SettingsScreen
import com.example.blogadmin.ui.settings.SettingsViewModel
import com.example.blogadmin.ui.theme.BlogAdminTheme
import com.example.blogadmin.ui.theme.palette

@Composable
fun BlogAdminRoot(container: AppContainer) {
    val session by container.session.state.collectAsStateWithLifecycle()
    val toastScope = rememberCoroutineScope()
    val toast = remember { ToastHostState(toastScope) }
    val navController = rememberNavController()

    // 登录失效（401）或主动退出：清空返回栈并回到登录页
    LaunchedEffect(Unit) {
        container.session.expired.collect {
            if (navController.currentDestination?.route != Route.Login) {
                navController.navigate(Route.Login) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        }
    }

    BlogAdminTheme {
        Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
            val current = session
            if (current == null) {
                // 磁盘上的会话还没读出来
                AppLoading()
            } else {
                CompositionLocalProvider(LocalToast provides toast) {
                    AppNavHost(
                        navController = navController,
                        container = container,
                        loggedIn = current.isLoggedIn,
                    )
                }
            }
            AppToastHost(toast)
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    container: AppContainer,
    loggedIn: Boolean,
) {
    val onTabClick: (BottomTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(
        navController = navController,
        startDestination = if (loggedIn) Route.Dashboard else Route.Login,
        // 页面切换不做任何过渡动画
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        composable(Route.Login) {
            val viewModel = appViewModel { LoginViewModel(container.authRepository) }
            LoginScreen(
                viewModel = viewModel,
                onLoggedIn = {
                    navController.navigate(Route.Dashboard) {
                        popUpTo(Route.Login) { inclusive = true }
                    }
                },
            )
        }

        composable(Route.Dashboard) {
            val viewModel = appViewModel {
                DashboardViewModel(container.statsRepository, container.opsRepository)
            }
            DashboardScreen(
                viewModel = viewModel,
                onOpenPost = { id -> navController.navigate(Route.postEditor(id)) },
                onNewPost = { navController.navigate(Route.postEditor(-1)) },
                onNewMoment = { navController.navigate(Route.momentEditor(-1)) },
                onOpenOps = { onTabClick(mainTabs.first { it.route == Route.Ops }) },
                onOpenMessages = { navController.navigate(Route.Messages) },
                onTabClick = onTabClick,
            )
        }

        composable(Route.Posts) {
            val viewModel = appViewModel {
                PostsViewModel(container.postRepository, container.drafts)
            }
            PostsScreen(
                viewModel = viewModel,
                onEdit = { id -> navController.navigate(Route.postEditor(id)) },
                onNew = { navController.navigate(Route.postEditor(-1)) },
                onTabClick = onTabClick,
            )
        }

        composable(Route.Moments) {
            val viewModel = appViewModel {
                MomentsViewModel(container.momentRepository, container.drafts)
            }
            MomentsScreen(
                viewModel = viewModel,
                onEdit = { id -> navController.navigate(Route.momentEditor(id)) },
                onNew = { navController.navigate(Route.momentEditor(-1)) },
                onTabClick = onTabClick,
            )
        }

        composable(Route.Ops) {
            val viewModel = appViewModel { OpsViewModel(container.opsRepository) }
            OpsScreen(viewModel = viewModel, onTabClick = onTabClick)
        }

        composable(Route.Settings) {
            val viewModel = appViewModel {
                SettingsViewModel(
                    container.authRepository,
                    container.session,
                    container.drafts,
                    container.statsRepository,
                )
            }
            SettingsScreen(
                viewModel = viewModel,
                onLoggedOut = {
                    navController.navigate(Route.Login) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
                onOpenMessages = { navController.navigate(Route.Messages) },
                onOpenLinks = { navController.navigate(Route.Links) },
                onOpenCategories = { navController.navigate(Route.Categories) },
                onTabClick = onTabClick,
            )
        }

        composable(Route.Messages) {
            val viewModel = appViewModel { MessagesViewModel(container.messageRepository) }
            MessagesScreen(viewModel = viewModel, onBack = back)
        }

        composable(Route.Links) {
            val viewModel = appViewModel { LinksViewModel(container.linkRepository) }
            LinksScreen(viewModel = viewModel, onBack = back)
        }

        composable(Route.Categories) {
            val viewModel = appViewModel { CategoriesViewModel(container.categoryRepository) }
            CategoriesScreen(viewModel = viewModel, onBack = back)
        }

        composable(
            route = Route.PostEditor,
            arguments = listOf(
                navArgument("postId") {
                    type = NavType.IntType
                    defaultValue = -1
                },
            ),
        ) { entry ->
            val postId = entry.arguments?.getInt("postId") ?: -1
            val viewModel = appViewModel {
                PostEditorViewModel(
                    postId = postId,
                    posts = container.postRepository,
                    media = container.mediaRepository,
                    drafts = container.drafts,
                    typesetCss = container.typesetCss,
                )
            }
            PostEditorScreen(
                viewModel = viewModel,
                mediaRepository = container.mediaRepository,
                onBack = back,
            )
        }

        composable(
            route = Route.MomentEditor,
            arguments = listOf(
                navArgument("momentId") {
                    type = NavType.IntType
                    defaultValue = -1
                },
            ),
        ) { entry ->
            val momentId = entry.arguments?.getInt("momentId") ?: -1
            val viewModel = appViewModel {
                MomentEditorViewModel(
                    momentId = momentId,
                    moments = container.momentRepository,
                    media = container.mediaRepository,
                    drafts = container.drafts,
                )
            }
            MomentEditorScreen(
                viewModel = viewModel,
                mediaRepository = container.mediaRepository,
                onBack = back,
            )
        }
    }
}
