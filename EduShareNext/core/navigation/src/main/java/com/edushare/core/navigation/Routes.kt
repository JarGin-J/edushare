package com.edushare.core.navigation

import android.net.Uri

/** 全应用路由常量，集中管理避免字符串散落。 */
object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val HOME = "home"
    const val COURSES = "courses"
    const val DISCOVER = "discover"
    const val ANALYSIS = "analysis"
    const val PROFILE = "profile"
    /** 设置与账号页：显示模式 + 退出登录 */
    const val SETTINGS = "settings"
    /** 关于 APP 页 */
    const val ABOUT = "about"
    /** 修改密码页 */
    const val CHANGE_PASSWORD = "change/password"
    /** 本人操作记录页 */
    const val OPERATION_LOG = "operation/log"
    const val COURSE_IMPORT = "course/import"
    const val COURSE_DETAIL = "course/{id}"
    const val NOTES = "notes"
    /** 我点赞过的笔记列表 */
    const val LIKED_NOTES = "notes/liked"
    const val NOTE_DETAIL = "note/{id}"
    const val NOTE_UPLOAD = "note/upload"
    const val KNOWLEDGE_SEARCH = "knowledge/search"
    const val DIAGNOSTIC = "diagnostic"
    // 新增：Markdown 笔记编辑器（新建传 noteId=0）、文档内嵌预览
    const val NOTE_EDITOR = "note/editor/{noteId}"
    const val DOC_VIEWER = "doc/viewer?fileId={fileId}&name={name}"
    const val FAVORITES = "favorites"
    // 学校认证：学信网学籍报告 OCR 识别 → 提交 → 管理员审核
    const val CERTIFICATION = "certification"
    // 通用内容查看页：type=knowledge/note，id=内容ID（全屏 Markdown 阅读器）
    const val CONTENT_VIEWER = "content/viewer?type={type}&id={id}"
    // 站内消息中心：插眼笔记有新评论的未读提醒
    const val NOTIFICATIONS = "notifications"
    // 用户主页：查看他人发布的公开笔记与公开收藏夹
    const val USER_HOME = "user/{userId}"

    /** AI 学习问答：contextType=NOTE/KNOWLEDGE/COURSE/PERSONAL */
    const val AI_CHAT = "ai/chat/{contextType}/{contextId}"

    /** 校园圈（校园贴吧，仅认证用户发帖） */
    const val CAMPUS_CIRCLE = "campus/circle"
    /** 我发布的校园圈帖子 */
    const val MY_CAMPUS_POSTS = "campus/mine"
    /** 我已加入的课程 */
    const val MY_COURSES = "courses/joined"

    // 校园圈发帖编辑器（复用笔记编辑器，campusMode=true）；编辑时带 postId
    const val NOTE_EDITOR_CAMPUS = "note/campus/editor"
    const val NOTE_EDITOR_CAMPUS_EDIT = "note/campus/editor?postId={postId}"

    fun noteEditor(noteId: Long = 0L) = "note/editor/$noteId"
    fun noteEditorCampus(postId: Long? = null) =
        if (postId == null) "note/campus/editor" else "note/campus/editor?postId=$postId"
    fun docViewer(fileId: Long, name: String) =
        "doc/viewer?fileId=$fileId&name=${Uri.encode(name)}"
    fun contentViewer(type: String, id: Long) = "content/viewer?type=$type&id=$id"
    fun userHome(userId: Long) = "user/$userId"
    fun aiChat(contextType: String, contextId: Long) = "ai/chat/$contextType/$contextId"
    fun courseDetail(id: Long) = "course/$id"
    fun noteDetail(id: Long) = "note/$id"
    /** 剪贴板分享链接直达：type=NOTE/CAMPUS_POST，id=内容ID */
    const val SHARE_DEEPLINK = "share/deeplink?type={type}&id={id}"
    fun shareDeeplink(type: String, id: Long) = "share/deeplink?type=$type&id=$id"

    /** 全屏广告浏览器：id 为广告ID，参数由 MainActivity 查询仓库取得 */
    const val AD_BROWSER = "ad/browser/{id}"
    fun adBrowser(id: Long) = "ad/browser/$id"
}

/**
 * 底部导航项：发现 | ＋创作 | 我的（胶囊内）+ AI（独立圆钮）。
 * AI_CHAT 用伪路由标识，实际点击时导航到 aiChat("PERSONAL", 0)。
 * CREATE 不是真实路由，点击弹出创作菜单。
 */
enum class BottomTab(val route: String, val label: String) {
    DISCOVER(Routes.DISCOVER, "发现"),
    CREATE("create", "创作"),
    PROFILE(Routes.PROFILE, "我的"),
    AI_CHAT("ai_chat", "问AI")
}
