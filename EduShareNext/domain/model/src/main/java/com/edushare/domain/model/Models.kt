package com.edushare.domain.model

/** 领域模型：与 UI 层直接交互的纯数据类，独立于网络 DTO 与数据库实体。 */

data class User(
    val id: Long, val username: String, val nickname: String? = null,
    val avatar: String? = null, val bio: String? = null,
    val schoolId: Long? = null,
    val role: String? = null, val certStatus: String? = null, val certSchoolName: String? = null
)

data class Course(
    val id: Long, val name: String, val semester: String? = null,
    val teacher: String? = null, val classCode: String? = null, val status: Int = 1,
    val joined: Boolean = false, val coverUrl: String? = null
)

// ---- 上传结果 ----
data class UploadedFile(
    val id: Long, val objectKey: String, val url: String,
    val originalName: String? = null, val contentType: String? = null,
    val fileSize: Long = 0, val backend: String? = null
)

// ---- 学校认证 ----
data class SchoolCandidate(val id: Long, val schoolName: String, val schoolCode: String? = null)
data class CertPreview(
    val realName: String? = null, val schoolNameRaw: String? = null,
    val matchedSchoolId: Long? = null, val matchedSchoolName: String? = null,
    val matchStatus: String? = null, val candidates: List<SchoolCandidate> = emptyList(),
    val ocrText: String? = null,
    val aiVerification: String? = null, val newSchoolId: Long? = null,
    val newSchoolName: String? = null, val needManualReview: Boolean = false,
    val reportPageCheck: String? = null
)
data class CertStatus(
    val userId: Long? = null, val username: String? = null,
    val certStatus: String? = null, val certRealName: String? = null,
    val certSchoolId: Long? = null, val certSchoolName: String? = null,
    val certReason: String? = null,
    val certReportImageUrl: String? = null
)

data class Chapter(
    val id: Long, val offeringId: Long, val name: String, val sortOrder: Int = 0
)

data class Note(
    val id: Long, val offeringId: Long? = null, val title: String, val content: String? = null,
    val visibility: String = "PRIVATE", val version: Int = 1,
    val auditStatus: String? = null, val knowledgeStatus: String? = null,
    val userId: Long = 0, val topics: List<String> = emptyList(),
    val liked: Boolean = false, val likeCount: Long = 0,
    val authorAvatar: String? = null, val authorNickname: String? = null,
    val scopeType: String = "COURSE", val courseId: Long? = null
)

/** 笔记评论 */
data class Comment(
    val id: Long, val noteId: Long, val userId: Long, val content: String,
    val parentId: Long? = null, val imageUrl: String? = null, val createdAt: String? = null,
    val authorNickname: String? = null, val authorAvatar: String? = null
)

/** 社交用户（搜索/关注列表） */
data class SocialUser(
    val id: Long, val username: String, val nickname: String? = null,
    val avatar: String? = null, val bio: String? = null, val certStatus: String? = null,
    val schoolId: Long? = null
) {
    /** 展示名：优先昵称，其次用户名 */
    val displayName: String get() = nickname?.takeIf { it.isNotBlank() } ?: username
}

/** 笔记收藏与掌握状态：masteredStatus ∈ NONE / MASTERED / UNMASTERED */
data class FavoriteStatus(
    val favorite: Boolean = false, val masteredStatus: String = "NONE"
)

/** 站内消息：type=COMMENT 插眼笔记有新评论 / PUBLISH 关注用户发布新笔记 */
data class AppNotification(
    val id: Long, val noteId: Long? = null, val noteTitle: String? = null,
    val actorId: Long? = null, val actorName: String? = null,
    val commentContent: String? = null, val type: String = "COMMENT",
    val read: Boolean = false, val createdAt: String? = null
)

/** 从学习通导入的一门课程（六字段均可空，允许页面数据缺失）。 */
data class ImportedCourse(
    val courseName: String, val teacherName: String? = null,
    val schoolName: String? = null, val semester: String? = null,
    val courseCode: String? = null, val classCode: String? = null
)

/** 课程匹配候选：matchType 为 UNIQUE / AMBIGUOUS / NONE / ARCHIVED。 */
data class CourseMatch(
    val offeringId: Long? = null, val courseName: String? = null,
    val teacherName: String? = null, val schoolName: String? = null,
    val semester: String? = null, val classCode: String? = null,
    val matchType: String? = null
)

/** 导入结果：后端按新增/已有/更新/无法匹配/已归档五类归集。 */
data class ImportResult(
    val added: List<CourseMatch> = emptyList(), val existing: List<CourseMatch> = emptyList(),
    val updated: List<CourseMatch> = emptyList(), val unmatched: List<CourseMatch> = emptyList(),
    val archived: List<CourseMatch> = emptyList(), val taskId: Long? = null
)

data class KnowledgePoint(val id: Long, val name: String, val coverage: Int? = null)

/** 知识库条目（合规入库、长期保存的内容） */
data class KnowledgeItem(
    val id: Long, val title: String, val content: String? = null,
    val courseId: Long? = null, val courseName: String? = null,
    val knowledgePointId: Long? = null, val sourceFileId: Long? = null,
    val version: Int = 1,
    val pinGlobal: Boolean = false, val pinCourse: Boolean = false
)

