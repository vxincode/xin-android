package com.example.blogadmin.ui.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.LayoutDashboard
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.Server
import com.composables.icons.lucide.User
import com.example.blogadmin.ui.components.AppBottomBar
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.BottomTab

object Route {
    const val Login = "login"
    const val Dashboard = "dashboard"
    const val Posts = "posts"
    const val Moments = "moments"
    const val Ops = "ops"
    const val Settings = "settings"
    const val Messages = "messages"
    const val Links = "links"
    const val Categories = "categories"
    const val PostEditor = "postEditor?postId={postId}"
    const val MomentEditor = "momentEditor?momentId={momentId}"

    /** id 传 -1 表示新建 */
    fun postEditor(id: Int) = "postEditor?postId=$id"
    fun momentEditor(id: Int) = "momentEditor?momentId=$id"
}

/** 底部导航的五个入口，图标与博客前端的 lucide-react 保持一致。 */
val mainTabs = listOf(
    BottomTab(Route.Dashboard, "概览", Lucide.LayoutDashboard),
    BottomTab(Route.Posts, "文章", Lucide.FileText),
    BottomTab(Route.Moments, "说说", Lucide.MessagesSquare),
    BottomTab(Route.Ops, "运维", Lucide.Server),
    BottomTab(Route.Settings, "我的", Lucide.User),
)

/** 带底部导航的主页面骨架。 */
@Composable
fun MainScaffold(
    currentRoute: String,
    onTabClick: (BottomTab) -> Unit,
    topBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    AppScaffold(
        topBar = topBar,
        bottomBar = { AppBottomBar(mainTabs, currentRoute, onTabClick) },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}
