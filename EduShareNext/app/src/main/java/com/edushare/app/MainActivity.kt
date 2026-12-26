package com.edushare.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.edushare.app.docviewer.DocViewerScreen
import com.edushare.app.contentviewer.ContentViewerScreen
import com.edushare.app.diagnostic.DiagnosticScreen
import com.edushare.app.notification.NotificationScreen
import com.edushare.app.notification.NotificationPushService
import com.edushare.app.notification.NotificationPresenter
import com.edushare.app.notification.NotificationBanner
import com.edushare.app.notification.AppForegroundTracker
import com.edushare.core.navigation.BottomTab
import com.edushare.core.navigation.Routes
import com.edushare.core.common.NotificationPushBus
import com.edushare.core.common.KickoutBus
import com.edushare.core.datastore.ThemeMode
import com.edushare.core.datastore.TokenDataStore
import com.edushare.core.ui.theme.EduShareTheme
import com.edushare.core.ui.components.expressiveClickable
import com.edushare.core.ui.components.Squircle
import compose.icons.TablerIcons
import com.edushare.domain.repository.AuthRepository
import com.edushare.feature.auth.AuthScreen
import com.edushare.feature.analysis.AnalysisScreen
import com.edushare.feature.course.CourseScreen
import com.edushare.feature.discover.DiscoverScreen
import com.edushare.feature.home.HomeScreen
import com.edushare.feature.knowledge.FavoritesScreen
import com.edushare.feature.knowledge.KnowledgeScreen
import com.edushare.feature.learningpass.LearningPassScreen
import com.edushare.feature.note.NoteEditorScreen
import com.edushare.feature.note.NoteScreen
import com.edushare.feature.profile.ProfileScreen
import com.edushare.feature.profile.CertificationScreen
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import compose.icons.tablericons.Compass
import compose.icons.tablericons.Plus
import compose.icons.tablericons.User
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** 主入口：全局主题 + 登录态判定 + 底部三栏导航 + 页面路由。 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var tokenDataStore: TokenDataStore
    @Inject lateinit var notificationPushBus: NotificationPushBus
    @Inject lateinit var kickoutBus: com.edushare.core.common.KickoutBus

    // 通知栏点击跳转事件：onCreate 冷启动与 onNewIntent 后台唤醒都投递到这里，
    // Compose 侧统一 collect，避免只处理其一导致后台点击无响应。
    private val _openNotifications = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openNotifications: SharedFlow<Unit> = _openNotifications.asSharedFlow()

    private val _openShareLink = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openShareLink: SharedFlow<String> = _openShareLink.asSharedFlow()

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == NotificationPresenter.ACTION_OPEN_NOTIFICATIONS) {
            _openNotifications.tryEmit(Unit)
            intent.action = null // 消费一次，避免旋转屏幕重复导航
        }
        if (intent?.action == Intent.ACTION_VIEW && intent.data?.scheme == "edushare" && intent.data?.host == "share") {
            val segs = intent.data?.pathSegments.orEmpty()
            if (segs.size >= 2) {
                val type = segs[0].uppercase()
                val id = segs[1].toLongOrNull()
                if (id != null && (type == "NOTE" || type == "CAMPUS_POST" || type == "CAMPUS")) {
                    _openShareLink.tryEmit(if (type == "NOTE") Routes.contentViewer("note", id) else Routes.contentViewer("campus", id))
                }
            }
            intent.action = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            val themeMode by tokenDataStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.AUTO)
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.AUTO -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val appScope = rememberCoroutineScope()
            // 状态栏跟随全局主题：背景色 + 图标颜色（浅色主题→深色图标，深色主题→浅色图标）
            val activityWindow = this@MainActivity.window
            androidx.compose.runtime.LaunchedEffect(darkTheme) {
                val barColor = if (darkTheme) 0xFF121212.toInt() else 0xFFFFFFFF.toInt()
                activityWindow.statusBarColor = barColor
                activityWindow.navigationBarColor = barColor
                val insetsController = androidx.core.view.WindowCompat.getInsetsController(activityWindow, activityWindow.decorView)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
            // 启动页：3 秒后显示主界面；开屏图由 SplashViewModel 预取并缓存
            val splashVm: com.edushare.app.splash.SplashViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            // 全局版本更新检查：进入 App 自动检查，设置页可手动触发
            val updateVm: com.edushare.app.update.AppUpdateViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(3000)
                showSplash = false
            }
            EduShareTheme(darkTheme = darkTheme) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                EduShareApp(
                    authRepository = authRepository,
                    darkTheme = darkTheme,
                    notificationPushBus = notificationPushBus,
                    kickoutBus = this@MainActivity.kickoutBus,
                    openNotifications = this@MainActivity.openNotifications,
                    openShareLink = this@MainActivity.openShareLink,
                    settingsScreen = { onBack, onNavigate ->
                        com.edushare.app.settings.SettingsScreen(
                            currentMode = themeMode,
                            onModeChange = { mode -> appScope.launch { tokenDataStore.saveThemeMode(mode) } },
                            onLogout = { appScope.launch { authRepository.logout() } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            onCheckUpdate = { updateVm.checkManually() }
                        )
                    }
                )
                com.edushare.app.update.AppUpdateHost(updateVm)
                if (showSplash) {
                    com.edushare.app.splash.SplashScreen(imageUrl = splashVm.cachedUrl.collectAsState().value)
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EduShareApp(
    authRepository: AuthRepository,
    settingsScreen: @Composable (onBack: () -> Unit, onNavigate: (String) -> Unit) -> Unit,
    notificationPushBus: NotificationPushBus,
    kickoutBus: com.edushare.core.common.KickoutBus,
    openNotifications: SharedFlow<Unit>,
    openShareLink: SharedFlow<String>,
    darkTheme: Boolean = false
) {
    val isLoggedIn by authRepository.isLoggedIn.collectAsStateWithLifecycle(initialValue = false)
    val navController = rememberNavController()
    var banner by remember { mutableStateOf<Pair<String, String>?>(null) }
    var kickDialogText by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // Android 13+ 动态申请通知栏权限（拒绝也不阻断业务，前台服务照常运行）
    val requestNotificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (!granted) Toast.makeText(context, "请开启通知权限以接收后台消息", Toast.LENGTH_LONG).show() }

    // 登录期间由普通后台 Service 维持 SSE 长连接；退出登录停止服务（避免前台服务超时闪退）
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (android.content.pm.PackageManager.PERMISSION_GRANTED != context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            // 前台服务保活：确保在 5 秒内调用 startForeground，避免后台被冻结导致 SSE 断开、通知不弹
            androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, NotificationPushService::class.java))
        } else {
            context.stopService(Intent(context, NotificationPushService::class.java))
        }
    }
    // 通知栏点击「查看」→ 跳转消息中心（冷启动与后台唤醒两条路径统一在此处理）
    LaunchedEffect(Unit) {
        openNotifications.collect { navController.navigate(Routes.NOTIFICATIONS) }
    }
    // 分享链接（edushare://share/...）→ 直达对应笔记/校园圈详情
    LaunchedEffect(Unit) {
        openShareLink.collect { route -> navController.navigate(route) }
    }
    // App 打开后自动读取剪贴板：若含 edushare://share/ 口令或分享页链接，直接加载对应内容
    // 仅消费一次（consumePrimaryClip），避免重复弹同一内容；无权限/无匹配时静默忽略。
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    var clipboardShareText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn || clipboard == null) return@LaunchedEffect
        val clip = runCatching { clipboard.primaryClip }.getOrNull() ?: return@LaunchedEffect
        val text = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it)?.coerceToText(context)?.toString() }
            .joinToString("\n")
        val re = Regex("edushare://share/(NOTE|CAMPUS_POST|CAMPUS)/(\\d+)", RegexOption.IGNORE_CASE)
        val m = re.find(text) ?: return@LaunchedEffect
        val type = m.groupValues[1].uppercase()
        val id = m.groupValues[2].toLongOrNull() ?: return@LaunchedEffect
        runCatching { clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "")) }
        clipboardShareText = m.value
        val route = if (type == "NOTE") Routes.contentViewer("note", id) else Routes.contentViewer("campus", id)
        navController.navigate(route)
    }
    // 收到实时推送 → 前台弹自定义横幅（后台由普通 Service 弹系统通知栏，二者互斥不重复）
    LaunchedEffect(Unit) {
        notificationPushBus.events.collect { push ->
            if (push.isKickout) {
                kickoutBus.emit(push.commentContent
                    ?: ("账号：" + (push.accountName ?: "未知") + "\n时间：" + (push.loginTime ?: "未知")
                        + "\n登录 IP：" + (push.loginIp ?: "未知") + "\n原因：" + (push.kickReason ?: "账号已在其他设备登录")))
                return@collect
            }
            // 前台只显示应用内横幅，取消可能残留的系统通知；后台由服务弹系统通知栏。
            NotificationPresenter.cancelLastMessageNotification(context)
            val pair = when (push.type) {
                "PUBLISH" -> "新笔记" to "${push.actorName ?: "同学"}发布了新笔记：${push.noteTitle ?: ""}"
                "AUDIT" -> "审核结果" to (push.commentContent ?: "你的内容审核状态已更新")
                "SYSTEM" -> "系统消息" to (push.commentContent ?: "你有一条新系统消息")
                else -> "新评论" to "${push.actorName ?: "同学"}评论了你的笔记：${push.commentContent ?: ""}"
            }
            banner = pair
        }
    }

    // 任何 HTTP 401/1003 或 SSE KICK_OUT 都触发全局提示并强制回登录页
    // 以 isLoggedIn 为 key：登录态变化时重建订阅，且仅当前已登录状态才响应，忽略旧会话迟到的踢出信号
    LaunchedEffect(isLoggedIn) {
        kickoutBus.events.collect { event ->
            if (!isLoggedIn) return@collect
            if (kickDialogText == null) kickDialogText = event.message
            com.edushare.core.network.NotificationStreamClientHolder.stop()
            context.stopService(Intent(context, com.edushare.app.notification.NotificationPushService::class.java))
            // 立即清本地凭证：isLoggedIn 变 false 后 MainActivity 自动切回 AuthScreen 登录页
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob()).launch {
                authRepository.logout(invalidateServer = false)
            }
        }
    }
    // 应用被系统杀掉后重开：KickoutBus 新实例收不到 SSE KICK_OUT，但登录页仍保留上次挤下线文案，
    // 回到前台时若仍处于已登录状态则补弹全局确认弹窗，避免出现「应用没退出、还显示在线」的假象。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isLoggedIn, kickDialogText) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isLoggedIn && !KickoutBus.lastMessage.isNullOrBlank() && kickDialogText == null) {
                kickoutBus.emit(KickoutBus.lastMessage!!)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 全局只能点确定的挤下线弹窗：点击确定清除本地凭证并退出登录
    kickDialogText?.let { detail ->
        AlertDialog(
            onDismissRequest = { /* 不允许点外部或返回键关闭 */ },
            title = { Text(if (detail.contains("账号已在其他设备登录")) "账号已在其他设备登录" else "登录状态已失效") },
            text = { Text(detail) },
            confirmButton = {
                TextButton(onClick = {
                    kickDialogText = null
                    banner = null
                    com.edushare.core.network.NotificationStreamClientHolder.stop()
                    context.stopService(Intent(context, com.edushare.app.notification.NotificationPushService::class.java))
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob()).launch {
                        authRepository.logout(invalidateServer = false)
                    }
                }) { Text("确定") }
            },
            dismissButton = null,
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false
            )
        )
    }

    // 隐藏入口：2 秒内连续点击"我的"5 次进入接口联通测试模组。
    var profileTapCount by remember { mutableStateOf(0) }
    var lastProfileTapMs by remember { mutableStateOf(0L) }

    if (!isLoggedIn) {
        AuthScreen(onLoginSuccess = { /* 登录态由 Flow 驱动自动切换 */ })
        return
    }

    // 创作菜单（底栏中间「＋」）
    var showCreateSheet by remember { mutableStateOf(false) }

    // 一级页面 + AI对话页显示底部导航；二级功能页（编辑/查看/导入/认证/收藏等）隐藏底栏
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == Routes.HOME || currentRoute == Routes.DISCOVER
            || currentRoute == Routes.PROFILE || currentRoute?.startsWith("ai/chat") == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { /* 通知已有 App 内顶部横幅，不再显示底部小通知条 */ },
        bottomBar = {
            if (showBottomBar) BottomBar(
                navController = navController,
                darkTheme = darkTheme,
                onCreateClick = {
                    // 校园圈 tab 下，「+」直接进入发帖编辑器（复用笔记编辑器，campusMode）
                    if (currentRoute == Routes.DISCOVER
                        && com.edushare.core.navigation.DiscoverTabState.currentTab == 3) {
                        navController.navigate(Routes.noteEditorCampus())
                    } else {
                        showCreateSheet = true
                    }
                },
                onProfileTap = {
                    val now = System.currentTimeMillis()
                    profileTapCount = if (now - lastProfileTapMs <= 2000L) profileTapCount + 1 else 1
                    lastProfileTapMs = now
                    if (profileTapCount >= 5) {
                        profileTapCount = 0
                        lastProfileTapMs = 0L
                        navController.navigate(Routes.DIAGNOSTIC)
                        true
                    } else false
                }
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.DISCOVER,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                slideInHorizontally(initialOffsetX = { it / 8 }, animationSpec = tween(260)) + fadeIn(animationSpec = tween(260))
            },
            exitTransition = {
                slideOutHorizontally(targetOffsetX = { -it / 12 }, animationSpec = tween(220)) + fadeOut(animationSpec = tween(220))
            },
            popEnterTransition = {
                slideInHorizontally(initialOffsetX = { -it / 12 }, animationSpec = tween(220)) + fadeIn(animationSpec = tween(220))
            },
            popExitTransition = {
                slideOutHorizontally(targetOffsetX = { it / 8 }, animationSpec = tween(260)) + fadeOut(animationSpec = tween(260))
            }
        ) {
            composable(Routes.DIAGNOSTIC) { DiagnosticScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.LOGIN) { AuthScreen(onLoginSuccess = {}) }
            composable(Routes.HOME) {
                HomeScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onUnreadCount = { count -> com.edushare.app.notification.LauncherBadgeSync.setBadge(context, count) }
                )
            }
            composable(Routes.COURSES) { CourseScreen(onNavigate = { route -> navController.navigate(route) }) }
            // 课程详情直达：从发现/首页课程卡片点击直接进入，无需先经课程库列表
            composable(Routes.COURSE_DETAIL) { backStackEntry ->
                val courseId = backStackEntry.arguments?.getString("id")?.toLongOrNull()
                CourseScreen(initialCourseId = courseId, onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) })
            }
            composable(Routes.NOTES) { NoteScreen(onNavigate = { route -> navController.navigate(route) }) }
            composable(Routes.LIKED_NOTES) {
                NoteScreen(likedOnly = true, onNavigate = { route -> navController.navigate(route) })
            }
            composable(Routes.DISCOVER) {
                DiscoverScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable(Routes.CAMPUS_CIRCLE) {
                com.edushare.feature.discover.CampusCircleScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.MY_CAMPUS_POSTS) {
                com.edushare.feature.discover.CampusCircleScreen(onBack = { navController.popBackStack() }, mineOnly = true)
            }
            composable(Routes.MY_COURSES) {
                CourseScreen(joinedOnly = true, onNavigate = { route -> navController.navigate(route) })
            }
            composable(Routes.ANALYSIS) { AnalysisScreen(onNavigate = { route -> navController.navigate(route) }) }
            composable(Routes.PROFILE) { ProfileScreen(onNavigate = { route -> navController.navigate(route) }) }
            composable(Routes.SETTINGS) { settingsScreen(
                { navController.popBackStack() },
                { route -> navController.navigate(route) }
            ) }
            composable(Routes.CHANGE_PASSWORD) {
                com.edushare.app.settings.ChangePasswordScreen(
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.OPERATION_LOG) {
                com.edushare.app.settings.OperationLogScreen(
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.ABOUT) {
                com.edushare.app.settings.AboutScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.CERTIFICATION) { CertificationScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.COURSE_IMPORT) { LearningPassScreen(onNavigate = { route -> navController.navigate(route) }) }
            composable(Routes.KNOWLEDGE_SEARCH) { KnowledgeScreen(onNavigate = { route -> navController.navigate(route) }) }
            composable(Routes.FAVORITES) { FavoritesScreen(onNavigate = { route -> navController.navigate(route) }, onBack = { navController.popBackStack() }) }
            composable(Routes.AD_BROWSER) { entry ->
                val adId = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                val adVm: com.edushare.app.AdRouteViewModel = androidx.hilt.navigation.compose.hiltViewModel()
                val adList by adVm.ads.collectAsStateWithLifecycle()
                val ad = adList.firstOrNull { it.id == adId }
                LaunchedEffect(adId, ad) {
                    if (ad != null) adVm.reportClick(adId)
                }
                if (ad != null) {
                    com.edushare.feature.discover.AdBrowserScreen(ad = ad, onBack = { navController.popBackStack() })
                } else {
                    com.edushare.core.ui.components.FullScreenError(message = "广告已下架或加载失败", onRetry = { navController.popBackStack() })
                }
            }
            composable(Routes.NOTIFICATIONS) { NotificationScreen(onBack = { navController.popBackStack() }, onOpenNote = { id -> navController.navigate(Routes.contentViewer("note", id)) }) }
            // Markdown 笔记编辑器
            composable(Routes.NOTE_EDITOR) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getString("noteId")?.toLongOrNull() ?: 0L
                NoteEditorScreen(noteId = noteId, onBack = { navController.popBackStack() })
            }
            // 校园圈发帖编辑器（复用笔记编辑器）
            composable(Routes.NOTE_EDITOR_CAMPUS) {
                NoteEditorScreen(campusMode = true, onBack = { navController.popBackStack() })
            }
            // 校园圈帖子编辑（带 postId 回填）
            composable(Routes.NOTE_EDITOR_CAMPUS_EDIT) { backStackEntry ->
                val postId = backStackEntry.arguments?.getString("postId")?.toLongOrNull() ?: 0L
                NoteEditorScreen(campusMode = true, campusPostId = postId, onBack = { navController.popBackStack() })
            }
            // 文档内嵌预览：查询参数 fileId / name
            composable(Routes.DOC_VIEWER) { backStackEntry ->
                val fileId = backStackEntry.arguments?.getString("fileId")?.toLongOrNull() ?: 0L
                val name = backStackEntry.arguments?.getString("name") ?: "文档"
                DocViewerScreen(fileId = fileId, name = name, onBack = { navController.popBackStack() })
            }
            // 通用内容查看页：查询参数 type(knowledge/note) / id
            composable(Routes.CONTENT_VIEWER) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("type") ?: "knowledge"
                val cid = backStackEntry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                ContentViewerScreen(
                    type = type, id = cid,
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                    initialDarkMode = darkTheme,
                    clipboardRoute = clipboardShareText
                )
            }
            // 他人用户主页：查看其发布的笔记与公开收藏夹
            composable(Routes.USER_HOME) { backStackEntry ->
                val uid = backStackEntry.arguments?.getString("userId")?.toLongOrNull() ?: 0L
                com.edushare.app.userhome.UserHomeScreen(
                    userId = uid,
                    onBack = { navController.popBackStack() },
                    onOpenNote = { noteId -> navController.navigate(Routes.contentViewer("note", noteId)) }
                )
            }
            // AI 学习问答：基于笔记/课程上下文的对话式问答
            composable(Routes.AI_CHAT) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("contextType") ?: "PERSONAL"
                val ctxId = backStackEntry.arguments?.getString("contextId")?.toLongOrNull() ?: 0L
                com.edushare.feature.analysis.ChatScreen(
                    contextType = type,
                    contextId = ctxId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        val activeBanner = banner
        if (activeBanner != null) {
            NotificationBanner(
                visible = true,
                title = activeBanner.first,
                content = activeBanner.second,
                onClick = { navController.navigate(Routes.NOTIFICATIONS) },
                onDismiss = { banner = null }
            )
        }
        }
    }

    // 创作菜单：写笔记 / 添加课程 / 学习分析
    if (showCreateSheet) {
        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("创作", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                CreateAction(Icons.Default.EditNote, "写笔记", "Markdown 编辑，支持图片与附件") {
                    showCreateSheet = false
                    navController.navigate(Routes.noteEditor())
                }
                CreateAction(Icons.Default.School, "添加课程", "手动创建或学习通导入课程") {
                    showCreateSheet = false
                    navController.navigate(Routes.COURSE_IMPORT)
                }
                CreateAction(Icons.Default.InsertChart, "学习分析", "查看个人与课程学习报告") {
                    showCreateSheet = false
                    navController.navigate(Routes.ANALYSIS)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** 创作菜单单项 */
@Composable
private fun CreateAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .expressiveClickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = Squircle, color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(44.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 底部导航项图标映射。 */
private fun tabIcon(tab: BottomTab): ImageVector = when (tab) {
    BottomTab.DISCOVER -> TablerIcons.Compass
    BottomTab.CREATE -> TablerIcons.Plus
    BottomTab.AI_CHAT -> Icons.Default.AutoAwesome
    BottomTab.PROFILE -> TablerIcons.User
}

/**
 * 自定义底部导航：
 * 左=独立 AI 星光圆钮（浅粉底+呼吸动画）；右=悬浮胶囊 首页 | 发现 | ＋创作 | 我的。
 */
@Composable
private fun BottomBar(
    navController: NavHostController,
    onCreateClick: () -> Unit,
    onProfileTap: () -> Boolean,
    darkTheme: Boolean = false
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val aiSelected = currentDestination?.hierarchy?.any { it.route?.startsWith("ai/chat") == true } == true

    // AI 星光呼吸动画（轻微 1.0→1.04，2.6s 周期）
    var aiPulse by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1300)
            aiPulse = !aiPulse
        }
    }
    val breathScale by animateFloatAsState(
        targetValue = if (aiPulse) 1.04f else 1f,
        animationSpec = tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "aiBreath"
    )

    // 根容器绘制主题背景色：深色模式下胶囊外区域不再露出白色 windowBackground
    Box(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // AI 独立圆钮：浅粉底 + 轻阴影 + 呼吸动画
            Surface(
                shape = CircleShape,
                color = if (aiSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 3.dp,
                modifier = Modifier.size(52.dp)
                    .graphicsLayer { scaleX = breathScale; scaleY = breathScale }
                    .expressiveClickable {
                        navController.navigate(Routes.aiChat("PERSONAL", 0L)) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.AutoAwesome, "问AI",
                        tint = if (aiSelected) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // 导航胶囊：浅色白色半透明 / 深色 surface 半透明 + 32dp 圆角 + 轻阴影
            Surface(
                color = if (darkTheme) MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        else Color.White.copy(alpha = 0.88f),
                shape = RoundedCornerShape(32.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.weight(1f).height(60.dp)
            ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(BottomTab.DISCOVER, BottomTab.CREATE, BottomTab.PROFILE).forEach { tab ->
                    if (tab == BottomTab.CREATE) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .expressiveClickable { onCreateClick() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(TablerIcons.Plus, "创作", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                    } else {
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        Column(
                            Modifier.weight(1f).fillMaxHeight(0.74f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .expressiveClickable {
                                    val handled = if (tab == BottomTab.PROFILE) onProfileTap() else false
                                    if (!handled) {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.1f else 1f,
                                animationSpec = spring(dampingRatio = 0.45f, stiffness = 380f),
                                label = "tabIconScale"
                            )
                            Icon(
                                tabIcon(tab), contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
}