/** 收藏夹（合集）：PRIVATE 私有 / PUBLIC 公共共享 / SHARED 指定用户共享 */
data class Favorite(
    val id: Long, val name: String, val description: String? = null, val sortOrder: Int = 0,
    val visibility: String = "PRIVATE", val userId: Long = 0,
    /** 当前用户权限：OWNER 创建者 / EDIT 可编辑 / VIEW 仅查看 */
    val myPermission: String = "OWNER",
    /** 是否默认收藏夹：1 是（不可删除/改名） 0 否 */
    val isDefault: Int = 0
)

/** 收藏夹共享候选用户（用于指定用户共享） */
data class FavoriteCandidate(
    val id: Long, val username: String, val nickname: String? = null
)

/** 收藏夹条目：KNOWLEDGE 知识内容 / FILE 外部文件，含收藏夹内置顶 */
data class FavoriteItem(
    val id: Long, val favoriteId: Long, val itemType: String,
    val itemId: Long, val title: String? = null,
    val pinned: Boolean = false, val sortOrder: Int = 0
)

/** 个人/群体分析报告模型，附免责声明 */
data class LearningReport(
    val summary: String? = null, val knowledgePoints: List<KnowledgePoint> = emptyList(),
    val weakPoints: List<String> = emptyList(), val suggestions: List<String> = emptyList(),
    val participantCount: Int? = null, val insufficientSample: Boolean = false,
    val totalNotes: Int = 0,
    /** 笔记分析评分（完整度/准确性/逻辑，0-100），仅笔记分析有值 */
    val completeness: Int? = null, val accuracy: Int? = null, val logic: Int? = null,
    /** 掌握三态统计（个人报告） */
    val masteredCount: Int = 0, val unmasteredCount: Int = 0, val unstudiedCount: Int = 0,
    /** 教学反馈人数（课程群体报告） */
    val feedbackCount: Int = 0,
    /** 知识覆盖率/趋势（个人报告）/知识点分布（课程报告） */
    val knowledgeCoverage: Map<String, Int> = emptyMap(),
    val knowledgeDistribution: Map<String, Int> = emptyMap(),
    val trend: List<String> = emptyList(),
    /** 笔记浏览次数（个人报告，客观行为计数） */
    val viewCount: Int = 0,
    /** 分析增强：评分均值(0-100)/有效分析篇数/近8周趋势 */
    val avgCompleteness: Double? = null, val avgAccuracy: Double? = null, val avgLogic: Double? = null,
    val analyzedCount: Int = 0,
    val noteCount: Int = 0,
    val behaviorTrend: List<StatPoint> = emptyList(),
    val noteTrend: List<StatPoint> = emptyList(),
    val disclaimer: String = "本报告基于笔记内容生成，属于辅助分析，不代表真实考试成绩或确定的知识掌握程度。"
)

/** 统计趋势点：label 为周标签（MM-dd），value 为计数 */
data class StatPoint(val label: String, val value: Int)

/** 按需生成的 AI 学习诊断 */
data class AiDiagnosis(
    val diagnosis: String = "", val advice: String = "",
    val modelName: String? = null, val cached: Boolean = false
)

/** AI 学习问答会话（阶段七） */
data class ChatSession(
    val id: Long, val contextType: String = "PERSONAL", val contextId: Long = 0,
    val title: String = "", val updatedAt: String? = null
)

/** AI 学习问答消息 */
data class ChatMessage(
    val id: Long = 0, val role: String = "USER", val content: String = "", val createdAt: String? = null
)

/** 校园圈帖子 */
data class CampusPost(
    val id: Long, val userId: Long = 0, val schoolId: Long = 0,
    val title: String? = null, val content: String = "", val imageUrls: List<String> = emptyList(),
    val visibility: String = "SCHOOL", val likeCount: Int = 0, val commentCount: Int = 0,
    val createdAt: String? = null, val authorNickname: String? = null, val authorAvatar: String? = null,
    val isLiked: Boolean = false
)

/** 校园圈分页 */
data class CampusPostPage(
    val records: List<CampusPost> = emptyList(), val total: Int = 0, val page: Int = 1, val size: Int = 20
)

/** 个人统计（后端真实计数） */
data class PersonalStats(
    val noteCount: Int = 0, val favoriteCount: Int = 0, val courseCount: Int = 0,
    val campusPostCount: Int = 0, val likeCount: Int = 0
)
data class AiContentRecord(
    val scene: String = "", val title: String? = null,
    val contentSummary: String? = null, val modelName: String? = null, val createdAt: String? = null
)
data class AiContentSummary(
    val counts: Map<String, Int> = emptyMap(),
    val recent: List<AiContentRecord> = emptyList(),
    val total: Int = 0
)

/** 用户操作记录 */
data class OperationLog(
    val id: Long = 0, val module: String = "", val operation: String = "",
    val success: Boolean = true, val ip: String? = null,
    val detail: String? = null, val createdAt: String? = null
)
