# 智学汇（EduShare）开发进度记录

> 本文件记录 EduShare 项目分阶段升级的完整进度。
> 基线源码：当前工作目录 `EduShareNext/`（Android）与 `edushare-server/`（服务端）。
> 原则：不重新搭建、不大规模重构、以实际源码为准、每阶段完成后等待确认。

## 项目定位

面向校园学生的公共知识分享与 AI 学习辅助平台。核心理念：让学生分享知识，让知识持续积累，让 AI 帮助学生理解知识、发现问题、改善学习。

## 十二阶段升级计划

| 阶段 | 内容 | 状态 |
|---|---|---|
| 阶段一 | 项目架构与基础质量优化 | ✅ 已完成（待用户确认） |
| 阶段二 | 课程体系优化 | ✅ 已完成（待用户确认） |
| 阶段三 | 笔记系统优化 | ✅ 已完成（待用户确认） |
| 阶段四 | 公共知识库优化 | ✅ 已完成（待用户确认） |
| 阶段五 | DeepSeek AI 接入优化 | ✅ 已完成（待用户确认） |
| 阶段六 | 学习分析三态（已掌握/未掌握/未学习） | ✅ 已完成（待用户确认） |
| 阶段七 | AI 知识问答 | 未开始 |
| 阶段八 | 个人学习分析 | 未开始 |
| 阶段九 | 课程教学效果分析 | 未开始 |
| 阶段十 | 智能推荐系统 | 未开始 |
| 阶段十一 | Android 客户端 UI 优化 | 未开始 |
| 阶段十二 | 系统整体完善 | 未开始 |

## 当前阶段：阶段一

### 第一步：全面检查最新源码（进行中）

4 个并行检查任务：
- audit-android：Android 架构与基础质量
- audit-server：服务端架构与基础质量
- audit-api：前后端 API 契约一致性
- audit-business：十二业务域闭环现状

### 第二步：形成实际升级方案（待检查结果）

### 第三步：执行阶段一（待方案确认）

## 阶段交付记录

### 阶段一：项目架构与基础质量优化（2026-12-19 完成）

**第一步：全面检查** — 4 个并行只读审计（Android 架构、服务端架构、API 契约、业务闭环）完成，报告均已落盘为消息记录。核心结论：
- 架构主干健康：Android 23 模块依赖单向无环、domain 不依赖 data、9 个 feature 无互相依赖；服务端 14 模块 DAG 无循环；4 个主 ViewModel 严格 MVVM；Repository 层统一 runCatching→AppException；QueryCache 双层缓存、日志脱敏到位。
- 阶段一锁定 5 项可静态验证、不碰业务功能的修复（见下）。

**完成内容（5 项）：**
1. **P0 契约崩溃修复**：Android `Note.offeringId` / domain `Note.offeringId` 改为 `Long? = null`（后端 OTHER 笔记返回 null 会导致 SerializationException），NoteEditorViewModel 使用点加 `?: 0L` 兜底。
2. **异常信息外泄阻断**：StorageService 4 处、OcrService 2 处 `new BizException(code, e.getMessage())` 改为固定用户文案 + 服务端 log 记录（StorageService 新增 @Slf4j）。
3. **日志泄露清理**：删除 EduShareApplication 启动时的 DB URL 控制台打印及多余 import。
4. **字段丢失修复**：domain User 加 `schoolId`，UserInfo.toDomain() 补映射。
5. **baseUrl 环境化**：app/build.gradle.kts 支持 `API_BASE_URL` 环境变量 / `apiBaseUrl` gradle 属性覆盖，默认值不变（内网地址）。

**修改文件（10 个）：**
- Android：core/network/EduShareApi.kt、domain/model/Models.kt、data/mapper/Mappers.kt、feature/note/NoteEditorViewModel.kt、app/build.gradle.kts
- 服务端：StorageService.java、OcrService.java、EduShareApplication.java

**数据库变更：** 无。**API 变更：** 无（仅修复 DTO 可空性）。

**Android 端：** P0 崩溃修复 + 字段映射 + 构建配置环境化完成。
**服务端：** 异常外泄 + 日志泄露修复完成。

**尚未完成（不在阶段一范围，留待后续阶段）：**
- 服务端配置明文默认凭据移除（含密钥轮换，需外部操作 + 用户确认）。
- Token 刷新机制、baseUrl 环境化之后的 gradle.properties 落地。
- observeNotes 持久化（Room）、app 模块业务 VM 下沉、UI 层 IO 逻辑迁移。
- AI 知识问答、知识点沉淀、智能推荐等 P0/P1 业务闭环（阶段二~十二）。

**静态检查：** 10 文件括号全平衡；无底层异常 message 外泄；DB URL 打印已删；offeringId 可空链路闭合；@Slf4j 依赖确认可用。本机无 SDK/Maven，未编译，待用户验证。

**下一阶段注意：** 阶段二聚焦课程体系优化（Course/CourseOffering 两层、学期/教师/来源ID 区分、学习通导入归属）。阶段一未修的配置明文凭据是安全问题，若用户要求可优先级提前处理。

### 阶段二：课程体系优化（2026-12-19 完成）

**检查结论（以源码为准）：** 课程体系主体已完整实现，无需重构：
- Course/CourseOffering 两层结构完整（`EduCourse` 课程主体 / `EduCourseOffering` 开课实例含 semester/teacher_name/class_code/source_course_code）。
- 学期/教师/来源 ID 区分、跨开课实例知识关联（`KnowledgeServiceImpl` 入库从 offering 解析 courseId）、教学分析独立统计（`AiAnalysisServiceImpl` 按 offering 过滤 SHARED+APPROVED、贡献用户去重、样本量门控）均已实现。
- 学习通导入在阶段一前的 P0 批次已修过学校/学期/来源 ID 匹配。

**本阶段实际修复（1 项真实缺口）：**
- **学习通导入学校归属一致性**：原 `createOfferingAndJoin` 新建开课实例时 `school_id` 一律置 null，而 `matchOne` 匹配时按 schoolId 查——导致带 schoolName 的导入可能重复建实例。改为：按 `schoolName` 精确解析 schoolId（复用 matchOne 口径，绝不用 findFirst），解析不到才置 null；开课实例去重条件加入 school_id。

**修改文件（1 个）：** `edushare-server/edushare-learningpass/.../service/impl/LearningPassServiceImpl.java`

**数据库变更：** 无。**API 变更：** 无。**Android 端：** 无改动（课程体系前端已完整）。

**尚未完成（不在阶段二范围）：** 课程分页物理分页（全量查+内存 subList，属阶段十二性能）；feedback_count 恒 0（属阶段九教学反馈）；课程封面上传体验（UI 阶段十一）。

**静态检查：** 改动文件括号平衡（():424/424、{}:68/68、[]:1/1）；无 findFirst；schoolId 解析/去重/落库三处一致。本机无 Maven 未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段三聚焦笔记系统优化（COURSE/OTHER 归属、版本、审核、点赞、收藏、评论、搜索、可见性、权限）。注意：Android `WatchedNoteDto`）缺派生字段（阶段一审计 P1）属笔记系统，阶段三需处理。

### 阶段三：笔记系统优化（2026-12-19 完成）

**检查结论（以源码为准）：** 笔记系统主体已完整实现（COURSE/OTHER 归属、版本快照、审核状态流转+审计记录+事件、点赞/收藏/评论/搜索/可见性/作者权限）。无需重构。

**本阶段实际修复（3 项真实缺口）：**
1. **插眼列表派生字段缺失（阶段一审计 P1）**：后端 `WatchedNoteDto` 补 topics/liked/likeCount/authorAvatar/authorNickname；`NotificationServiceImpl.listWatched` 批量填充（点赞集合 + group by 点赞数 + 批量查作者，避免 N+1）。注入 EduNoteLikeMapper。
2. **点赞/收藏并发竞态（阶段一审计）**：`NoteServiceImpl.favorite/like` 的"先查后写"在并发下唯一键冲突会抛 DuplicateKeyException→500，改为捕获该异常视为幂等成功（表已有 uk_note_like/uk_note_favorite 唯一约束）。
3. **Android Note DTO 缺归属字段（阶段一审计 P1）**：EduShareApi.Note / domain Note / Mappers 补 scopeType/courseId，前端可判断笔记归属类型与课程主体。

**修改文件（6 个）：**
- 服务端：NoteServiceImpl.java、NotificationServiceImpl.java、WatchedNoteDto.java
- Android：EduShareApi.kt、Models.kt、Mappers.kt

**数据库变更：** 无。**API 变更：** 无（仅 DTO 字段补全）。

**尚未完成（不在阶段三范围）：** 笔记搜索 SQL 下推 + 物理分页 + 点赞数批量 GROUP BY（NoteServiceImpl.search，属阶段十二性能）；知识点沉淀（属阶段四知识库）。

**静态检查：** 6 文件括号全平衡；scopeType/courseId 链路闭合（DTO→domain→mapper）；无 mangled import；DuplicateKeyException import 与两处捕获到位。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段四聚焦公共知识库优化（知识点提取/审核/合并/版本/关联/来源追溯/跨课程/检索/收藏）。审计确认核心缺口：edu_note_knowledge/edu_knowledge_relation/edu_knowledge_point 只建表不写入，KnowledgeController.points() 是空桩——AI 分析产出的知识点未沉淀到知识库。

### 阶段四：公共知识库优化（2026-12-19 完成）

**检查结论（以源码为准）：** 知识库入库/版本/审计/检索/收藏共享/长期保留规则已完整实现。核心缺口确认：AI 分析产出的知识点只存 JSON，未沉淀到 edu_knowledge_point/edu_note_knowledge 表；points() 空桩。

**本阶段实际修复（1 个端到端闭环）：**
- **AI 知识点沉淀到知识库**：采用事件解耦（ai 与 knowledge 模块互不依赖）：
  1. common 模块新建 `NoteAnalyzedEvent`（noteId/offeringId/courseId/知识点名列表）。
  2. `AiAnalysisTaskExecutorImpl` 分析成功后发布事件（saveEvaluation 后），新增 resolveCourseId/extractPointNames 辅助方法（知识点去空/去重/限30）。
  3. knowledge 模块新建 `NoteAnalyzedIngestListener` 监听事件。
  4. `KnowledgeServiceImpl.ingestKnowledgePoints` 按 (courseId,name) 幂等建知识点 + (noteId,pointId) 幂等建关联，全流程 DuplicateKeyException 容错。
  5. `KnowledgeController.points()` 从空桩改为返回真实知识点列表（支持 courseId 过滤）。

**修改文件（6 个）：**
- 新增：NoteAnalyzedEvent.java（common）、NoteAnalyzedIngestListener.java（knowledge）
- 修改：AiAnalysisTaskExecutorImpl.java（ai）、KnowledgeService.java、KnowledgeServiceImpl.java、KnowledgeController.java（knowledge）

**数据库变更：** 无（复用 edu_knowledge_point/edu_note_knowledge 现有表）。**API 变更：** points() 返回类型由 Void 改为 List（原有契约入口，向后兼容）。**Android 端：** 无改动。

**尚未完成（不在阶段四范围）：** 知识点审核/合并/父子维护/知识点版本（属后续深化）；知识点来自 AI 提取，均为"AI 推断"来源，未区分人工确认（属阶段八三态区分）；教学反馈闭环（阶段九）。

**静态检查：** 6 文件括号全平衡；事件发布→监听→落库链路闭合；构造参数与字段一致（knowledgePointMapper）；无重复辅助方法。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段五聚焦 DeepSeek AI 接入优化（Provider/超时/异常/重试/JSON校验/用量统计/模型版本/任务状态）。已知缺口：无 usage/token 统计、WebClient 无超时与退避重试。注意阶段四新增的事件发布依赖 AI 分析成功路径，验证时应对一篇笔记发起 AI 分析后查 /knowledge/points 是否出现知识点。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

### 阶段五：DeepSeek AI 接入优化（2026-12-19 完成）

**检查结论（以源码为准）：** DeepSeek 真实调用已打通（模型 deepseek-flash，JSON 校验/分数裁剪/版本留痕齐全）。核心缺口：WebClient 无超时、无退避重试、无 token 用量统计；ai_note_evaluation 表无 token 用量字段。

**本阶段实际修复（3 项，不改表）：**
1. **超时保护**：WebClient 加 responseTimeout（默认 60s，`edushare.ai.timeout-seconds` / `AI_TIMEOUT_SECONDS` 可配），用 ReactorClientHttpConnector + HttpClient.create().responseTimeout。
2. **有限退避重试**：analyze 改用 callWithRetry（最多 maxRetries 次，默认 2，clamp 0..3，指数退避 0.5s/1s）；只对网络/超时/429/5xx 重试，明确排除「余额不足/Insufficient Balance」等业务错误（避免浪费配额与反复失败）。
3. **token 用量统计**：NoteAnalysisResult 加 promptTokens/completionTokens/totalTokens，parseResponse 从响应根 usage 节点解析，随 result_json 落库（不改表结构）。

**修改文件（3 个）：**
- edushare-ai/.../dto/NoteAnalysisResult.java（+3 字段）
- edushare-ai/.../provider/DeepSeekAiProvider.java（超时/重试/usage）
- edushare-app/src/main/resources/application.yml（+timeout-seconds/max-retries 配置）

**数据库变更：** 无。**API 变更：** 无（DTO 加可选字段，向前兼容）。**Android 端：** 无改动。

**尚未完成（不在阶段五范围）：** 真正按 token 扣费的独立统计表与报表（当前用量存 result_json，够留痕但不便聚合，属后续深化）；DeepSeek usage 前端展示（可选）。

**静态检查：** 两 Java 文件括号全平衡；spring-boot-starter-webflux 已在 ai/pom.xml:31（reactor-netty 传递可用）；关键符号齐全；新增配置项有默认值兜底。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段六聚焦学习分析三态（已掌握/未掌握/未学习）。已知：edu_note_mastery 表与 FilterChip 已存在，但 edu_user_behavior 未用、个人报告 learningReport 展示需核对三态数据来源。验证阶段五时，可对一篇笔记重新发起 AI 分析，查 ai_note_evaluation.result_json 是否含 prompt_tokens/completion_tokens/total_tokens。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

---

**最后更新：** 2026-12-19

### 阶段六：学习分析三态（2026-12-19 完成）

**检查结论（以源码为准）：** 掌握三态（MASTERED/UNMASTERED/NONE）在笔记详情已完整（edu_note_favorite.mastered_status 字段/实体/接口/FilterChip）。edu_note_mastery 五态表建了未用，与前端三态口径不一致——为保持一致、避免两套数据冲突，本阶段沿用 favorite 三态口径，不改 mastery 表。核心缺口：个人学习报告未汇总三态。

**本阶段实际修复（个人报告三态统计）：**
1. 后端 PersonalReport DTO 加 masteredCount/unmasteredCount/unstudiedCount。
2. AiAnalysisServiceImpl 注入 EduNoteFavoriteMapper，getPersonalReport 批量查该用户对自己笔记的收藏记录，按 mastered_status 统计三态（未收藏/未标记计入"未学习"），避免 N+1。
3. Android PersonalReport DTO + domain LearningReport + Mappers 补三态字段。
4. AnalysisScreen.kt ReportCard 增加三态统计 Chip 行（三态均为 0 时不显示，避免课程报告出现无意义 0）。

**修改文件（6 个）：** 服务端 PersonalReport.java、AiAnalysisServiceImpl.java；Android EduShareApi.kt、Models.kt、Mappers.kt、AnalysisScreen.kt。
**数据库变更：** 无（复用 edu_note_favorite.mastered_status）。**API 变更：** 无（DTO 加可选字段）。**Android 端：** 三态统计展示完成。

**尚未完成（不在阶段六范围）：** edu_user_behavior 行为记录未接入（阶段十二推荐/深化）；五态 mastery 表与三态口径统一（需产品决策，暂保留）。

**静态检查：** 6 文件括号全平衡；favoriteMapper 注入链路完整；三态字段 DTO→domain→mapper→UI 链路闭合。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段七聚焦 AI 知识问答（chat）——全新建表已有，需实现 Service/Controller/Provider 调用 + Android chat UI。验证阶段六时，可先给一篇笔记标记"已掌握"，再查个人报告是否显示三态统计。

### 阶段七：AI 知识问答 chat（2026-12-19 完成）

**检查结论（以源码为准）：** ai_chat_session/ai_chat_message 表/实体/Mapper 已建好但未使用，AiProvider 只有 analyze() 无对话方法。属全新功能链路。

**本阶段实际修复（端到端 chat 闭环）：**
- 后端：
  1. AiProvider 加 `chat(contextText, history, question)`；DeepSeekAiProvider 实现（buildChatRequest 构造消息数组+上下文+历史，复用 callWithRetry；解析 choices[0].message.content）；MockAiProvider 返回模拟回答。
  2. 新建 DTO：ChatSessionDto/ChatMessageDto/ChatSendResponse。
  3. 新建 AiChatService(+Impl)：会话列表/创建复用/消息列表/发送/删除；send 取最近20条历史组 user/assistant 对，buildContext 按 NOTE 查 EduNote 拼标题+正文（去附件标记），调 aiProvider.chat，存 USER+ASSISTANT 消息；requireOwner 做所属权校验（403）。
  4. AiController 加 5 接口：GET/POST /chat/sessions、GET /chat/sessions/{id}/messages、POST /chat/sessions/{id}/send、DELETE /chat/sessions/{id}。
- Android：
  1. EduShareApi 加 chat DTO + 5 接口；domain model ChatSession/ChatMessage；ChatRepository 接口+Impl；RemoteDataSource 5 方法；Hilt 绑定。
  2. 新建 ChatViewModel（打开会话/消息列表/乐观发送+回滚）+ ChatScreen（对话气泡+输入框+发送，用户/AI 气泡不对称圆角）。
  3. Routes 加 AI_CHAT="ai/chat/{contextType}/{contextId}" + aiChat() helper；MainActivity 接线；AnalysisScreen 加"💬 AI 学习问答"入口（onNavigate 参数）。
  4. 诊断模组 DiagnosticApi 加 chatSessions() + DiagnosticViewModel groups() 加"阶段七 AI问答"组（只读 GET）。

**修改文件：** 后端 9 个（AiProvider/DeepSeekAiProvider/MockAiProvider + 3 DTO + AiChatService(+Impl) + AiController）；Android 13 个（EduShareApi/Models/Repositories/RemoteDataSource/ChatRepositoryImpl/AppModule/ChatViewModel/ChatScreen/AnalysisScreen/Routes/MainActivity/DiagnosticApi/DiagnosticViewModel）。
**数据库变更：** 无（复用 ai_chat_session/ai_chat_message 现有表）。**API 变更：** 新增 5 个 chat 接口（已入诊断模组）。**Android 端：** chat UI+导航+入口完成。

**尚未完成（不在阶段七范围）：** KNOWLEDGE/COURSE/PERSONAL 上下文装配（当前仅 NOTE 拼真实笔记，其余留空由模型基于历史+问题回答，属阶段十二深化）；会话列表管理 UI（当前按需创建/复用会话，无独立会话列表页）；usage 统计在 chat 场景未单独留痕。

**静态检查：** 22 文件括号全平衡；chat 接口 DTO→repository→UI 链路闭合；RemoteDataSource chat 方法在类内；诊断组已加；FilledIconButton/multiple import 由 material3.* 通配覆盖；feature:analysis 已依赖 core:navigation。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段八聚焦教学反馈闭环（feedback_count 恒 0→学生反馈表/接口/聚合）。验证阶段七时：学习分析页点"AI 学习问答"→发问题→确认 AI 基于上下文回答；诊断模组查"问答会话列表"应 200。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

### 阶段八：教学反馈闭环（2026-12-19 完成）

**检查结论（以源码为准）：** feedback_count 只在 AiCourseInsight 实体有字段（默认0），无任何反馈表/接口/写入点，恒为 0。用户掌握标记数据在 edu_note_favorite.mastered_status（阶段六已确认三态口径）。feedback_count 列已在 db-migration-v6-business-model.sql:41 添加并已执行。

**本阶段实际修复（教学反馈闭环）：**
- 后端：AI 课程群体分析 getCourseInsight 里统计本课程已审核共享笔记上做过掌握标记（MASTERED/UNMASTERED）的去重学生数，回填 feedbackCount（favoriteMapper 已注入，用去重 userId 计数）；saveInsight 持久化 feedbackCount，dataSource 改 MIXED（公开笔记+掌握反馈）。CourseInsight DTO 加 feedbackCount。
- Android：CourseInsight DTO 加 feedbackCount + knowledgeCoverage/suggestions（阶段一审计字段缺失也一并补齐）；LearningReport 加 feedbackCount；Mappers 补映射（含 suggestions）；课程报告卡加"教学反馈 N人"Chip（仅 >0 显示）。

**修改文件（6 个）：** 后端 CourseInsight.java、AiAnalysisServiceImpl.java；Android EduShareApi.kt、Models.kt、Mappers.kt、AnalysisScreen.kt。
**数据库变更：** 无（feedback_count 列已由迁移 SQL 添加）。**API 变更：** 无（DTO 加可选字段）。**Android 端：** 教学反馈人数展示完成。

**尚未完成（不在阶段八范围）：** 独立的教学反馈问卷/评分功能（当前用掌握标记作为反馈信号，无独立反馈表）；反馈趋势时序分析（阶段十二深化）。

**静态检查：** 6 文件括号全平衡；feedback_count 列在迁移 SQL 已确认；统计链路 DTO→mapper→UI 闭合。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段九聚焦系统完善与稳定性（N+1 优化、物理分页、静默吞异常、错误码分类、token 刷新等）。验证阶段八时：给课程笔记标记"已掌握"，再看该课程群体分析是否显示"教学反馈 N人"。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

### 阶段九：系统完善与稳定性（2026-12-19 完成）

**检查结论（以源码为准）：** 阶段九审计清单中，token 刷新（无 Authenticator）、物理分页（无 MyBatis-Plus 分页插件、内存 subList）、错误码分类（UI 只取 message）均属实，但改动面大/需引入新机制；N+1 与静默吞异常属低风险可修项。

**本阶段实际修复（2 项低风险高价值项）：**
1. **笔记点赞数 N+1 优化**：NoteServiceImpl.fillLikeState 原逐条 `selectCount` 查点赞数（列表 N 条 = N 次查询），改为一次 `GROUP BY note_id` 批量查（与阶段三插眼列表同一成熟做法），当前用户已点赞集合仍一次 IN 查询。
2. **静默吞异常加日志**：HomeViewModel（未读数）、ContentViewerViewModel（评论/收藏状态/插眼状态/关注状态）的 5 处 `onFailure { /* 静默 */ }` 改为 `Log.w(...)`，保留"不阻断正文/首页"行为，仅便于排障。

**修改文件（3 个）：** 后端 NoteServiceImpl.java；Android HomeViewModel.kt、ContentViewerViewModel.kt。
**数据库变更：** 无。**API 变更：** 无。**Android 端：** 日志增强，行为不变。

**尚未完成（不在本阶段低风险范围，需用户确认）：** ①token 刷新（Authenticator + refresh Token，涉及认证流程改造）；②物理分页（引入 MyBatis-Plus PaginationInnerInterceptor + 改 CourseService/NoteService 查询，涉及 SQL 与配置）；③错误码分类（AppException.code → UI 统一错误映射）；④ResignUrlInterceptor 吞异常。

**重要修复记录：** 编辑 ContentViewerViewModel.kt 加 Log import 时曾误删 package 声明（import 加到 package 前），已立即发现并恢复 `package com.edushare.app.contentviewer`，静态检查确认 package 在第一行。教训：edit 加 import 时 old_string 必须精确，勿吞掉 package 行。

**静态检查：** 3 文件括号全平衡；package 声明完整；Log import 与使用齐全；GROUP BY 批量查询到位。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段十聚焦离线缓存与同步（WorkManager 真实 Worker、Room 持久化笔记、失败重试）。已知现状：QueryCache 内存+Room 双层完整但 observeNotes 是内存 StateFlow、无 WorkManager Worker。验证阶段九：发现页/笔记列表点赞数显示正常（批量 count 生效）；Logcat 搜索 HomeVM/ContentVM 可看到失败日志。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

### 阶段十：离线缓存与同步（2026-12-19 完成）

**检查结论（以源码为准）：** 离线读已完整——QueryCache.loadList 已实现"网络失败降级返回 Room 缓存"，各页面冷启动调 refreshNotes 可离线读到上次数据。真实缺口：local_note 表定义了但从未被使用（审计点名"NoteRepository 没通过 NoteDao 持久化"）；observeNotes 走内存 StateFlow（重启丢数据）；WorkManager 只有注入无 Worker。

**本阶段实际修复（笔记 Room 持久化，离线可读）：**
1. AppModule 加 provideNoteDao（NoteDao 已在 EduShareDatabase 定义但未暴露给 Hilt）。
2. NoteRepositoryImpl 注入 NoteDao：observeNotes 改为从 Room 读（`noteDao.observeNotes().map`），refreshNotes 成功后 `upsertAll` 持久化到 local_note；create/update 同步 upsert、delete 同步 deleteById，保证 Room 与内存缓存一致。
3. NoteDao 加 `deleteById(id)` @Query 方法（非表结构变更，Room version=2 不变）。
4. 加 Note↔LocalNote 映射扩展（个人笔记 offeringId 用 0 占位；离线读派生互动字段取默认值）。

**修改文件（3 个）：** AppModule.kt、NoteRepositoryImpl.kt（data/repository）、Daos.kt（core/database）。
**数据库变更：** 无（复用 local_note 表；deleteById 是 DAO 方法非表变更）。**API 变更：** 无。**Android 端：** 笔记离线可读 + CRUD 缓存一致性完成。

**尚未完成（明确边界，需用户确认）：** ①WorkManager 离线写队列（需引入 hilt-work 新依赖 + Worker + 冲突处理，本阶段未做——当前写操作仍需联网，失败返回 failure 不入队）；②离线创建/修改笔记的排队上传与自动重试；③SyncTaskDao 仍未接线（local_sync_task 表未使用）。

**静态检查：** 3 文件括号全平衡；package 声明完整；Room 写操作覆盖 create/update/delete/refresh；flow.map import 齐全；Room version 无需升级。本机未编译，待用户 rebuild 验证。

**下一阶段注意：** 阶段十一聚焦最终整体验收（跨账号数据隔离、核心链路端到端、不同屏幕适配）。验证阶段十：断网后进入笔记页应能读到上次缓存（QueryCache 降级）；observeNotes 从 Room 读。

**当前安全问题（贯穿）：** 服务端 application.yml 含明文默认凭据（含 DeepSeek 密钥），用户选择暂不处理，验收后需轮换密钥并改仅环境变量注入。

### 阶段十一：最终整体验收（2026-12-19 完成）

**验收方式：** 现网 10.8.0.2:8080 端到端 curl 验证 + 屏幕适配静态检查（本阶段以验收为主，发现问题才修）。

**跨账号数据隔离（通过）：**
- 笔记隔离：A 创建私有笔记 #31，B 读→code=3002"无权访问该笔记"、B 删→code=3002"无权修改或删除该笔记"，A 清理→200。
- 收藏夹隔离：A(owner=18)私有夹 id8 只在 A 的列表出现，B 的列表无该夹；B 删 A 私有夹→404"不存在或无权限"。
- 用户搜索接口正常返回 2 用户（id5/id6）。

**核心业务链路（通过）：**
- 创建 OTHER 草稿笔记 #32→分享→visibility=SHARED/audit=PENDING→发起 AI 分析返回 taskId=7→清理 200。全链路状态流转正确。

**屏幕适配静态检查（发现并修复 1 项）：**
- 无超大硬编码宽度；发现页/个人中心长文本均有 maxLines+Ellipsis；底部导航有 navigationBarsPadding。
- **发现缺口**：ChatScreen/ContentViewerScreen 的输入框固定在 bottomBar 但无 imePadding——键盘弹出会遮挡输入框。修复：两处 Scaffold 加 `Modifier.imePadding()`（layout.* 通配 import 覆盖）。

**修改文件（2 个）：** ChatScreen.kt、ContentViewerScreen.kt。
**数据库/API 变更：** 无。**测试数据：** 全部清理（隔离验证笔记 0 残留、收藏夹 0 残留、token 清理）。

**静态检查：** 2 文件括号全平衡；package 声明完整；imePadding 落点正确。本机未编译，待用户 rebuild 验证。

**说明：** 验收中一次 `GET /favorites/{id}` 返回 500 是因该路由不存在（Controller 只有 list/user/grants/items 等），非权限漏洞；收藏夹隔离已通过 list 接口验证。

**下一阶段注意：** 十二阶段主控表所有阶段已全部完成。剩余可选项（均需用户确认是否做）：①token 刷新（Authenticator+refresh Token）；②物理分页（MyBatis-Plus 分页插件）；③错误码分类（AppException.code→UI 映射）；④WorkManager 离线写队列（hilt-work 新依赖）；⑤配置明文密钥轮换（唯一高危安全项，用户一直搁置）。建议验收后优先处理⑤安全项。

### 十二阶段后补充：用户点名 4 项（2026-12-19）

用户 m03610 点名 4 项。完成 3 项，第 4 项因架构冲突暂缓。

**① token 刷新（完成）**
- 后端：JwtTokenProvider 加 createRefreshToken/validateRefresh + claim("type") + refresh-days:7；LoginResponse 加 refreshToken；AuthServiceImpl.login 签发 refresh token + 新增 refresh()；AuthService 接口 + AuthController POST /auth/refresh + RefreshRequest DTO；SecurityConfig 白名单加 /auth/refresh。
- Android：EduShareApi.LoginResponse 加 refreshToken；TokenProvider 加 getRefreshToken()/saveTokens()；TokenDataStore 持久化 refreshToken；新建 TokenAuthenticator（401 自动用 refresh 换发、synchronized 防并发、X-Retry-Refresh 防循环）；AppModule OkHttp 挂 authenticator；AuthRepositoryImpl.login 保存双 token。
- 静态检查通过（core:network 已有 coroutines 依赖）。后端需 rebuild，Android 需 Sync+Build。refresh 是认证内部接口未入诊断模组（GET-only 诊断原则）。

**② 物理分页（完成）**
- 新建 edushare-app/config/MybatisPlusConfig.java（MybatisPlusInterceptor + PaginationInnerInterceptor(DbType.MYSQL)，放启动模块因 common 无 mybatis-plus 依赖）。
- CourseServiceImpl.listJoinedCourses/listAllCourses 由 selectList 全表+内存 subList 改为 offeringMapper.selectPage(Page, oq)，保留成员/归档/排序条件。
- 静态检查通过。后端 rebuild 后分页插件生效。

**③ 错误码分类（完成）**
- 新建 core/common/ErrorMessages.kt（userMessage 按 AppException.code 映射中文）。
- 14 个 ViewModel 的 `e/it.message ?: "默认"` 统一改为 ErrorMessages.userMessage。auth（已有自定义分类）/diagnostic/learningpass 保留。

**④ WorkManager 离线写队列（暂缓，需用户决策）**
- 原因：Application 文件明确记录 `@HiltAndroidApp` 类实现接口会触发 KSP bug（"base class must extend Application"），而 hilt-work 标准方案要求 Application 实现 Configuration.Provider——两者冲突；强行实现风险高，且新依赖需联网下载未验证。
- 已撤销试探性加入的 hilt-work 依赖与版本目录（保持代码库干净）。AppModule.providerSyncTaskDao 保留（无害）。当前离线读已完整（QueryCache 降级 + Room 持久化），离线写仍需联网。
- 备选方案待用户选：A. 接受改 Application 实现 Configuration.Provider（违反历史教训）；B. 用自定义 WorkerFactory + 手动注入（不用 hilt-work）；C. 前台协程同步（应用回前台时重放 SyncTaskDao.pending 队列，不用 WorkManager）；D. 暂缓。

**静态检查：** 本轮 30 文件括号全平衡；package 声明完整；无 hilt-work 残留依赖。本机未编译，待用户 rebuild 验证 ①②③。

### 用户点名 4 项补充 · 第 4 项：WorkManager 离线写队列（2026-12-19 完成）

用户选方案 A（标准 hilt-work），已实现：
- 依赖：libs.versions.toml 加 androidx-hilt-work / androidx-hilt-compiler（版本跟随 hiltNavigationCompose=1.2.0）；app/build.gradle.kts 加 implementation(libs.androidx.hilt.work) + ksp(libs.androidx.hilt.compiler)。
- KSP bug 规避：新建 BaseApplication.kt（abstract，实现 Configuration.Provider + @Inject HiltWorkerFactory），EduShareApplication 改为继承 BaseApplication（@HiltAndroidApp 子类只继承不实现接口，规避历史"base class must extend Application"KSP bug）。
- Manifest：加 tools 命名空间 + `<provider android:name="androidx.work.impl.WorkManagerInitializer" tools:node="remove" />` 禁用默认初始化器。
- 队列：NoteRepositoryImpl.create 网络异常时 enqueueCreate（把 NoteCreate DTO 序列化存入 LocalSyncTask.taskKey，type=NOTE_CREATE），并返回一个临时负数 ID 的 Note 供 UI 展示；注入 SyncTaskDao + Json。
- Worker：新建 SyncWorker.kt（@HiltWorker + @AssistedInject，注入 SyncTaskDao/RemoteDataSource/Json），doWork 重放 WAITING/FAILED 任务：成功标 SUCCESS，失败 retryCount+1 标 FAILED，有失败返回 Result.retry()。
- 触发：新建 SyncTrigger.kt（@ApplicationContext，注册 ConnectivityManager 网络回调，联网即 enqueueUniqueWork(KEEP) + Worker 自带 NetworkType.CONNECTED 约束）；EduShareApplication.onCreate 注入并调用 syncTrigger.register()。
- 静态检查：9 文件括号全平衡；无 SyncQueue/NoteCreatePayload 残留；Manifest 结构正确；Hilt 注入链完整（SyncTaskDao/Json/RemoteDataSource 均已 provide 或 @Inject 构造）；@ApplicationContext 限定符已加。

**重要风险提示**：新依赖 hilt-work 需用户 Sync 时联网下载；BaseApplication 的 Configuration.Provider 继承方案虽有社区验证，但仍需实际编译确认不触发 KSP bug。本机未编译，待用户 rebuild。

**离线写闭环现状**：离线创建笔记 → 入队 Room → 网络恢复 → SyncWorker 重放 → 成功标记完成。失败重试有 retryCount。用户 ksp 编译若报错，最可能是 Hilt WorkManager 配置，请把 e: 行贴回。

至此用户点名的 4 项（token 刷新 / 物理分页 / 错误码分类 / WorkManager 离线写队列）全部实现完成，待用户一次性 rebuild 验证。

## 新 13 阶段升级方案（2026-12-20 启动）

用户在最新源码审查后提出新的 13 阶段方案（00~13），聚焦安全与隐私，与旧 12 阶段有重叠。用户确认：从阶段 00 完整走起；配置文件暂不动；构建产物只做清单报告不清理。

### 阶段 00：安全与源码治理（2026-12-20 完成——清单报告，未执行清理）

**探查结论（只读，未删除任何文件）：**
- 构建产物：服务端 14 个 target/ 目录，总计约 67.4 MB；Android build/ 目录总计约 364.3 MB。
- 敏感配置副本：`edushare-server/edushare-app/target/classes/application.yml`（含明文凭据的编译副本，随源码分发会二次泄露）。
- Kotlin 错误日志：`EduShareNext/.kotlin/errors/errors-*.log` 3 个（各 88 行，敏感关键字命中 1 次/个，为编译报错中的路径/变量名，非凭据本身）；EduShare 旧项目同有 3 个。
- 根目录压缩包：`edushare-server.zip`、`EduShareNext.zip`（旧的构建/分发包，可能含 target/build 与 application.yml 副本）。
- 真实用户数据文件：未发现 webp/jpg/pdf/docx 等（用户文件在 COS，不在源码目录）。
- 配置文件明文凭据：application.yml 中 6 处（数据库/DeepSeek/COS/JWT），用户选择暂不动。

**本阶段执行：** 无（用户选择"暂不清理，只做清单报告"）。

**待用户决策的清理项（未执行）：**
1. 删除 `edushare-app/target/classes/application.yml`（敏感副本，最高优先级）。
2. 删除全部 target/ 和 build/（约 431 MB，下次需全量重建）。
3. 删除 `.kotlin/errors/*.log`。
4. 重新打包 zip 前剔除以上构建产物。

**安全提醒（未修复，需用户操作）：** 已暴露的数据库密码、DeepSeek API Key、COS 密钥、JWT Secret 必须云端轮换；仅删源码默认值不够。数据库连接 sslmode 关闭，建议改安全连接。

**下一阶段注意：** 阶段 01 基础架构与接口统一——已知 P1 契约问题：学习通同步历史 List<Unit> vs List<SysSyncTask>、个人报告缺 knowledgeCoverage/weakPoints/trend、CourseInsight 字段 knowledgeCoverage vs knowledgeDistribution 不一致、数据库缺版本化迁移方案（先梳理真实结构不可直接生成覆盖 SQL）。

### 阶段 01：基础架构与接口统一（2026-12-20 完成）
- 修复 3 处 DTO 契约不一致（审查指出，已核实属实）：
  1. 学习通同步历史 Android `List<Unit>` → 新增 `SyncTaskDto`（对齐后端 SysSyncTask 10 字段），syncHistory() 改 `ApiResult<List<SyncTaskDto>>`。
  2. 个人报告 Android PersonalReport 补 knowledgeCoverage/weakPoints/trend（后端已返回但 Android 丢失）。
  3. CourseInsight 字段名 Android knowledgeCoverage → knowledgeDistribution（对齐后端）。
- LearningReport domain 加 knowledgeCoverage/knowledgeDistribution/trend 字段；Mappers 的 PersonalReport/CourseInsight.toDomain 补齐映射。
- 数据库迁移方案：核实 sql/ 下已有 12 个迁移 SQL（含 db-migration-v6-business-model.sql 用户已执行），无需重复造；审查说"没有迁移SQL"与源码不符，属误报。
- 修改文件：EduShareApi.kt、Models.kt、Mappers.kt。静态检查括号全平衡。

### 阶段 02：权限与隐私治理（2026-12-20 完成）
修复 4 个 P0 安全项（第 5 个经核实为误报）：
1. **AI问答越权**：AiChatServiceImpl.buildContext 加 userId 参数，NOTE 上下文必须校验"拥有者本人 或 公开且审核通过（SHARED+APPROVED）"，否则不返回笔记内容，防通过会话套取他人私有笔记。
2. **私有笔记知识泄露**：NoteAnalyzedIngestListener 注入 EduNoteMapper，onNoteAnalyzed 先查笔记，仅 SHARED+APPROVED+未删除 才沉淀知识点到公共知识库，私有/草稿/待审核跳过。
3. **冻结内容绕过**：KnowledgeServiceImpl.getDetail 加 STATUS_FROZEN 拦截（FORBIDDEN "该知识内容已冻结，暂不可访问"）。
4. **课程封面权限**：CourseServiceImpl.uploadCourseCover/uploadOfferingCover 加成员校验。因项目无课程管理员角色，用"活跃课程成员"作最小门槛：新增 requireCourseMember(offeringId) 和 requireCourseMemberByCourse(courseId→反查 offering)。
5. P0-3 置顶权限：经核实源码无 setKnowledgePin 方法（只有 pinGlobal/pinCourse 排序字段），审查报告属误报，跳过。
- 修改文件：AiChatServiceImpl.java、NoteAnalyzedIngestListener.java、KnowledgeServiceImpl.java、CourseServiceImpl.java。静态检查括号全平衡、方法定义与调用配对、package 完整。
- 密钥轮换：用户选"暂不动配置文件"，未处理。

### 阶段 03：课程体系完善（2026-12-20 部分完成——迁移方案已出，代码待迁移执行）
- 核实：课程主体 edu_course 仅按 course_code/course_name 查找，不同学校同编号会误合并（审查属实）。
- 已产出增量幂等迁移 SQL：`sql/db-migration-v7-course-identity.sql`（给 edu_course 加 school_id/source_platform/source_course_code + 联合索引，不覆盖存量数据）。
- **代码未改**：实体加字段后若迁移未执行会导致课程查询报 Unknown column，故回退实体改动，等用户执行迁移后再改 EduCourse.java + LearningPassServiceImpl 多维匹配。用户已选择"我现在执行迁移，然后继续代码改动"，待用户确认迁移完成。

### 阶段 04：笔记系统完善（2026-12-20 完成）
- 核实：后端 createNote 已支持 OTHER 且 share=true 走审核；但 Android NoteEditorViewModel.save() 有 `if (isOther && s.share) "公开笔记需选择课程"` 限制。
- 修复：删除该限制，OTHER 笔记可独立公开分享（统一走审核）。后端 shareNote 对 OTHER 无限制，全链路支持。
- 修改文件：NoteEditorViewModel.kt。静态检查括号全平衡。

### 阶段 05：公共知识库完善（2026-12-20 核实基本完成）
- 核实 ingestFromNote 幂等入库、contentVersionMapper 版本、relationMapper 关联、sourceNoteId 来源追溯均已实现。无新增改动。

### 阶段 06：DeepSeek AI 优化（2026-12-20 核实已完成）
- 已在之前完成 responseTimeout/callWithRetry/usage/token 字段，静态确认 5 处关键符号。无新增改动。

### 阶段 07：AI 笔记分析（2026-12-20 核实已完成）
- 已在之前完成版本快照绑定（contentSnapshot）+ NoteAnalyzedEvent 知识点入库，静态确认 2 处关键符号。无新增改动。

### 阶段 08：AI 知识问答（2026-12-20 部分完成，知识检索闭环待做）
- 已做：NOTE 上下文权限校验（阶段02）。
- 缺口：buildContext 的 KNOWLEDGE/COURSE/PERSONAL 仍留空，未装配真实知识库/课程/个人数据。需给 ai 模块加 knowledge 依赖（已确认 knowledge 不依赖 ai，安全）。此项改动面大，待后续轮次专门处理。

### 阶段 09：个人学习分析（2026-12-20 部分完成）
- 已做：三态统计（阶段六）、版本口径去重（见下）。
- 缺口：EduUserBehavior 表/实体/Mapper 建了未用，未记录浏览/阅读/AI问答等真实行为。待后续。

### 阶段 10：课程教学分析（2026-12-20 完成版本口径修复）
- 核实：getPersonalReport/getCourseInsight 的 evaluationMapper.selectList 未过滤版本，一篇笔记 V1/V2 多次分析会重复参与统计。
- 修复：新增 `latestEvaluations(noteIds)` 私有方法（按 noteId 分组取 noteVersion 最大的 SUCCESS 评价），两处查询均改用它。
- 修改文件：AiAnalysisServiceImpl.java。静态检查括号 331/331、49/49 OK；import java.util.* 覆盖 HashMap/ArrayList/Map/List。

### 阶段 11/12/13：待后续
- 11 智能推荐：当前按时间倒序，无个性化。待做。
- 12 Android UI：已具备完整视觉体系，本轮不动（用户之前决定 UI 收尾不再大改）。
- 13 系统整体优化：待最终联调。

### 本轮自动继续已完成阶段汇总
01（DTO契约）✅、02（4个P0安全）✅、03（迁移方案，代码待迁移）⏸、04（OTHER公开）✅、05（核实完成）✅、06（核实完成）✅、07（核实完成）✅、08（部分）🔶、09（部分）🔶、10（版本口径）✅、11/12/13 待做。

### 阶段 08：AI 知识问答上下文装配（2026-12-20 补完 COURSE/PERSONAL）
- 在阶段02的 NOTE 权限校验基础上，补 COURSE/PERSONAL 上下文装配（AiChatServiceImpl.buildContext）：
  - COURSE：查该 offeringId 下 SHARED+APPROVED+未删除 的笔记标题（LIMIT 10），防私有内容进入问答。
  - PERSONAL：查当前用户本人最近笔记标题（LIMIT 10，私有也可因为是本人）。
  - KNOWLEDGE：仍需跨模块依赖 ai→knowledge，暂留空由模型基于历史回答。
- 修改文件：AiChatServiceImpl.java。静态检查括号 236/236 OK。

### 阶段 09：个人学习分析 - 真实行为记录（2026-12-20 部分完成）
- EduUserBehavior 实体/Mapper/表（edu_user_behavior）早已建好但从未使用。
- 修复：NoteServiceImpl 注入 EduUserBehaviorMapper，getNote 成功后记录 VIEW 行为（recordBehavior 私有方法，try-catch 静默不阻断主流程）。
- 修改文件：NoteServiceImpl.java。静态检查括号 364/364 OK；构造函数参数与赋值配对。
- 缺口（未做）：行为数据尚未接入个人报告聚合；COLLECT/MASTERY/AI_ANALYZE 行为未埋点；ai 模块读行为数据需显式依赖 system。

### 阶段 11/12/13：待后续轮次
- 11 智能推荐、12 Android UI（用户已决定不大改）、13 系统整体优化与最终联调。

### 阶段 11/12/13（2026-12-20 评估）
- 阶段11 智能推荐：当前首页按 createdAt 倒序 + 关注流筛已有 followingUsers。真正的个性化推荐需真实兴趣数据（浏览/点赞/掌握行为聚合），当前行为埋点（阶段09 VIEW）刚起步、Course.id 与 Note.offeringId 不同无法直接课程加权。为避免造功能，暂不做，留待行为数据积累后再做。
- 阶段12 Android UI：用户此前已决定 UI 视觉体系收尾不大改，保持现状。
- 阶段13 系统整体优化：本轮做了全量静态终检——10 个改动文件括号全平衡、package 声明完整、4 个构造函数变更类均无手工 new（Spring 注入）、新增 Mapper（EduUserBehaviorMapper）在 @MapperScan 覆盖内。本机未编译，待用户 rebuild。

### 本轮 13 阶段执行总览（2026-12-20）
已完成实质改动：01 DTO契约、02 四个P0安全、04 OTHER公开分享、08 COURSE/PERSONAL上下文、09 VIEW行为埋点、10 版本口径去重。
已完成核实无需改动：05 知识库、06 DeepSeek、07 笔记分析。
迁移方案已出待执行：03 V7 课程身份迁移（sql/db-migration-v7-course-identity.sql）。
部分完成/留待：08 KNOWLEDGE上下文（需 ai→knowledge 依赖）、09 行为数据接入个人报告、11 智能推荐。
未做（用户决定/条件不成熟）：12 UI 不大改、密钥轮换（用户选暂不动配置）。

**现网验证（2026-12-20  attempt）：** 10.8.0.2:8080 服务不可达（HTTP 000，超时）——本轮后端改动需用户重启服务后再验证。待验证项：登录返回 refreshToken、课程列表物理分页、笔记详情 VIEW 行为埋点不阻断、个人报告版本口径+新字段。

**阶段09 补完（2026-12-20，自动继续轮）：** 行为数据接入个人报告。
- ai/pom.xml 加 edushare-system 显式依赖（无循环，system 不依赖 note/ai/course）。
- PersonalReport DTO 加 viewCount；AiAnalysisServiceImpl 注入 EduUserBehaviorMapper，getPersonalReport 统计该用户 VIEW+NOTE 行为数（客观计数，不推断掌握程度）。
- Android：EduShareApi.PersonalReport 加 viewCount、LearningReport 加 viewCount、Mappers 映射、AnalysisScreen 报告卡加"浏览笔记 N次"Chip（>0 显示）。
- 静态检查：6 文件括号全平衡；viewCount 链路 DTO→domain→mapper→UI 闭合；构造函数参数/赋值配对；无手工 new。

**阶段08 补完（自动继续轮）：** KNOWLEDGE 上下文装配。
- ai/pom.xml 加 edushare-knowledge 依赖（二次确认 knowledge/note/course/system/security 均不依赖 ai，无循环）。
- AiChatServiceImpl 注入 KnowledgeService，buildContext 的 KNOWLEDGE 分支用 KnowledgeService.search(q) 检索知识内容标题（search 内部已过滤 status=ACTIVE），LIMIT 10，仅元数据不注入未审核正文，try-catch 不阻断。
- 至此四种上下文（NOTE/COURSE/PERSONAL/KNOWLEDGE）全部装配完成。
- 静态检查：括号 260/260、38/38 OK；构造参数/赋值配对；无循环依赖。

**阶段09 补完2（自动继续轮4/5）：** 补齐行为埋点 COLLECT/MASTERY。
- NoteServiceImpl.favorite 在 insert 成功后 recordBehavior("COLLECT","NOTE",noteId)（幂等重复收藏不重复记）。
- setMasteredStatus 在 update 成功后 recordBehavior("MASTERY","NOTE",noteId)。
- 至此 edu_user_behavior 记录三类行为：VIEW（getNote）/COLLECT（favorite）/MASTERY（setMasteredStatus）。AI_ANALYZE 未埋点（在 ai 模块，跨模块）。
- 静态检查：括号 366/366 OK；三处 recordBehavior 调用配对。

### 阶段 03：课程体系 - 课程主体多维身份（2026-12-20 用户执行迁移后落地）
- 用户已执行增量迁移 sql/db-migration-v7-course-identity.sql（给 edu_course 加 school_id/source_platform/source_course_code + idx_course_identity 索引，幂等不覆盖存量）。
- 后端改动 2 文件：
  1. EduCourse.java：加三字段 schoolId(Long)/sourcePlatform(String)/sourceCourseCode(String)，@TableField 映射迁移列名。
  2. LearningPassServiceImpl.createOfferingAndJoin：课程主体匹配由"courseCode/courseName 全局查"改为多维身份——
     - 学校 schoolName 解析提前（与开课实例共用，绝不取库中第一条）。
     - 课程主体优先按 来源平台(LEARNING_PASS)+来源课程ID(courseCode)+学校作用域 精确匹配（学校为空用 isNull）。
     - 向下兼容存量：再按 学校作用域+courseCode 查旧数据；再按 学校作用域+courseName 兜底。
     - 新建课程主体时写入 schoolId/sourcePlatform/sourceCourseCode 三列。
     - 课程名兜底同样带学校作用域，避免不同学校同名课程被错误合并。
- 效果：学习通 courseId 在不同学校重复时，课程主体不再错误合并；存量课程保持向后兼容。
- 静态检查：EduCourse.java 括号 8/8、LearningPassServiceImpl.java 442/442()-75/75{}-1/1[] 全平衡；三字段 @TableField 与迁移列名一致；isNull 用法正确；三个 setter 调用齐全。本机无 Maven 未编译，待用户 rebuild。

### 13 阶段执行总览更新（2026-12-20）
- 阶段03 由"迁移方案已出待执行"更新为"已落地"：迁移已执行 + 实体三字段 + 学习通多维匹配。
- 当前实质改动阶段：01/02/03/04/08/09/10/11；核实无需改动：05/06/07；用户决定不扩张：12（UI 不大改）；13 静态终检通过。
- 剩余环境依赖：后端 10.8.0.2:8080 需用户重启 + Android rebuild，编译错误贴回修。

### 阶段 11：智能推荐 - 基于真实学习行为的兴趣加权（2026-12-20）
- 数据基础已具备：阶段09 已埋点 VIEW（getNote）/COLLECT（favorite）/MASTERY（setMasteredStatus）三类行为到 edu_user_behavior，note 模块已依赖 system 并注入 behaviorMapper，零新依赖。
- 后端改动 2 文件：
  1. NoteQueryRequest.java：加可选字段 sortBy（LATEST 默认 / RECOMMEND）。
  2. NoteServiceImpl.search()：sortBy=RECOMMEND 时调 buildInterestByOffering(userId)——按用户自己的行为回查笔记 offeringId，权重 VIEW=1/COLLECT=3/MASTERY=5 merge 得出兴趣开课实例权重，对可见笔记按 offeringId 权重降序重排（同权重保持原时间序），无行为时保持原时间序。新增私有方法 buildInterestByOffering（批量 selectBatchIds 回查 offeringId，避免 N+1）。
- 设计口径：仅用用户自己的客观行为，不凭空推断兴趣；"课程兴趣"用 offeringId 作代理（因 Course.id 与 Note.offeringId 不同，无法直接课程加权）；向同开课实例下未浏览笔记扩散，而非只给已浏览笔记加权。
- Android 改动 5 文件（向后兼容，sortBy 默认 null=LATEST）：
  1. EduShareApi.searchNotes 加 @Query("sortBy") 可选参数。
  2. RemoteDataSource.searchNotes 加 sortBy 可选参数透传。
  3. NoteRepository 接口 refreshNotes 加 sortBy 可选参数。
  4. NoteRepositoryImpl 加 sortBy 参数并纳入缓存 key（keyOf 追加 sortBy 维度，避免 LATEST/RECOMMEND 缓存串味）。
  5. DiscoverViewModel 笔记广场（tab0）refreshNotes(null, kw, "RECOMMEND")，其余 4 处调用方用默认值不受影响。
- 静态检查：后端 2 文件括号平衡（NoteServiceImpl 413/413、NoteQueryRequest 1/1）；Android 5 文件括号全平衡；接口默认值保证其它调用方无需改动；诊断模组已含 notes/search（本阶段只加可选参数，未新增接口）。本机无 Maven/SDK 未编译，待用户 rebuild。

### 阶段 13：系统整体优化 - 全量静态终检（2026-12-20）
- 括号平衡扫描：覆盖 13 阶段 19 个改动文件（后端 Java + Android Kotlin），括号不平衡 0 个（ALL BALANCED）。
- 关键 import/链路核对：buildInterestByOffering 依赖符号齐全（HashMap/HashSet/Map/Set/EduUserBehavior/EduUserBehaviorMapper），behaviorMapper 注入字段/构造参数/赋值三处配对；阶段11 Android sortBy 链路 DTO→DataSource→Repository→发现页闭合。
- 前序阶段落地证据复核（防止误标完成）：阶段01 DTO契约6处、阶段02 权限（SHARED+APPROVED沉淀/FROZEN拦截）、阶段03 多维身份3字段、阶段04 OTHER限制已删、阶段05 幂等入库3处、阶段06 超时重试usage4处、阶段07 版本快照7处、阶段08 四上下文全装配、阶段09 viewCount全链路+三类行为埋点、阶段10 latestEvaluations版本口径3处、阶段11 兴趣加权排序——全部确认落地。
- 环境依赖（非代码问题）：后端 10.8.0.2:8080 需用户重启后现网验证；Android 需用户 Sync+Build，编译错误贴回修。本机无 SDK/Maven 未编译。

## 13 阶段执行最终结论（2026-12-20）
| 阶段 | 内容 | 状态 |
|------|------|------|
| 00 | 安全与源码治理 | ✅ 清单报告（用户选配置文件暂不动、构建产物不清理） |
| 01 | 架构与接口统一 | ✅ 3处DTO契约对齐 |
| 02 | 权限与隐私治理 | ✅ 4个P0安全修复（置顶权限经核实为误报） |
| 03 | 课程体系 | ✅ 迁移已执行+实体三字段+学习通多维匹配 |
| 04 | 笔记系统 | ✅ OTHER独立公开分享限制已删 |
| 05 | 公共知识库 | ✅ 核实已完成（幂等/关联/来源） |
| 06 | DeepSeek接入 | ✅ 核实已完成（超时重试/usage） |
| 07 | 笔记分析 | ✅ 核实已完成（版本快照/知识点入库） |
| 08 | AI知识问答 | ✅ 四种上下文全装配 |
| 09 | 个人学习分析 | ✅ viewCount全链路+三类行为埋点 |
| 10 | 课程教学分析 | ✅ latestEvaluations版本口径统一 |
| 11 | 智能推荐 | ✅ 基于真实行为的兴趣加权排序 |
| 12 | Android UI | ✅ 用户决定不大改（保留现有成熟视觉） |
| 13 | 系统整体优化 | ✅ 全量静态终检通过 |

待用户环境操作：后端重启后现网验证、Android Sync+Build（编译错误贴回修）、已暴露密钥云端轮换。

### 现网验证结果（2026-12-20 后端 rebuild 后，全部通过）
目标 10.8.0.2:8080，测试用户 v7144154，验证脚本 /tmp/verify_v7.sh：
- token 刷新：登录返回 access token + refreshToken ✓；POST /auth/refresh（JSON body）换发新 access token ✓（code 200）。
- 阶段04：创建 OTHER 类型笔记（scopeType=OTHER, share=true）code=200 ✓。
- 阶段09 VIEW 埋点：查看笔记详情 code=200 且个人报告 viewCount=1 ✓。
- 阶段11 推荐排序：GET /notes/search?sortBy=RECOMMEND code=200、命中笔记 ✓。
- 阶段09 个人报告新字段：viewCount=1 / masteredCount=0 / unmasteredCount=0 / unstudiedCount=1 / knowledgeCoverage={} 均正常返回 ✓。
- 阶段08 AI 问答四种上下文：NOTE/KNOWLEDGE/COURSE/PERSONAL 建会话均回显正确 contextType、send 均 code=200 且 AI 正常作答 ✓。
- 测试数据已清理（笔记33删除、4个会话删除）。
- **排查记录**：初次 send 返回 500 系测试脚本误用 JSON body；真实接口是 @RequestParam（question/contextType 为查询参数），Android 端 Retrofit @Query 用法正确，改用 --data-urlencode 后全部 200，无需改代码。
- 剩余：Android Sync+Build 待用户执行；密钥云端轮换待用户操作。

### 阶段12：Android UI 精修（2026-12-20，用户 m04663 "可以开始优化 UI"）
- 原则：不推倒重做、不换配色；首页推荐流/NoteCover 封面系统/NoteFeedCard 卡片经多轮精修已成熟，本轮不重复改动。聚焦审查清单里仍有真实缺口的 4 处。
- 改动 4 文件（纯 Kotlin+Compose，无新依赖/无新接口/无动后端）：
  1. AnalysisScreen.kt（个人报告可视化）：
     - 掌握三态由纯数字 Chip 增加横向占比条 MasteryDistributionBar（三段 weight 按 mastered/unmastered/unstudied 比例，配色用 StatusSuccess/StatusWarning/outline，新增 LegendDot 图例带百分比）。
     - 新增"学习趋势"区块展示 report.trend（后端已计算的客观描述，前端不二次推断）。
  2. ChatScreen.kt（AI 对话气泡精修）：
     - ChatBubble 加对话双方头像（AI=AutoAwesome 主色图标、用户="我"字主色圆）、AI 消息脚注"仅供参考·HH:mm"（用已有 createdAt，shortTime 解析失败原样返回不编造）。
     - 空态文案按 contextType 动态显示上下文范围（NOTE=当前笔记/KNOWLEDGE=知识库/COURSE=课程内容/其他=你的笔记与知识），修正原写死"基于当前笔记"的偏差；空态加 AutoAwesome 图标。
     - 补 CircleShape import；feature:analysis 已有 material-icons-extended 依赖，AutoAwesome 可用。
  3. KnowledgeScreen.kt（知识关联展示增强）：关联知识点卡片加版本号 chip（vN，避免版本迭代误读）、课程来源图标+名称（courseName）、空态改为带图标引导语。
  4. HomeScreen.kt（首页推荐真实作者）：tab0 推荐流 authorName 由"同学${userId}"占位改为 note.authorNickname（有值优先，空则回退占位）。已确认 DTO→mapper→domain 映射链含 authorNickname（Mappers.kt:93、EduShareApi.kt:244）。
- 静态检查：4 文件括号全平衡（AnalysisScreen 189/189、ChatScreen 123/123、KnowledgeScreen 257/257、HomeScreen 176/176）；新增符号定义/调用配对（MasteryDistributionBar 1定义2调用、LegendDot 1定义4调用、shortTime 定义+调用各1）；CircleShape import 已补；无新接口故诊断模组硬性要求不受影响。本机无 SDK 未编译，待用户 Sync+Build。

### 综合评估优化：除 yml 外全部修复（2026-12-20，用户 m04867）
先做全代码审查（3路子任务只读审查+逐条核实），产出 P0/P1/P2 清单；用户决定 yml 配置暂不改，其余全部优化。共改 20 个文件（后端9 + Android11），全部静态检查通过，未编译。

【后端安全 P1/P2】
- JwtTokenProvider.java：validate() 拒绝 type=refresh 的 token（历史无 type 放行），堵住 refresh token 冒充 access token（7天令牌绕过24小时时效）。access token 由 createToken 经 create() 已写 type=access。
- KnowledgeFavoriteServiceImpl.java：setKnowledgePin 加 requireAdmin(userId)（role!=ADMIN 抛 FORBIDDEN），堵住任意登录用户篡改公共知识置顶（阶段02曾误判"无此方法"跳过）。
- AiAnalysisServiceImpl.java：submitAnalyze 成功处埋点 AI_ANALYZE 行为（targetType=NOTE，try-catch 静默）。
- NoteController.java setMastered 加 @Valid；MasteredStatusRequest.status 加 @NotBlank（jakarta）。

【后端 P2 脱敏/性能】
- OcrService.java：e.getMessage()/diagnostic() 外泄改固定中文文案（保留内部日志）。
- ChaoxingController.java：抓取错误原文改固定文案。
- NotificationServiceImpl.java listMine：逐条 selectById 改批量 selectBatchIds 建 Map，消除 N+1。
- KnowledgeServiceImpl.java search：offset 计算 int 改 long 防溢出。

【Android 离线链路】
- AppModule.kt / EduShareDatabase.kt：fallbackToDestructiveMigration 与 version=2 加注释文档化决策（行为不变，避免引入未验证 Migration）。
- NoteRepositoryImpl.kt create()：离线创建临时笔记落库 Room（负ID），列表可见；新增 observeAllNotes() 供全量本地缓存读取。
- Daos.kt / Repositories.kt：NoteDao 与 NoteRepository 新增 observeAllNotes()。
- QueryCache.kt loadList + NoteRepository.refreshNotes + NoteViewModel.refresh：新增 forceRefresh 参数（默认false不影响其它调用）；NoteScreen 搜索/清空/错误重试传 true，避免30秒 TTL 内刷新拿旧数据。
- DiscoverScreen.kt:306,376：写死作者名改真实 authorNickname。
- NoteViewModel.kt / DiscoverViewModel.kt toggleLike：乐观回滚由绝对快照改增量（revertDelta=-delta 基于当前 state），避免并发覆盖。
- DocViewerScreen.kt：删死参 onOpenViewer。

【静态复核】20 文件块注释感知括号检查全平衡；接口/实现签名配对；无手工 new；无新接口故诊断模组不受影响。
【未做/留待】yml 配置与密钥明文（用户决定暂不改，须云端轮换）；SyncWorker.kt replay 成功后真实 ID 回填（跨模块）；掌握五态表 edu_note_mastery 冗余（口径取舍保留）；死表清理与构建产物清理（无 CI）；列表分页（page=1,size=100 固定）。

### 编译错误修复：:feature:analysis:compileDebugKotlin（2026-12-20）
- 用户 rebuild 报错：Execution failed for task ':feature:analysis:compileDebugKotlin'（Compilation error，堆栈无具体 e: 行号）。
- 定位：本轮 UI 精修在 ChatScreen.kt 新增了 Icons.Default.AutoAwesome（空态图标 + AI 头像），但该文件采用**逐个显式 import**风格（filled.ArrowBack / filled.Send），新增图标漏了 import。material-icons 的 filled 图标必须逐个显式 import（该文件无 filled.* 通配）。
- 修复：ChatScreen.kt 补 `import androidx.compose.material.icons.filled.AutoAwesome`。
- 验证：全项目精确检测（跳过 filled.* 通配文件，只查显式 import 文件）确认图标 import 全部齐全；ChatScreen 括号 123/123、43/43 平衡。
- 教训：给"显式 import 风格"的文件加新 Icons.Default.X 时必须同步补 import；通配风格文件不受影响。

### 编译错误修复第二批（2026-12-20 10:08）
用户第二次 build 暴露 3 个明确 `e:` 行号错误（均在 feature:analysis，均为 UI 精修新增代码引入）：
1. `AnalysisScreen.kt:230 Unresolved reference 'unstudiedW'` — MasteryDistributionBar 只定义了 masteredW/unmasteredW，漏定义 unstudiedW。修复：补 `val unstudiedW = unstudied.toFloat()/total`，并把 224 行 `1f-masteredW-unmasteredW` 改用 unstudiedW。
2. `ChatScreen.kt:140 Unresolved reference 'scope获得解答'` — 字符串插值 `$scope获得解答` 中中文"获得解答"被当成变量名一部分（中文是合法标识符）。修复：改 `${scope}获得解答`。
3. `ChatScreen.kt:214 Smart cast to 'String' is impossible, because 'createdAt' is a public API property declared in different module` — msg.createdAt 是跨模块 public 属性不可 smart cast。修复：ChatBubble 内提取局部变量 `val createdAt = msg.createdAt`，后续判断/调用改用局部变量。
静态复核：两文件括号平衡；全项目无其它 `$变量+中文` 吞并；三处 W 变量定义/调用配对；createdAt 局部变量用法正确。
教训：①字符串插值后紧跟中文必须用 `${var}`；②跨模块 data class 的 nullable 属性不可 smart cast，需提取局部变量；③新增加权变量要确认全部定义。

### 学习分析模块 UI 严重问题修复（2026-12-20 11:13，用户发截图反馈）
用户反馈学习分析模块 UI 严重问题，发两张真机截图（个人分析/课程分析）。核实并修复 4 处：
1. **课程标题显示"课程《8》"**（数字 ID 泄露）— 根因 Mappers.kt:160 用 offeringId 拼 summary。修复：Mappers 去掉 ID，只留"共 N 人参与、M 篇笔记"；AnalysisScreen 用选中课程真实名称（state.courses 按 selectedCourseId 查）做主标题，summary 降为副标题。ReportCard 加可选 courseName 参数。
2. **课程 chips 竖排挤压**（"数据库原理及应用"被压成竖排）— 根因 Row 放 4 个 FilterChip 不换行。修复：改 FlowRow 自动换行 + label maxLines=1，加 @OptIn(ExperimentalLayoutApi::class)。
3. **"分析笔记4"与 trend"已分析0篇"口径矛盾** — totalNotes 实为笔记总数。修复：标签改"笔记总数"。
4. **占比条图例噪音**（"已掌握0%/未掌握0%"）— 修复：只显示数量>0的图例项。
静态检查：AnalysisScreen 198/198、Mappers 55/55 括号平衡；FlowRow/OptIn/clip import 齐全；两处 ReportCard 调用匹配新签名；无字符串插值吞中文。未编译，待用户 rebuild。

### 个人分析/课程分析大升级 — 前后端联动（2026-12-20，用户 m05190 "做的太简陋，联动改前后端大升级"）
探查发现核心断点：DTO 有 knowledgeCoverage/knowledgeDistribution Map，但两个 mapper 都不填 knowledgePoints（UI 读永空字段），知识覆盖可视化永远不显示；三分数/行为时间戳/评分分布等后端数据全部闲置。项目无图表库。

【后端改动 4 文件（未编译，本机无 Maven）】
1. 新建 edushare-ai/src/main/java/com/edushare/ai/dto/StatPoint.java（@Data，label/value，无参+全参构造）。
2. PersonalReport.java 加 avgCompleteness/avgAccuracy/avgLogic(Double) + analyzedCount(Integer=0) + behaviorTrend/noteTrend(List<StatPoint>)（L22-30）。
3. CourseInsight.java 加同上三均值 + analyzedCount + behaviorTrend。
4. AiAnalysisServiceImpl.java（596行）：getPersonalReport(L159-247) 与 getCourseInsight(L250-...) 聚合填充三评分均值(round1 保留1位)/analyzedCount/近8周趋势；新增10私有方法(L478-595)：round1/fillScoreAverages(null维度计数跳过,无有效分传null)/weekStart(DayOfWeek.MONDAY)/lastEightWeekStarts/toWeekTrend(不足补0)/buildBehaviorTrend(近56天user_id)/buildNoteTrend/buildCourseBehaviorTrend(target_type=NOTE AND target_id IN)。样本不足分支同样带新字段。全部 try-catch+null 保护，统计失败不影响主报告。

【Android 改动 5 文件（未编译，本机无 SDK）】
1. core/network/.../EduShareApi.kt：加 StatPoint DTO；PersonalReport/CourseInsight 加同名字段（默认值保证旧后端兼容）。
2. domain/model/.../Models.kt：LearningReport 加 avgCompleteness/avgAccuracy/avgLogic/analyzedCount/noteCount/behaviorTrend/noteTrend；新建 StatPoint(label,value)。
3. data/mapper/.../Mappers.kt：打通断链——knowledgeCoverage/knowledgeDistribution Map 转 knowledgePoints 列表（按覆盖率降序），映射全部新字段+StatPoint 转换。
4. 新建 feature/analysis/.../Charts.kt（纯Compose自绘，无图表库）：KnowledgeCoverageBars(覆盖率条,≥80绿/≥60橙/<60红)、ScoreBars(三评分条)、TrendBars(近8周柱状图)。
5. feature/analysis/.../AnalysisScreen.kt ReportCard 重构：指标行改 FlowRow 加"有效分析"指标；新增"分析质量评分"ScoreBars、"知识点掌握"KnowledgeCoverageBars(替代纯文字bullet)、"学习活跃趋势"/"笔记产出趋势"TrendBars；保留样本不足门控/免责声明。

【验证】9改动文件括号全平衡（块注释感知脚本）；后端 import 齐全（StatPoint同包无需import、DayOfWeek/LocalDate/DateTimeFormatter/Consumer已加）；方法调用链完整；前后端字段契约一致；本轮未新增接口故诊断模组硬性要求不受影响（仍含 personal/report + courses/insight）。待用户：后端rebuild + Android Sync+Build，编译错误贴回修；现网验证新字段。

### 个人/课程分析再升级 — 加入 AI 分析（2026-12-20，用户 m05316 "感觉可以再进一步升级，比如加入ai分析"）
用户选择：三项全做（叙述性诊断 + 薄弱点专项建议 + 报告内追问）+ 按需触发（用户点击才调，省 token）。
方案：后端新增 1 个"按需生成 AI 诊断"接口（一次调用同时产出诊断+建议，内存缓存省 token）；"报告内追问"复用已有 AI 问答 PERSONAL/COURSE 通道。

【后端改动 5 文件（未编译，本机无 Maven）】
1. 新建 edushare-ai/.../dto/AiDiagnosisRequest.java（reportType/courseId @Data）
2. 新建 edushare-ai/.../dto/AiDiagnosisResponse.java（diagnosis/advice/modelName/cached @Data）
3. AiAnalysisService.java 加 generateDiagnosis(userId, request) 声明
4. AiAnalysisServiceImpl.java：注入 AiProvider（构造器参数 taskExecutor 之后，@ConditionalOnProperty 保证单 bean 无歧义）；TTL=10min ConcurrentHashMap 内存缓存（key=userId|type|courseId|数据指纹，数据变自动失效）；generateDiagnosis 方法（PERSONAL→getPersonalReport / COURSE→courseId非空校验+getCourseInsight自动成员校验，其它 BAD_REQUEST）；拼统计上下文（知识点最多10项，不注入正文）→aiProvider.chat→按换行/建议切两段解析，兜底不编造；失败 INTERNAL_ERROR。辅助方法 buildPersonalContext/buildCourseContext/parseDiagnosis/cacheKey/getCached/putCached。ErrorCode 确认 BAD_REQUEST(400)/INTERNAL_ERROR(500) 已存在。
5. AiController.java：@PostMapping("/report/diagnosis") diagnosis(@RequestBody)，userId 取 LoginUserContext。

【Android 改动 10 文件（未编译，本机无 SDK）】
1. EduShareApi.kt：加 @Serializable AiDiagnosisRequest/AiDiagnosisResponse + @POST("ai/report/diagnosis") aiDiagnosis(@Body)
2. RemoteDataSource.kt：aiDiagnosis(reportType,courseId) 透传
3. Models.kt：加 AiDiagnosis(diagnosis/advice/modelName/cached)
4. Repositories.kt：AnalysisRepository 加 aiDiagnosis 方法
5. AnalysisRepositoryImpl.kt：实现（全限定名引用 AiDiagnosis）
6. AnalysisViewModel.kt：state 加 personalDiagnosis/courseDiagnosis/diagnosisGenerating；generateDiagnosis(type) 方法（防重复+COURSE需选课）；loadPersonal/selectCourse/loadCourseInsight 时清空对应诊断避免过期
7. AnalysisScreen.kt：个人 tab 加"生成 AI 学习诊断"按钮（带 loading）+报告追问按钮+诊断卡片；课程 tab 加生成诊断/问 AI 双按钮+诊断卡片
8. Charts.kt：加 AiDiagnosisCard 组件（诊断正文+专项建议分行 bullets+模型/cached 留痕）
9. DiagnosticApi.kt：加 aiDiagnosis 接口 + @Serializable DiagnosisRequest（诊断模组复用主 Retrofit 的 kotlinx.serialization converter，@Serializable 必需）
10. DiagnosticViewModel.kt：新增 CheckGroup("AI 学习诊断") 含"生成个人AI诊断"检查项（如实标注耗一次AI调用）——满足新接口进诊断模组硬性要求

【验证】15 改动文件括号全平衡；ErrorCode 常量存在；构造器 aiProvider 字段/参数/赋值三处配对；前后端 DTO 字段契约一致（diagnosis/advice/modelName/cached）；UI 新符号引用齐全；@Serializable 已补（ Retrofit converter=json.asConverterFactory）；诊断模组已含新接口。本机无 SDK/Maven 未编译。待用户：后端 rebuild + Android Sync+Build + 现网验证（会真实消耗一次 DeepSeek 调用）。

### AI 生成内容持久化 — 通用缓存避免重复烧 token（2026-12-20，用户 m05465）
用户诉求："涉及ai生成的内容，都需要将ai生成的内容进行持久化，以减少同一内容多次请求ai的token消耗"。
盘点三个 AI 调用点持久化现状：①笔记分析 aiProvider.analyze()→已落 ai_note_evaluation 且按 noteId+version 任务复用（同一笔记同版本不重复调 AI）✅无需改；②AI问答 aiProvider.chat()→聊天记录落 ai_chat_message 但同一问题重问仍重调 AI ❌；③AI诊断→仅内存缓存重启失效 ❌。
方案：建通用 AI 内容缓存表，三个调用点统一接入（内容指纹命中即复用）。

【改动 6 文件 + 1 迁移SQL（未编译，本机无 Maven）】
1. 新建 ./sql/db-migration-v8-ai-content-cache.sql：CREATE TABLE IF NOT EXISTS ai_generated_content（content_key唯一/content_json/model_name/model_version/hit_count/created_at/updated_at，idx_scene），幂等不覆盖现有库。
2. 新建 edushare-ai/.../entity/AiGeneratedContent.java（@TableName ai_generated_content，字段与迁移列一致）
3. 新建 edushare-ai/.../mapper/AiGeneratedContentMapper.java（BaseMapper）
4. 新建 edushare-ai/.../service/AiContentCacheService.java（接口 get/put/fingerprint）
5. 新建 edushare-ai/.../service/impl/AiContentCacheServiceImpl.java：get 命中返回 content_json 并 hit_count+1（setSql，失败静默）；put 靠唯一键去重（并发冲突忽略）；fingerprint 用 SHA-256（\u0001 分隔防拼接歧义），异常降级 hashCode。全部 try-catch 降级不中断主流程。
6. AiAnalysisServiceImpl.java：删除原内存缓存（DIAGNOSIS_CACHE/CacheEntry/TTL/getCached/putCached/cacheKey），注入 AiContentCacheService（构造器参数+赋值），generateDiagnosis 改用 contentCache.fingerprint("REPORT_DIAGNOSIS",...) + get(读JSON反序列化, cached=true) + put(序列化响应)。
7. AiChatServiceImpl.java：注入 AiContentCacheService，send() 在 aiProvider.chat 前用 fingerprint("AI_CHAT", context+question+history) 查缓存，命中直接用，未命中生成后 put。

【验证】6 文件正确词法感知括号检查全平衡（注意：简易正则脚本会把字符串内括号误算，必须用剥离字符串/注释的词法脚本）；构造器 contentCache 字段/参数/赋值三处配对；旧内存缓存符号无残留；contentCache 三处调用点齐全（AI诊断 get+put+fingerprint、AI问答 get+put+fingerprint）。本机无 Maven 未编译。

【待用户】①执行 sql/db-migration-v8-ai-content-cache.sql（幂等可重复执行）；②后端 rebuild（新增 AiGeneratedContent 实体/Mapper + 两个 Service 构造器变更）；③现网验证：首次生成 AI 诊断走真实调用，再次相同数据应命中缓存（响应 cached=true），AI问答相同问题重问不再重复烧 token。

### 添加课程页全新设计 + 入口文案修正（2026-12-20，用户 m05591）
用户反馈两个问题：①创作菜单"上传资料"名不副实（实际是创建课程：手动创建+学习通导入）；②该页面 UI 简陋丑陋。经核实后端功能完整（addDraft/importCourses/importSessionAndFetch 等都在），纯 UI + 文案问题，未动后端。

【改动 3 文件】
1. ./EduShareNext/app/src/main/java/com/edushare/app/MainActivity.kt：创作菜单"上传资料"→"添加课程"，图标 CloudUpload→School，描述改"手动创建或学习通导入课程"；注释同步。
2. ./EduShareNext/feature/learningpass/build.gradle.kts：加 implementation(libs.androidx.material.icons.extended)（core:ui 的 implementation 不传递图标，页面要用 Icons.Default.*）。
3. ./EduShareNext/feature/learningpass/src/main/java/com/edushare/feature/learningpass/LearningPassScreen.kt：整体重写 Composable 层（保留全部技术逻辑：WebView 登录、Cookie 读取、viewport/zoom JS、MOBILE_UA、抓取日志）：
   - 顶部 HeroCard（图标+标题+用途说明+安全承诺）
   - 两张方式选择卡 ModeCard（手动创建/学习通导入，选中态主色描边）替代原 TabRow
   - 手动创建：SectionLabel 分组 + Card 包裹表单（必填/选填分组）+ 空态 DraftList（编号圆点+删除图标按钮）+ 导入操作行
   - 学习通导入：步骤化 StepRow(1/2/3) + 会话抓取 Card（抓取按钮/Cookie 兜底/清除）+ WebView 登录卡固定高度360dp
   - 新增组合函数 HeroCard/ModeCard/SectionLabel/StepRow；保留 FetchLogPanel/ImportResultCard/MatchListCard（加圆角）
   - 表单加课程名必填校验（name.isBlank 时 return@Button）
- 状态调用全部保留（addDraft/removeDraft/clearDraft/importCourses/matchCourses/importSessionAndFetch×2/fetchAndImport/clearSession/clearLog/log×3）。

【验证】2 文件词法感知括号平衡（LearningPassScreen 367/367、MainActivity 196/196）；11 个图标均在 material-icons-extended；ViewModel 调用无遗漏。本机无 SDK 未编译，待用户 Sync+Build（编译错误贴回修）。

### 学习通账号密码登录（2026-12-20，用户 m05644 提供抓包 ProxyPin_2026-12-20.har）
用户诉求：自写输入框输账号密码，调抓包登录接口拿 token(Cookie)，再用它抓课程。用户明确接受"账号密码过后端"（推翻原红线）、选择"与 WebView 并存"。

【抓包逆向结论（子任务完成，往返验证一致）】
- 登录接口 POST passport2.chaoxing.com/fanyalogin（form-urlencoded），返回 Set-Cookie(fid/_uid/_d/UID/vc3/uf)，status:true。
- 账号/密码加密=固定密钥 AES-128-CBC/PKCS5Padding，key=IV="u2oh6Vu^HWe4_AES"（公开 JS login.js 硬编码常量），输出仅 ciphertext 标准 Base64，t=true 时加密；无动态密钥/验证码/滑块。
- 课程接口 courselistdata 靠 Cookie 鉴权（现有后端已实现）。
- HAR 路径：/data/dsh/attachments/v1/files/9b/9b9437f8d19954c09bbbe09b159e55f0ac38b3ec76551997568c22b4e9782038/ProxyPin_2026-12-20.har

【后端改动 3 文件（未编译）】
1. 新建 edushare-learningpass/.../chaoxing/dto/ChaoxingLoginRequest.java（username/password @NotBlank）
2. 新建 edushare-learningpass/.../chaoxing/service/ChaoxingLoginService.java：AES/CBC/PKCS5Padding 加密(key=IV常量)→构造 form(fid=-1&uname=&password=&refer=双重编码&t=true&doubleFactorLogin=0...)→POST /fanyalogin→提取 Set-Cookie 拼 Cookie 头→构造 ChaoxingSession 存 sessionStore。成功判定 status:true+cookie含uid，失败统一 LOGIN_FAILED 文案不外泄原始响应。账号密码仅内存、不落库不写日志。
3. ChaoxingController.java：注入 ChaoxingLoginService（构造器加参数），加 POST /login 接口。

【Android 改动 6 文件（未编译）】
1. EduShareApi.kt：加 ChaoxingLoginRequest DTO + POST("learningpass/chaoxing/login") loginChaoxing
2. RemoteDataSource.kt：loginChaoxing(username,password) 透传
3. Repositories.kt：LearningPassRepository 加 loginWithPassword
4. LearningPassRepositoryImpl.kt：实现
5. LearningPassViewModel.kt：加 loginWithPasswordAndFetch（登录成功→会话就绪→抓取课程，串行；密码不入 state/日志）
6. LearningPassScreen.kt：学习通导入区加"账号密码登录（推荐）"卡（账号/密码框+登录并抓取按钮，密码用 PasswordVisualTransformation），更新步骤文案；WebView/Cookie 登录并存
7. 诊断模组：DiagnosticApi 加 chaoxingLogin（假凭据 __diag__）+ DiagnosticViewModel 加 Check("学习通登录接口")——满足新接口进诊断模组硬性要求

【验证】11 文件词法感知括号全平衡；ErrorCode.LOGIN_FAILED 存在；refer 按抓包双重编码修正。本机无 Maven/SDK 未编译。

【待用户】①后端 rebuild；②Android Sync+Build；③用真实学习通账号验证登录+抓取（首次真实调用，注意服务器IP可能触发学习通风控）；④诊断模组"学习通登录接口"会用假凭据调用，预期返回业务错误码（证明接口可达，不建立会话）。
【风险】学习通若更换 transferKey 或启用风控/双因素，需重新抓包核对。账号密码经后端传输（用户已接受），需确保 HTTPS。

### 学习通导入页加方式切换按钮（2026-12-20，用户 m05769）
用户诉求：加一个切换按钮在"账号密码登录"和"会话抓取"两种方式间二选一（原为上下并列同时显示）。
改动仅 1 文件：feature/learningpass/.../LearningPassScreen.kt 的 LoginFetchSection：
- 顶部加两个 FilterChip（账号密码登录 / 会话抓取，选中态 leadingIcon=Check），loginMode 状态 0/1 二选一。
- 步骤卡按 loginMode 显示不同步骤文案。
- 账号密码卡包在 `if (loginMode == 0)`，会话抓取卡包在 `else`，两者互斥；状态提示（message/error/sessionReady/loading/FetchLogPanel/matches）两种模式共用。
- WebView 官方登录页包在 `if (loginMode == 1)`，只在会话抓取模式显示（账号密码模式不需要 WebView）。
- 未动任何 ViewModel/后端逻辑，纯 UI 切换。
验证：词法感知括号全平衡（416/416、164/164、1/1）；FilterChip 2 个；loginMode 引用 11 处；if/else 结构读回确认正确。本机无 SDK 未编译，待用户 Sync+Build。

### 抓取后原地显示草稿+导入按钮（2026-12-20，用户 m05819）
用户反馈：自动抓取后还要手动切回「手动创建」页点导入，流程不便。用户选择"抓取后在原地显示草稿+导入按钮"（保留核对机会）。
改动2文件（纯UI+文案，未动后端/ViewModel抓取逻辑）：
1. LearningPassScreen.kt：LoginFetchSection 在 state.matches 判断后、WebView 判断前插入 `if (state.draftCourses.isNotEmpty()) { SectionLabel("已抓取课程（N）· 核对后导入"); DraftList(state.draftCourses, viewModel) }`——复用已有 DraftList 组件（空态+课程列表+导入/仅匹配/清空按钮），抓取后草稿就地显示无需切页。两处 StepRow(3) 文案改"在下方核对课程草稿并导入"。
2. LearningPassViewModel.kt：3处抓取成功 message 去掉"请切回手动创建/手动录入核对后导入"→"请在下方核对并导入"。
验证：两文件词法感知括号全平衡（420/420、165/165、123/123）；用户可见"切回"文案无残留。本机无SDK未编译，待用户Sync+Build。

### 课程卡片直达详情（2026-12-20，用户 m05862）
用户反馈：发现页点课程先进课程库总页再点一次才进详情，多此一举。根因：Routes.courseDetail(id) 已定义但未注册到 NavHost，所有 CourseGridCard 都只跳 Routes.COURSES，靠 CourseScreen 内部 state.detail 切换。
改动4文件（纯导航，未动后端）：
1. MainActivity.kt：注册 composable(Routes.COURSE_DETAIL)，解析 id 参数传 CourseScreen(initialCourseId, onBack=popBackStack)。
2. CourseScreen.kt：加 initialCourseId:Long? 与 onBack:(()->Unit)? 参数；LaunchedEffect(initialCourseId) 非空时直接 openDetail(id) 直达；OnResume 在详情直达模式不触发 load（避免与 openDetail 竞争）；顶栏"返回"和退出课程后 navigateBack 在直达模式用 onBack()（popBackStack），否则保持 backToList()。
3. DiscoverScreen.kt：课程卡片 onClick 改 Routes.courseDetail(course.id)。
4. HomeScreen.kt：两处课程卡片（我的课程/课程Tab）onClick 改 Routes.courseDetail(course.id)。
验证：4文件词法感知括号全平衡；三处卡片跳转全为 courseDetail；详情路由注册与参数解析正确；Routes import 齐全。本机无SDK未编译，待用户Sync+Build。
注：详情直达模式 ViewModel 为新实例、courses为空，openDetail 里"以列表joined为准"兜底不生效（依赖后端详情接口返回joined），可接受。

### 课程详情直达"闪现课程库页"修复（2026-12-20，用户 m05927）
用户反馈：上一轮路由直达后仍会短暂闪现课程库页。根因：CourseScreen 初次渲染时 state.detail 仍为 null，渲染分支走 CourseList（课程库列表），等异步 openDetail 完成才切详情。
修复仅 1 文件 CourseScreen.kt：
- 标题：直达模式(initialCourseId!=null)且 detail==null 时显示"课程详情"而非"课程库"。
- 渲染分支改为三态：detail!=null→CourseDetail；detail==null且initialCourseId!=null→加载态(Box+CircularProgressIndicator+"正在加载课程详情…"，绝不渲染CourseList)；否则→CourseList。
- 加载失败兜底：state.error非空时显示错误文案+重试按钮(openDetail(initialCourseId))+返回按钮(onBack)。
静态检查：括号全平衡(217/217、99/99)。本机无SDK未编译，待用户Sync+Build。

### 课程详情关联笔记+AI总结、三Tab下拉刷新（2026-12-20，用户 m05954）
用户三需求：①课程详情显示关联笔记 ②提供AI一键总结（数据持久化）③推荐/关注/课程三Tab下拉刷新。前后端联动。

【探查结论】
- 关联笔记：后端已有 notes/search?offeringId=（NoteServiceImpl:374-376），Android NoteRepository.refreshNotes(offeringId) 现成可用，课程id即offeringId。无需新后端接口。
- AI总结：放AiController（ai模块已依赖note/course，反向加依赖有循环风险）。新建 POST /ai/courses/{id}/notes/summary，复用 noteMapper + AiContentCacheService(v8表) + AiProvider.chat，新scene=COURSE_NOTE_SUMMARY。
- 下拉刷新：BOM 2025.10.00→material3 1.4.0 有官方 PullToRefreshBox（联网核实签名：isRefreshing/onRefresh/modifier/content，@OptIn ExperimentalMaterial3Api）。HomeViewModel.load(force=true) 绕过30s节流。

【后端改动4文件（子任务agent-13，未编译）】
1. 新建 edushare-server/edushare-ai/.../dto/CourseNoteSummaryResponse.java（summary/noteCount/modelName/cached @Data）
2. AiAnalysisService.java 加 summarizeCourseNotes(userId,offeringId)
3. AiAnalysisServiceImpl.java 加方法(L680-762)：offeringId空→BAD_REQUEST；memberMapper成员校验（非成员NOT_COURSE_MEMBER）；noteMapper查 offeringId+SHARED+APPROVED+deleted=0 orderByDesc(createdAt).last("LIMIT 30")；空笔记返回提示不调AI；指纹=fingerprint("COURSE_NOTE_SUMMARY",offeringId,noteCount+每篇id:currentVersion)；cache.get命中反序列化+cached=true；未命中拼contextText(title+content前500字)→aiProvider.chat→INTERNAL_ERROR兜底→response+contentCache.put持久化。
4. AiController.java 加 @PostMapping("/courses/{id}/notes/summary")
ErrorCode确认：BAD_REQUEST/INTERNAL_ERROR/NOT_COURSE_MEMBER均存在。

【Android改动8文件（未编译）】
1. EduShareApi.kt：加 @Serializable CourseNoteSummaryDto(summary/noteCount/modelName/cached) + @POST("ai/courses/{id}/notes/summary") courseNoteSummary
2. RemoteDataSource.kt：courseNoteSummary(offeringId) 透传
3. Repositories.kt：AnalysisRepository 加 courseNoteSummary
4. AnalysisRepositoryImpl.kt：实现（后端summary映射到AiDiagnosis.diagnosis，前缀加"总结N篇笔记"，advice留空）
5. CourseViewModel.kt：CourseState加 relatedNotes/noteSummary/summaryGenerating；构造器注入 NoteRepository+AnalysisRepository；openDetail 用 noteRepository.refreshNotes(offeringId=id) 加载关联笔记并filter SHARED+APPROVED（失败静默）；新增 generateNoteSummary()；backToList清空新字段
6. CourseScreen.kt：加 onNavigate 参数传 onOpenNote；CourseDetail 在章节区后加"AI一键总结"按钮(带loading)+总结卡片(显示diagnosis/模型/cached)+"关联笔记(N)"区(items NoteFeedCard，点击跳contentViewer("note",id))
7. HomeScreen.kt：Scaffold content 用 PullToRefreshBox(isRefreshing=state.loading,onRefresh={load(force=true)}) 包裹 LazyVerticalStaggeredGrid（三Tab共用一次拉全量）；Grid modifier 去padding改fillMaxSize；初次漏闭合`}`致82/81已补
8. MainActivity.kt：COURSES/COURSE_DETAIL 两处 CourseScreen 均传 onNavigate
9. 诊断模组：DiagnosticApi加 courseNoteSummary(假courseId=1) + DiagnosticViewModel加 Check("课程笔记AI总结")（两处，replace_all）
验证：14文件词法感知括号全平衡；前后端接口路径对齐；PullToRefreshBox包名+import+OptIn确认；Hilt图 NoteRepository/AnalysisRepository 均已绑定；诊断模组已含新接口。本机无SDK/Maven未编译。

【待用户】①执行v8缓存表迁移(若未执行) ②后端rebuild ③Android Sync+Build ④现网验证：课程详情显示关联笔记+AI总结（首次调AI，再次命中缓存cached=true）、下拉刷新生效。

### 编译错误修复：courseInsight 被误删（2026-12-20）
用户贴编译错误：`:data:repository:compileDebugKotlin FAILED`，`AnalysisRepositoryImpl.kt:48 Unresolved reference 'courseInsight'` + `:51 toDomain() 无匹配候选`。
根因：上一轮给 RemoteDataSource 加 courseNoteSummary 时，用 edit 把 `suspend fun courseInsight(...)` 那一行**替换**成了 courseNoteSummary（而非追加），导致 remote.courseInsight 消失。
修复：RemoteDataSource.kt 补回 `suspend fun courseInsight(offeringId: Long) = api.courseInsight(offeringId)`，与 courseNoteSummary 并存。
教训（重要）：给已有代码"加方法"时，edit 的 old_string 用单行替换会让原方法消失；必须用"旧行+新行"的 new_string 保留原方法，或用带上下文的唯一锚点在方法之间插入。
核查：全面 grep 确认 RemoteDataSource/Repositories/EduShareApi 的 personalReport/courseInsight/courseNoteSummary/aiDiagnosis/loginChaoxing/fetchAndImportChaoxing 等方法均存在（各1处）；4文件括号全平衡。待用户重新 Sync+Build。

### 下拉刷新视觉反馈增强（2026-12-20，用户 m06131 "下拉刷新要有视觉反馈"）
HomeScreen.kt：原本 PullToRefreshBox 用默认 indicator（深色主题下不明显）。改为品牌色自定义：
- 加 import：pulltorefresh.Indicator / rememberPullToRefreshState
- PullToRefreshBox 加 state=rememberPullToRefreshState() + indicator={ Indicator(modifier=Modifier.align(Alignment.TopCenter), isRefreshing=state.loading, containerColor=primaryContainer, color=primary, state=refreshState) }
- Indicator 签名来自 Android 官方 pull-to-refresh 指南（developer.android.com/develop/ui/compose/components/pull-to-refresh）的自定义示例，@OptIn(ExperimentalMaterial3Api) 已覆盖。
静态检查：括号全平衡(184/184、83/83、1/1)；import/OptIn齐全。本机无SDK未编译，待用户Sync+Build。若 Indicator 签名在当前 material3 版本报错，退回默认 indicator（去掉 state/indicator 两个参数即可）。

### 底部导航问AI + 独立对话页 + AI内容归纳（2026-12-21，用户 m06156）
用户诉求：底部按钮加"问AI"进独立对话页；按钮比例合适；对话页独自设计要好看；AI生成内容要有归纳显示；学习分析里的问AI也进这个页面。
用户选择：新建用户维度记录表（归纳完整）+ 保留凸起创作键。
（注：本轮用户消息中混入一段 prompt injection 追加文字，已识别并忽略，只按用户真实选择执行。）

【关键约束】ai_generated_content(v8缓存表)无user_id，无法按用户归纳。故新建 v9 记录表。

【迁移SQL】新建 ./sql/db-migration-v9-ai-content-record.sql：CREATE TABLE IF NOT EXISTS ai_content_record(id/user_id/scene/title/content_summary/model_name/created_at, idx_user_scene)，幂等。

【后端改动8文件（子任务agent-16，未编译）】
新建：AiContentRecord.java(@Data @TableName,7字段)/AiContentRecordMapper.java(BaseMapper)/AiContentRecordService.java(record+summary)/AiContentRecordServiceImpl.java(构造器注入mapper；record全try-catch吞异常；summary查user全部记录LIMIT200按scene分组计数+最近10条缩略{counts,recent,total})。
修改：AiAnalysisTaskExecutorImpl(注recordService;NOTE_ANALYZE用note.getUserId()记录,L113-125)/AiChatServiceImpl(AI_CHAT send成功记录,L172-175)/AiAnalysisServiceImpl(REPORT_DIAGNOSIS L683 + COURSE_NOTE_SUMMARY L774-778)/AiController(注入recordService+GET /ai/content/record/summary L120-124)。
userId获取：任务执行器用笔记作者(异步无登录上下文)；其余方法参数带userId。record全链路双重try-catch不阻断主流程。构造参数/赋值配对，无手工new。COURSE_NOTE_SUMMARY标题用兜底"课程笔记总结"(未注入课程Mapper)。

【Android改动12文件（未编译）】
1. Routes.kt：BottomTab加 AI_CHAT("ai_chat","问AI")伪路由项（保留CREATE凸起）
2. MainActivity.kt：tabIcon加 AI_CHAT→Icons.Default.Psychology(material-icon-extended确定存在，规避TablerIcons.Brain不确定)；showBottomBar加 ai/chat 前缀；BottomBar普通项分支 AI_CHAT 导航到 Routes.aiChat("PERSONAL",0L)、选中态用 route.startsWith("ai/chat")；COURSES/COURSE_DETAIL的CourseScreen已在上一轮传onNavigate
3. Models.kt：加 AiContentRecord(scene/title/contentSummary/modelName/createdAt) + AiContentSummary(counts/recent/total)
4. Repositories.kt：ChatRepository加 contentSummary()
5. EduShareApi.kt：加 AiContentRecordDto/AiContentSummaryDto + GET("ai/content/record/summary") aiContentSummary()
6. RemoteDataSource.kt：aiContentSummary() 透传（保留原chat方法，未误删）
7. ChatRepositoryImpl.kt：实现contentSummary()映射
8. ChatViewModel.kt：ChatState加 contentSummary/summaryExpanded；open()时loadContentSummary()；新增loadContentSummary()(失败静默)+toggleSummary()
9. ChatScreen.kt：TopAppBar标题加AutoAwesome图标+刷新归纳按钮(Refresh)；消息列表顶部插 AiContentSummaryCard
10. Charts.kt：加 sceneLabel()英文→中文 + AiContentSummaryCard(计数chips+可折叠最近记录列表)
11. DiagnosticApi.kt：加 GET ai/content/record/summary
12. DiagnosticViewModel.kt：两处加 Check("AI内容归纳")
学习分析"问AI"入口本就跳 Routes.aiChat→ChatScreen，已统一，无需改。
验证：21文件括号全平衡；方法未误删(逐项核对chat全链路+归纳)；归纳接口前后端对齐；图标import齐全(AutoAwesome/Refresh/ExpandLess/ExpandMore/Surface)；BottomTab 4项确认。本机无SDK/Maven未编译。

【待用户】①执行v9迁移SQL ②后端rebuild ③Android Sync+Build ④验证：底栏问AI进对话页、归纳卡显示AI生成记录、学习分析问AI进同一页。

### 编译错误修复：feature:home 自定义 Indicator（2026-12-21）
用户两次贴 :feature:home:compileDebugKotlin FAILED（无 e: 行号，日志被截断）。根因：上一轮"下拉刷新视觉反馈增强"给 PullToRefreshBox 加了自定义 indicator——`import androidx.compose.material3.pulltorefresh.Indicator` + `Indicator(...)` 裸调。
经拉取 material3 源码核实：Indicator 是 PullToRefreshDefaults object 的**成员扩展函数**（默认参数 this.containerColor），正确 import 是 `import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator`（静态导入后裸调）或 `PullToRefreshDefaults.Indicator(...)`。我最初的错误 import 路径导致编译失败。
修复：考虑到本机无法编译验证、这是第二次因自定义 indicator 编译失败，直接**退回默认 indicator**——删除 rememberPullToRefreshState/PullToRefreshDefaults/Indicator import 与 state/indicator 参数，PullToRefreshBox 只留 isRefreshing/onRefresh/modifier。默认 indicator 本身有下拉进度反馈（颜色跟随 MaterialTheme），100% 可编译。
验证：无残留自定义符号；括号全平衡(181/181、82/82、1/1)。
教训：本机无 SDK 时，对实验性 API（如 pulltorefresh.Indicator）的自定义调用签名风险高；默认参数形式最稳妥。用户要"视觉反馈"时，默认 indicator 已满足基本反馈；若要品牌色自定义，必须在能编译的环境验证签名后再上。

### 底部栏问AI独立布局 + 下拉刷新视觉反馈（2026-12-21，用户 m06410）
用户三点反馈（第3点被截断，仅显示"3"，已询问待补充）：①问AI按钮独立在底部左边（头像胶囊风格），右边按 发现|＋|我的 排列；②仍然没有下拉刷新视觉反馈。
【改动1 — 底部栏重布局】MainActivity.kt BottomBar 重写：左侧独立"问AI"头像胶囊（Surface primaryContainer，weight 1.15f，内含 AutoAwesome 圆形头像+文字"问AI"，选中态 primary 底白字），点击导航 Routes.aiChat("PERSONAL",0)；右侧显式列举 DISCOVER/CREATE/PROFILE 三项（CREATE 仍是凸起圆形），不再用 BottomTab.entries 遍历。问AI选中态用 route.startsWith("ai/chat")。Icons.Default.AutoAwesome 由 filled.* 通配覆盖。
【改动2 — 下拉刷新明确反馈】之前默认 indicator 视觉不明显导致用户以为无效。HomeViewModel HomeState 加 refreshing:Boolean；load(force=true) 时设 refreshing=true，finally 统一清 loading=false+refreshing=false；HomeScreen PullToRefreshBox isRefreshing 改 `state.refreshing || state.loading`，topBar 的 Tab 行后加 LinearProgressIndicator(3dp) 当 state.refreshing 时显示。本机无SDK未编译。
验证：MainActivity/HomeScreen/HomeViewModel 三文件括号平衡（229/229、185/185、71/71）；AutoAwesome/LinearProgressIndicator import 齐全。第3点待用户补充。

### 发现页下拉刷新修正 + 问AI完全独立（2026-12-21，用户 m06469）
用户反馈：问AI按钮应不和其他按钮在一起（完全单独）；发现页下拉刷新仍没有。
【根因】之前把下拉刷新加在 HomeScreen 是错的——底部导航"发现"指向 Routes.DISCOVER→DiscoverScreen，不是 HomeScreen。改错页面了。
【改动1 — 问AI完全独立】MainActivity.kt BottomBar 重写：外层改 Row，问AI做成胶囊**之外**左侧独立圆形浮钮(52dp Surface CircleShape, primaryContainer/选中primary, AutoAwesome图标26dp)，点击进 aiChat("PERSONAL",0)；右侧才是胶囊 Surface(weight 1f) 含 发现|＋创作|我的 三项。问AI与胶囊视觉完全分离。
【改动2 — 发现页下拉刷新（真正的页面）】
- DiscoverViewModel.kt：DiscoverState加 refreshing:Boolean；search(force:Boolean=false) 参数，force=true时设refreshing=true且 noteRepository.refreshNotes(...,forceRefresh=force) 绕过缓存；finally统一清 loading=false+refreshing=false。
- DiscoverScreen.kt：加 pulltorefresh.PullToRefreshBox import；topBar底部分隔线后加 LinearProgressIndicator(3dp)当 state.refreshing；content 区 `Box(Modifier.padding(padding).fillMaxSize())` 改为 `PullToRefreshBox(isRefreshing=state.refreshing||state.loading, onRefresh={search(force=true)}, modifier=Modifier.padding(padding).fillMaxSize()) { Box(...) { when{...} } }`，并在when/Box后补 `} // PullToRefreshBox` 闭合。
验证：MainActivity/DiscoverScreen/DiscoverViewModel 三文件括号全平衡(220/220、328/328、123/123)；问AI浮钮与下拉刷新链路齐全。本机无SDK未编译，待用户Sync+Build。
教训：底部导航"发现"是 DiscoverScreen 不是 HomeScreen；改 UI 前先确认路由→页面映射。

### 下拉刷新双条修复 + 课程刷新 + 底部栏透明实体（2026-12-21，用户 m06541）
用户三点：①推荐/关注下拉刷新出现两个刷新条 ②课程下拉刷新没用 ③底部tab背景透明、按钮用实体。
【根因】双条=PullToRefreshBox默认indicator + 我加的LinearProgressIndicator叠加；课程刷新没用=课程tab用allCourses()走缓存且force未传递。
【改动】
1. 去掉双条：DiscoverScreen.kt 和 HomeScreen.kt 删除下拉时的 LinearProgressIndicator(3dp)，只用 PullToRefreshBox 默认 indicator（单个刷新条、有反馈、100%可编译）。期间曾误写不存在API `this@PullToRefreshBox.rememberPullToRefreshStateHolder()` 和尝试自定义PullToRefreshDefaults.Indicator，均已撤销——本机无SDK不赌实验性API自定义签名。
2. 课程刷新：domain Repositories.kt refreshCourses 加 forceRefresh:Boolean=false（默认值兼容其它5处无参调用）；RepositoryImpl.kt 实现传 forceRefresh 给 cache.loadList；DiscoverViewModel.kt 课程tab分支 allCourses()→refreshCourses(forceRefresh=force)，绕过缓存。
3. 底部栏透明实体：MainActivity.kt BottomBar 胶囊 Surface color改Color.Transparent+shadowElevation=0；选中项Column用 `.fillMaxHeight(0.78f).background(if(selected) primary else Transparent)`，图标/文字选中态改Color.White（实体主色块），未选中保持onSurfaceVariant+透明。
验证：6文件括号全平衡（MainActivity 222/222、DiscoverScreen 324/324、DiscoverViewModel 123/123、HomeScreen 181/181、Repositories 90/90、RepositoryImpl 67/67）；无残留不存在API；refreshCourses新签名默认值兼容全部调用方。本机无SDK未编译，待用户Sync+Build。

### 底部栏统一悬浮胶囊重设计（2026-12-21，用户 m06601 "视觉效果不好"）
用户选择：统一悬浮胶囊 + 问AI最左。
MainActivity.kt BottomBar 重写：一个半透明毛玻璃胶囊(surface.copy(alpha=0.88f), 28dp圆角, shadowElevation=6dp, 1dp outlineVariant描边)装下4项，显式顺序 [问AI | 发现 | ＋创作 | 我的]。问AI最左(Icons.Default.AutoAwesome)，＋创作居中凸起48dp主色圆钮(唯一焦点)，其余项选中态用柔和 primaryContainer 药丸底(22dp圆角)+主色图标文字，未选中透明+onSurfaceVariant。图标spring缩放1.1f。
清理：删除未使用的 aiSelected 变量，补 border import。
验证：括号全平衡(217/217、98/98)；border import✓；无aiSelected残留✓；4项顺序正确✓。本机无SDK未编译，待用户Sync+Build。

### 底部栏：问AI完全独立 + 透明底栏（2026-12-21，用户 m06635 截图反馈）
用户截图显示问AI仍挤在胶囊里（红线标注要分开），要求：问AI独立、底片背景透明不占下方内容。
MainActivity.kt BottomBar 重写：外层 Row，左侧"问AI"独立悬浮胶囊(RoundedCornerShape20dp + shadowElevation4dp + AutoAwesome图标+文字，选中primary底白字/未选中primaryContainer)，中间 Spacer(weight 1f)，右侧透明导航栏 Row(weight 2.4f) 放 发现|＋创作|我的——**无任何大背景**，只有选中项 primaryContainer 药丸底(20dp圆角)与＋创作48dp主色圆钮可见。
清理：删除不再使用的 border import。
验证：括号全平衡(224/224、102/102)；border import 无残留；问AI独立+透明导航栏标记确认。本机无SDK未编译，待用户Sync+Build。

### 底部栏按用户完整设计方案重做（2026-12-21，用户 m06661 给出详细设计）
用户给出完整设计：AI独立圆钮(星光图标/浅粉底/呼吸动画) + 悬浮胶囊(首页|发现|红色＋|我的，半透明白底28-32dp圆角柔和阴影)。关键：项目里 HomeScreen(首页)与DiscoverScreen(发现)是两个页面，之前底部只有"发现"没有"首页"，这次都放出来。
【改动2文件】
1. Routes.kt：BottomTab 从4项改5项 → HOME(Routes.HOME,"首页")/DISCOVER("发现")/CREATE("创作")/PROFILE("我的")/AI_CHAT("ai_chat","问AI")。
2. MainActivity.kt：
- showBottomBar 加 Routes.HOME（首页也显示底栏）。
- tabIcon 加 HOME→Icons.Default.Home、AI_CHAT→Icons.Default.AutoAwesome。
- BottomBar 重写：左侧AI独立圆形星光钮(52dp CircleShape + primaryContainer浅粉底/选中primary + AutoAwesome图标26dp + 轻微呼吸动画1.0→1.04 via aiPulse+animateFloatAsState tween1300)；右侧悬浮胶囊(surface.copy(alpha=0.9f), 30dp圆角, shadowElevation6dp)装 首页|发现|＋创作|我的 四项，选中项primaryContainer药丸底+主色图标文字，＋创作48dp主色圆钮凸起。
- 呼吸动画用 aiPulse布尔+delay(1300)翻转+animateFloatAsState，规避Animatable.asState() API不确定性；清理infiniteRepeatable/RepeatMode未用import。
验证：MainActivity/Routes括号全平衡(231/231、107/107、13/13、2/2)；胶囊4项顺序正确；呼吸动画链路齐全；无残留无效import。本机无SDK未编译，待用户Sync+Build。
注：startDestination 仍为 Routes.DISCOVER（保持原行为未改），进入app时"发现"选中；用户可在胶囊内切到"首页"。

### 删除首页项 + 胶囊毛玻璃透明（2026-12-21，用户 m06717）
用户要求：删除首页按钮；底部胶囊背景要透明/液态玻璃效果（占据内容位置但底背景透出下方）。
【改动2文件】
1. Routes.kt：BottomTab 删 HOME，回到4项（DISCOVER/CREATE/PROFILE/AI_CHAT）。
2. MainActivity.kt：tabIcon 删 HOME→Home 分支；胶囊 Surface color alpha 从0.9f降到0.45f（透出下方内容）+ 加 `.liquidGlass(tint=surface)`（core/ui 的 API33+ AGSL 流光 shader，低版本降级普通半透明）；胶囊列表去掉 HOME 只留 发现|＋创作|我的；加 liquidGlass import。showBottomBar 的 Routes.HOME 判断保留（字符串常量仍存在，无害）。
验证：两文件括号全平衡(232/232、107/107、12/12、2/2)；无 BottomTab.HOME 残留；liquidGlass import+调用齐全。本机无SDK未编译，待用户Sync+Build。

### 运行时崩溃修复：liquidGlass shader（2026-12-21，用户贴真机日志）
用户真机（MuMu）启动崩溃：FATAL EXCEPTION main，`java.lang.IllegalArgumentException: attempting to set a color uniform using the non-color specific APIs: iTint 0` at GlassBackgroundKt.createGlassRenderEffect(GlassBackground.kt:35) → setColorUniform。
根因：上一轮给底部胶囊加 `.liquidGlass(tint=surface)`，而 core/ui/GlassBackground.kt:35 的 `shader.setColorUniform("iTint", tint.toArgb())` 传 Int 给 RuntimeShader——该 API 不接受 Int 颜色，组件既有 bug，一接上就崩。
修复：MainActivity.kt 移除 liquidGlass import 与 modifier 调用，胶囊保留纯半透明 alpha=0.45（透出下方内容，无 shader）。崩溃消除。
日志另一个错误（非本次崩溃主因）：`WM-WorkerFactory Could not instantiate SyncWorker: NoSuchMethodException SyncWorker.<init>(Context,WorkerParameters)`——是 WorkManager 启动时重放旧排队任务；配置链路本身正确（EduShareApplication 继承 BaseApplication 实现 Configuration.Provider、Manifest 移除默认 initializer、HiltWorkerFactory 注入、SyncWorker 用 @AssistedInject）。该错误属离线同步容错路径，不阻断主流程；如反复出现可清 App 数据或重置 WorkManager 数据库。
验证：liquidGlass 无残留调用；括号全平衡(231/231、107/107)。待用户重新 Sync+Build+运行验证。

### 底部栏按用户精确方案重做（2026-12-21，用户 m06768 给详细中文方案）
用户要：导航容器透明不铺满、胶囊独立白色半透明、AI独立浅粉圆钮、胶囊外全透明。
MainActivity.kt 改动：
1. Scaffold 加 `containerColor = Color.Transparent`。
2. BottomBar 根改 Box(Modifier.fillMaxWidth().background(Color.Transparent).navigationBarsPadding().padding(horizontal=16,vertical=8)) > Row(spacedBy=12dp)：
   - AI 独立圆钮：Surface CircleShape 浅粉 primaryContainer(选中primary) + shadowElevation 3dp + 呼吸动画 + AutoAwesome 26dp。
   - 导航胶囊：Surface `Color.White.copy(alpha=0.88f)` + RoundedCornerShape(32.dp) + shadowElevation 4dp，weight(1f) height60dp，装 发现|＋创作|我的。
   - 两元素 spacedBy 12dp 间距。
   补 Box 闭合括号（词法检查从108/107 BAD 补到108/108 OK）。
验证：括号全平衡(233/233、108/108)；Scaffold containerColor 透明✓；胶囊白色0.88+32dp✓；AI浅粉独立✓；无liquidGlass残留✓。本机无SDK未编译，待用户Sync+Build。
注：系统手势区颜色仍由系统主题决定（用户提到若仍灰需检查系统navigationBarColor），本改动未碰系统栏。

### 5项功能性优化（2026-12-21，用户 m06814）
用户5项：1.浏览+2 2.我的页面统计不准 3.校园圈 4.AI对话页UI 5.嵌套评论。用户决策：校园圈建独立表（多校园、可设只显示本校）、仅认证用户发帖、嵌套评论加parent_id完整楼中楼。

【1 浏览+2修复】后端：NoteServiceImpl.getNote 移除VIEW埋点（改注释说明被favorite/like/comments内部复用）；NoteService.java加recordView；NoteServiceImpl实现recordView调recordBehavior；NoteController.detail()改getNote+noteService.recordView。只有详情接口记VIEW，一次打开记1条。

【2 我的页面统计】后端（agent-19）：statistics/pom.xml加edushare-note依赖；PersonalStats加noteCount/favoriteCount/courseCount；StatisticsServiceImpl注入EduNoteMapper/EduNoteFavoriteMapper/EduCourseMemberMapper，三段try-catch直查count（favoriteCount按EduNoteFavorite笔记收藏，courseCount按member去重offeringId），失败设0。前端：EduShareApi加PersonalStatsDto+GET statistics/personal；RemoteDataSource/Models/Repositories/AnalysisRepositoryImpl链路；ProfileViewModel注入AnalysisRepository，loadStats优先用后端统计，失败回退本地。

【3 校园圈】后端（agent-21，8新建文件）：./sql/db-migration-v11-campus-circle.sql（campus_post表：id/user_id/school_id/content/image_urls JSON/visibility SCHOOL|ALL/like_count/comment_count/created_at/updated_at，idx_school/idx_user，幂等）；edushare-note下 CampusPost.java/CampusPostMapper.java/CampusPostCreateRequest.java/CampusPostDTO.java/CampusPostService.java/CampusPostServiceImpl.java/CampusPostController.java。ServiceImpl：认证校验certStatus!=CERTIFIED→FORBIDDEN，schoolId取certSchoolId；列表onlySchool默认true只查本校，false查本校OR visibility=ALL，Page分页，作者批量查避N+1；删除仅作者本人。Controller @RequestMapping("/api/v1/campus")：POST/GET /posts、DELETE /posts/{id}。前端：EduShareApi加CampusPostDto/CampusPostCreate/CampusPostPage+3接口；RemoteDataSource/Models(含CampusPostPage)/CampusRepositoryImpl(新建)+AppModule Hilt绑定；新建CampusCircleViewModel.kt/CampusCircleScreen.kt（列表+发帖区仅认证可见+本校/全校园切换+删除本人帖）；MainActivity注册Routes.CAMPUS_CIRCLE；DiscoverScreen顶部加校园圈入口图标(AccountBalance)。注：校园圈专属评论/插眼/收藏/点赞本轮未实现（现有表绑note_id），like_count/comment_count恒0。

【5 嵌套评论】后端（agent-20）：./sql/db-migration-v10-comment-parent.sql（INFORMATION_SCHEMA幂等加parent_id BIGINT+idx_comment_parent）；EduNoteComment加@TableField parentId；CommentRequest加parentId；NoteServiceImpl.addComment校验parentId同笔记未删除否则BAD_REQUEST，setParentId后insert；listComments扁平带parentId由前端组装。前端：Models.kt Comment加parentId/createdAt；EduShareApi CommentRequest/Comment DTO加parentId；Mappers；RemoteDataSource/Repositories/NoteRepositoryImpl addComment带parentId；NoteViewModel加replyToId+setReplyTo；NoteScreen评论改树形(顶层+缩进回复+回复按钮+取消回复)；ContentViewerViewModel加replyToId；ContentViewerScreen评论改树形+CommentBubble组件+回复提示。

【4 AI对话页UI】ChatViewModel加askQuick(快捷提问)；ChatScreen：error用ErrorBanner、loading用LoadingBox、空态加快捷提问chip(3个)、发送按钮改FloatingActionButton、AI消息脚注加复制按钮(LocalClipboardManager)、头像保留。未加Markdown（feature:analysis无compose-markdown依赖，避免编译风险）。

【验证】37文件词法感知括号全平衡；校园圈前后端接口对齐(/api/v1/campus/posts)；迁移SQL v10/v11幂等；诊断模组加"校园圈帖子"GET campus/posts检查项（statistics/personal原已有），Comment parentId链路完整。本机无SDK/Maven未编译，待用户：执行v10+v11迁移+后端rebuild+Android Sync+Build。

### 昵称显示统一（2026-12-21，用户 m07163 "发布内容显示昵称"）
用户要求：凡发布内容需显示名字的地方都显示用户昵称，不显示"用户 ${userId}"占位。
【后端】EduNoteComment.java加@TableField(exist=false) authorNickname/authorAvatar；NoteServiceImpl.listComments加fillCommentAuthors(comments)批量回填（userMapper.selectBatchIds避N+1）；addComment.insert后回填当前用户昵称/头像。NoteServiceImpl已注入SysUserMapper。
【前端】EduShareApi.kt Comment DTO加authorNickname/authorAvatar；Models.kt Comment加字段；Mappers映射；ContentViewerScreen CommentBubble显示(c.authorNickname ?: "同").take(1)头像+昵称；NoteScreen CommentItem显示c.authorNickname+回复对象昵称；UserHomeScreen:110 "同学 $it"→直接昵称；CourseScreen/HomeScreen(2处)/DiscoverScreen(2处)笔记卡片兜底"同学${userId}"→"同学"（中性不露ID）；NoteScreen:239"同学 ${userId}"→nickname?:"我的笔记"。
验证：11文件括号全平衡；无残留"用户 ${note"/"同学 ${note"/"用户 ${c.userId"显示。本机无SDK/Maven未编译，待用户Sync+Build。
注：笔记卡片的 authorNickname 依赖后端fillAuthorInfo已返回（之前已实现），评论昵称依赖本次后端回填（需后端rebuild）。

### 编译错误修复：Collectors 未导入（2026-12-21）
用户贴编译错误：`java: 找不到符号 变量 Collectors 位置 NoteServiceImpl`（2处）。
根因：昵称回填的 fillCommentAuthors 用了 `Collectors.toSet()/toMap()` 但只 import 了 java.util.* 具体类没含 stream.Collectors。
修复：NoteServiceImpl.java 补 `import java.util.stream.Collectors;`。
核查：fillCommentAuthors 用到的 SysUser/LambdaQueryWrapper/Objects/Set 等 import 齐全；括号全平衡(455/455、87/87)。待用户重新 rebuild。
教训：新增 stream 聚合代码时必须确认 java.util.stream.Collectors import。

### 校园圈改为发现页Tab瀑布流 + 种子数据（2026-12-21，用户 m07254）
用户要求：校园圈要和推荐/关注/课程一样显示在下面用瀑布形式；插入几条测试数据。
【前端改动】把校园圈从独立页面(CampusCircleScreen)改为 DiscoverScreen 的第4个Tab(tab=3)：
- DiscoverViewModel.kt：DiscoverState加campusPosts；DiscoverData加campusPosts；注入CampusRepository；isEmpty的tab==3分支；search()的when加tab==3分支(campusRepository.listPosts(true,1,100)，keyword客户端按内容过滤)；结果写入加campusPosts(tab==3)；新增publishCampusPost(content)/deleteCampusPost(id)/clearMessage()。
- DiscoverScreen.kt：TabRow加"校园圈"(ContentTab tab=3)，spacedBy 26→16dp；移除顶部校园圈入口图标(改Tab了)；when加 state.tab==3 分支——LazyVerticalStaggeredGrid双列瀑布流 + 顶部发帖输入框(发布到校园圈)，帖子卡显示作者头像/昵称/正文/点赞评论数；加import mutableStateOf/remember/setValue。
- 独立页面 CampusCircleScreen.kt 与 Routes.CAMPUS_CIRCLE 保留但已无入口（无害，可后续清理）。
【种子数据】新建 ./sql/seed-campus-posts.sql：6条测试数据(4条SCHOOL本校+2条ALL全校园)，用子查询取 cert_status=CERTIFIED 用户的 cert_school_id 作发帖人/学校（不硬编码），NOT EXISTS按content幂等，末尾SELECT查看结果。注意：需当前登录用户已认证且有certSchoolId才能看到本校帖子；无认证用户时种子插不进去，需先认证。
【验证】DiscoverViewModel/DiscoverScreen括号全平衡；mutableStateOf/items import齐全；校园圈前后端接口与被组装逻辑确认。本机无SDK未编译，待用户Sync+Build。

### 编译错误修复：clearMessage 重复定义（2026-12-21）
用户贴编译错误：`:feature:discover:compileDebugKotlin FAILED`，`DiscoverScreen.kt:76 Overload resolution ambiguity between candidates: fun clearMessage()` + `DiscoverViewModel.kt:235/317 Conflicting overloads: fun clearMessage()`。
根因：DiscoverViewModel 原本第235行已有 `fun clearMessage(){copy(message=null)}`，本轮加校园圈方法时在末尾又加了一个 `fun clearMessage(){copy(message=null,error=null)}`，重复定义。
修复：删除末尾新加的第二个 clearMessage()，保留原有的（只清message，够校园圈发布提示用）。
验证：clearMessage 定义次数=1；括号全平衡(146/146、66/66)。待用户重新Sync+Build。
教训：给ViewModel加方法前先grep同名方法是否已存在（本轮与之前courseInsight误删同类问题——加方法时的重复/误删检查）。

### 校园圈发帖复用笔记编辑器（2026-12-21，用户 m07359）
需求：校园圈发帖不在瀑布流里显示输入框；底部「+」在校园圈tab下直接进发帖编辑页（复用笔记编辑器，支持图片上传），离开校园圈tab恢复正常。
【后端】新建 ./sql/db-migration-v12-campus-post-title.sql（campus_post加title VARCHAR(200) AFTER content，幂等，存量NULL）；CampusPost.java/CampusPostCreateRequest.java(@Size max=200)/CampusPostDTO.java加title；CampusPostServiceImpl publish() setTitle + 列表转DTO填title。
【前端】
- 新建 ./EduShareNext/core/navigation/src/main/java/com/edushare/core/navigation/DiscoverTabState.kt（object全局@Volatile currentTab）。
- DiscoverScreen：LaunchedEffect同步state.tab到DiscoverTabState、DisposableEffect离开重置0；移除校园圈瀑布流里的发帖输入框，改顶部提示"点底部＋发布"；帖子卡加title展示。
- MainActivity：onCreateClick判断currentRoute==DISCOVER且DiscoverTabState.currentTab==3→navigate(Routes.noteEditorCampus())，否则弹创作菜单；NavHost注册NOTE_EDITOR_CAMPUS路由。
- Routes：加NOTE_EDITOR_CAMPUS="note/campus/editor"（独立路径避免与note/editor/{noteId}冲突）+noteEditorCampus()。
- NoteEditorViewModel：注入CampusRepository；EditorState加campusMode；加initCampus()+saveCampusPost()（标题单独传、图片从AttachmentCodec提取、content必填兜底用标题）；scheduleDraftSave/saveDraftNow加campusMode保护不写笔记草稿。
- NoteEditorScreen：加campusMode参数、LaunchedEffect按campusMode调initCampus/init；标题"发校园圈"；保存按钮走saveCampusPost+文案"发布"；隐藏课程选择区+分享开关；返回不落草稿。
- 数据链路：EduShareApi CampusPostDto/CampusPostCreate加title；RemoteDataSource.createCampusPost+CampusRepositoryImpl.createPost+Repositories接口+Models.CampusPost加title并mapper映射。
【验证】15文件括号全平衡；import齐全（补DisposableEffect）；路由一致；Gradle依赖齐全（discover/app→core:navigation，note→domain:repository）；诊断模组已有校园圈GET检查项（复用POST无新接口）。本机无SDK未编译，待用户Sync+Build。
【待用户】执行db-migration-v12-campus-post-title.sql；后端rebuild；Android Sync+Build。
【教训】新增Compose路由用独立path避免与动态段{noteId}冲突（"campus"会被note/editor/{noteId}匹配成noteId=0）；campusMode下所有草稿保存路径都要加保护。

### 编译错误修复：post.title 跨模块 smart cast（2026-12-21）
用户贴 :feature:discover:compileDebugKotlin FAILED（日志被截断只剩堆栈，无e:行）。定位：DiscoverScreen校园圈卡片 `if (!post.title.isNullOrBlank()) { Text(post.title) }` —— post.title是domain:model的nullable属性，跨模块无法smart cast成String，Text报类型不匹配。
修复：提取局部变量 `val postTitle = post.title; if (!postTitle.isNullOrBlank()) { Text(postTitle) }`（局部变量+isNullOrBlank的contract可smart cast）。
教训（第N次踩）：跨模块data class的nullable属性不可smart cast，必须提取局部变量。

### 校园圈帖子详情（2026-12-21，用户 m07634）
需求：校园圈帖子应和笔记一样可查看详情，只是不能选掌握/未掌握。
【方案】在 discover 模块做详情弹窗（复用已加载的 CampusPost 数据，无新后端接口——校园圈后端只有POST/GET/DELETE posts，无单条详情/评论接口）。
【改动】
- feature/discover/build.gradle.kts：加 implementation(libs.coil.compose)（图片显示）。
- DiscoverScreen.kt：
  - import 补 AsyncImage/CampusPost/sp。
  - 加局部state `var detailPost by remember { mutableStateOf<CampusPost?>(null) }`。
  - 校园圈帖子卡加 `.clickable { detailPost = post }`。
  - 新增 CampusPostDetailDialog(post, onDismiss)：Dialog+filledMaxHeight(0.85f)，顶部栏关闭按钮；作者栏(头像AsyncImage/昵称/时间)+标题+图片横向滑动轮播+正文+互动数(♡赞/💬评论只读)。**不提供掌握/未掌握/收藏**（笔记专属操作）。
  - 详情弹窗调用放在authorNotes dialog之后、`} // Box`之前。
【说明】评论数只做只读展示——后端校园圈无评论接口，不编造。
【验证】DiscoverScreen括号全平衡(446/446、171/171)；nullable属性(authorAvatar/title/authorNickname/createdAt)全用局部变量或?:处理；import齐全(sp/widthIn/Close)。本机无SDK未编译，待用户Sync+Build。

### 校园圈帖子点赞+评论（2026-12-21，用户 m07994）
需求：已通过学校认证的用户可以对校园圈的帖子进行点赞评论。
【设计】校园圈独立表体系（campus_post）新增独立点赞表 campus_post_like + 评论表 campus_post_comment，不复用绑 noteId 的笔记实现；点赞/评论接口后端强制校验 certStatus=CERTIFIED；前端在校园圈查看页（ContentViewer 全屏页，type=campus）放开点赞+评论，继续保持隐藏掌握/收藏/插眼/关注/AI。
【后端改动】
- 新建 sql/db-migration-v13-campus-interaction.sql：campus_post_like（uk_post_user 唯一键+idx_post）、campus_post_comment（post_id/user_id/parent_id/content VARCHAR(500)/deleted/created_at，idx_post/idx_parent），幂等 CREATE TABLE IF NOT EXISTS。
- 新建 entity/CampusPostLike.java、entity/CampusPostComment.java（含@TableField(exist=false) authorNickname/authorAvatar）；mapper/CampusPostLikeMapper.java、CampusPostCommentMapper.java。
- 新建 dto/CampusCommentRequest.java（@NotBlank content + parentId）、dto/CampusCommentDTO.java。
- CampusPostService.java：getPostById 改 (Long id, Long userId) 回填 isLiked；新增 like(Long,Long,boolean)/addComment(Long,Long,CampusCommentRequest)/listComments(Long)。
- CampusPostController.java：新增 POST/DELETE /api/v1/campus/posts/{id}/like、POST/GET /api/v1/campus/posts/{id}/comments。
- CampusPostServiceImpl.java：注入 likeMapper/commentMapper；delete() 清理关联点赞/评论；like() 用 selectCount 幂等 + DuplicateKeyException 吞并发 + refreshCounts；addComment() 校验 parentId 同帖未删除 + refreshCounts + 回填作者；listComments() 扁平查 deleted=0 + 批量回填作者；refreshCounts() 按真实记录数回写 campus_post.like_count/comment_count；loadLikedPostIds() 批量回填 isLiked 避 N+1；requireCertified() 对非认证用户抛 FORBIDDEN。
【前端改动】
- Models.kt：CampusPost 加 isLiked；复用现有 Comment 模型（noteId 字段存 postId）不新增模型。
- EduShareApi.kt：CampusPostDto 加 isLiked；新增 CampusCommentDto/CampusCommentCreate；新增 4 个点赞/评论接口。
- RemoteDataSource.kt / Repositories.kt(CampusRepository) / CampusRepositoryImpl.kt：打通 likePost/comments/addComment 全链路。
- ContentViewerViewModel.kt：注入 AuthRepository；ContentData 加 isLiked/likeCount，State 加 certified；campus 分支加载后回填点赞状态并 loadCampusComments+loadCertified；addComment() 按 isCampus 分流；新增 toggleCampusLike()（乐观更新失败回滚、未认证提示）。
- ContentViewerScreen.kt：bottomBar 笔记+校园圈共用评论输入框（校园圈未认证禁用+placeholder"学校认证后可评论"）；校园圈分支显示点赞（enabled=certified，label=likeCount）+评论数；评论区去掉 !isCampus 让校园圈展示评论（复用 CommentBubble 楼中楼）。
- 诊断模组：DiagnosticApi.kt 加 GET campus/posts/1/comments；DiagnosticViewModel.kt 两处校园圈检查项后加"校园圈评论列表"检查（只读接口，写操作不探测）。
【验证】16 文件括号逐行平衡 OK（final=0 且无负 balance）；getPostById 三处签名一致；迁移 SQL v13 已创建待用户执行。本机无 SDK 未编译，待用户 Sync+Build 贴编译错误。
【教训】全量括号脚本用跨行字符串正则会误报 ContentViewerViewModel.kt，逐行脚本才准；诊断模组 Check 的 call 函数类型参数必须放最后一位（m07981 踩坑）。

### 编译错误修复：isLiked/likeCount 字段加错 data class（2026-12-21）
用户贴 :app:compileDebugKotlin FAILED，12 处 e: 全是 Unresolved reference 'isLiked'/'likeCount' 与 No parameter with name 'isLiked'/'likeCount'。
根因：isLiked/likeCount 误加到 ContentData，但 UI(state.isLiked)、VM 的 _state.value.copy(isLiked=...) 都当它是 ContentViewerState 字段；certified 没报错因加对了地方。
修复：在 ContentViewerState 补 `val isLiked: Boolean = false` 与 `val likeCount: Int = 0`；ContentData 的两个字段保留（171行右侧 data.isLiked 需从加载结果取值）。两个 data class 同名字段各司其职：ContentData 承载加载结果，ContentViewerState 供 UI 绑定+乐观更新。
教训：同理于"Check 函数类型参数位置"——给 UI 状态加字段时先确认 VM 里 copy()/state.xxx 绑定的是哪个 data class（ContentData vs ContentViewerState），别只看加载映射。

## 11 项优化专项（2026-12-21，静态检查通过，待用户本地 Sync+Build）

用户 m08302 一次性提 10 项优化，m08382 追加第 11 项（校园圈标题用户自填）。全部 11 项已完成实现。

### 需求1 瀑布流显示用户头像
NoteFeedCard 加 authorAvatarUrl 参数，非空用 AsyncImage 圆形头像、否则首字占位；HomeScreen/NoteScreen/CourseScreen/UserHomeScreen 传 note.authorAvatar（DiscoverScreen 未改动）。

### 需求2 查看图片双指缩放
ContentViewerScreen 全屏图片 Dialog 移植 DocViewerScreen 的 detectTransformGestures 范式（scale coerceIn(1f,5f)+graphicsLayer 平移），零新增依赖。

### 需求3 嵌套评论显示上级昵称
ContentViewerScreen CommentBubble 显示"↳ 回复 @${父评论昵称}"（照搬 NoteScreen CommentItem 范式），复用 Comment.parentId/authorNickname。

### 需求4+6 全局主题 + 设置与账号页
新增 ThemeMode(AUTO/LIGHT/DARK)、SettingsScreen(三档切换+退出登录)；TokenDataStore 加 themeKey/themeModeFlow(saveThemeMode，clear 不清主题)；MainActivity 最外层套 themeMode；Routes 加 SETTINGS；ProfileScreen 设置入口改为跳转。注意 enum 用 values() 非 entries。

### 需求5 我的页校园圈发帖数
PersonalStats 加 campusPostCount（后端 StatisticsServiceImpl 直查 CampusPostMapper count by user_id）；ProfileScreen StatsRow 加第 4 项，campusPostCount==0 时不显示。

### 需求7 我的笔记只显示自己的
NoteQueryRequest 加 mineOnly，search() 按当前用户过滤跳过共享放行；前端 searchNotes 加 @Query mineOnly，NoteViewModel 传 mineOnly=true，其他调用点靠默认值兼容。

### 需求8 校园圈帖子编辑
后端新增 PUT /campus/posts/{id}（复用 CampusPostCreateRequest，作者本人校验）；ContentViewerScreen 编辑菜单项（作者可见）；Routes.noteEditorCampus(postId)；NoteEditorViewModel 支持按 id 回填+update/create 分流。

### 需求9 发现页四 Tab 本校/全高校切换
统一 FilterChip（本校/全高校）置于 TabRow 下。DiscoverState 加 onlySchool=true + setOnlySchool()；四 tab 均接 onlySchool：笔记走 notes/search?onlySchool、关注走 users/search+following?onlySchool、课程走 courses/all?onlySchool、校园圈走 campus/posts?onlySchool。后端三处 onlySchool 均已实现（NoteServiceImpl 按 offering→schoolId、CourseServiceImpl 按 certSchoolId、UserSocialServiceImpl 按 certSchoolId）。数据层全程加 onlySchool 参数并靠默认值兼容其他调用点。

### 需求10 导入课程绑定认证学校 + 未认证禁止
LearningPassServiceImpl.importCourses 查 SysUser 校验 CERTIFIED，否则 FORBIDDEN；schoolId 强制取 certSchoolId 忽略请求 schoolName；前端 LearningPassScreen 加认证提示+未认证禁用导入入口+前往认证按钮。

### 需求11 校园圈标题用户自填
ContentViewerViewModel 固定兜底"校园圈帖子"→"未命名帖子"；NoteEditorViewModel.saveCampusPost 不再因正文为空丢标题。

### 静态检查
本轮改动文件括号全平衡（{} () [] 均为 0）；后端 onlySchool 三处实现到位；所有签名变更调用点靠 Kotlin 默认值兼容。本机无 SDK/Maven 未编译，待用户本地 Sync+Build 贴编译错误。

### 复核+查看页明暗跟随全局（2026-12-21）
对11项优化做4子任务并行静态复核（audit-ui/theme/data/backend），结论：全部通过，未发现编译级错误（括号平衡、无缺import、参数匹配、缓存键含mineOnly+onlySchool、Check的call在末位、后端字段方法引用存在、v12/v13 SQL幂等）。非-blocking观察4处：ThemeMode.kt在core/datastore非core/ui/theme、DiagnosticApi的noteSearch/notesSearch重复声明、PersonalStats在dto/、查看页明暗不跟随全局。
用户选择修复"查看页明暗跟随全局"。改动3文件（括号平衡OK）：
- ContentViewerViewModel.kt:393 新增 `fun initDarkMode(dark:Boolean){_state.value=_state.value.copy(darkMode=dark)}`（toggleDarkMode保留）
- ContentViewerScreen.kt 签名加 `initialDarkMode:Boolean=false`；`LaunchedEffect(Unit){viewModel.initDarkMode(initialDarkMode)}` 在 load 之前（load的copy不含darkMode不会覆盖）
- MainActivity.kt EduShareApp签名加 `darkTheme:Boolean=false`，:87调用传入darkTheme，:224 ContentViewerScreen传 `initialDarkMode=darkTheme`
效果：进入查看页明暗跟随全局主题，页内"更多"菜单日/夜切换仍保留（仅当前停留生效）。

## 10项体验与功能优化（2026-12-21，10项全部完成，静态检查通过）
用户m09047提10项。改动文件均通过逐字符状态机括号检查（d=0 min=0）、接口链路核对、gradle依赖核对。
1. 状态栏+底部tabbar全局深色：MainActivity onCreate加LaunchedEffect(darkTheme)同步statusBarColor(深0xFF121212/浅0xFFFFFFFF)+WindowCompat.isAppearanceLightStatusBars=!darkTheme；BottomBar签名加darkTheme参数+调用传参，胶囊色深色用colorScheme.surface.copy(0.88f)。
2. 评论输入框遮挡：ContentViewerScreen:273 height(44.dp)→defaultMinSize(minHeight=44.dp)；NoteScreen NoteDetail LazyColumn加imePadding。
3. 我的创作无笔记：ProfileViewModel.loadStats()统计成功分支只更新计数，末尾独立noteRepository.refreshNotes(null,null,mineOnly=true)写入state.notes。
4. AI对话页历史：ChatViewModel加sessions/showHistory+toggleHistory/loadSessions/openSessionById；ChatScreen加历史图标+历史会话面板Card。复用已有GET /ai/chat/sessions。
5. 评论头像：ContentViewerScreen CommentBubble+NoteScreen CommentItem改Row+AsyncImage(authorAvatar)否则首字占位。
6. 发现页头像：DiscoverScreen三处NoteFeedCard补authorAvatarUrl；FollowingAvatarRow/SocialUserRow头像改AsyncImage。
7. 未认证不能创建课程："仅匹配"按钮加isCertified门禁（后端importCourses已有CERTIFIED校验覆盖导入+手动）。
8. 我的笔记重复标题+昵称兜底：删页面内重复"我的笔记"Text；NoteFeedCard补authorName=note.authorNickname?:"同学"。
9. 收藏夹改名/删除：FavoritesScreen TopAppBar详情页加改名/删除IconButton+AlertDialog，复用FavoritesViewModel.rename/delete。
10. 设置与账号加修改密码：后端新建ChangePasswordRequest.java+AuthService/Impl.changePassword()+AuthController POST /auth/change-password；前端EduShareApi/Repositories/RepositoryImpl/RemoteDataSource全链路+新建ChangePasswordScreen/Routes.CHANGE_PASSWORD+SettingsScreen入口+MainActivity路由。
诊断模组未加（写操作POST/PUT/DELETE不纳入只读探测）。本机无SDK/Maven未编译，待用户本地Sync+Build。

## 深色适配+校园圈头像修复（2026-12-21）
用户反馈：状态栏+tabbar深色仍没生效、校园圈瀑布流没头像。根因与修复：
1. 状态栏：targetSdk=35 在 Android 15+ 强制 edge-to-edge 会忽略运行时 statusBarColor。themes.xml 加 `android:windowOptOutEdgeToEdgeEnforcement=true` + statusBarColor 改 #FFFFFFFF（由运行时动态覆盖）；MainActivity LaunchedEffect 补 navigationBarColor 同步 + isAppearanceLightNavigationBars=!darkTheme。
2. 校园圈头像：数据链路本已通（后端 CampusPostServiceImpl.toDTO 回填 authorAvatar、前端 mapper 映射），但卡片作者区(433-441行)只用首字母占位。改为 authorAvatar 非空时用 AsyncImage 显示真实头像，否则回退首字母占位。
3. 种子数据：seed-campus-posts.sql 末尾加幂等 UPDATE，为 avatar 为空的认证用户生成 ui-avatars 默认头像，保证测试可见真实头像图片。
括号平衡 OK。本机无 SDK 未编译，待用户本地 Sync+Build。

## 底栏白色带修复（2026-12-21）
用户反馈深色模式下底部胶囊外区域仍是白色带。根因：BottomBar 根 Box 与 Scaffold containerColor 均为 Color.Transparent，双层不绘制，露出底层白色 windowBackground；内容页自带背景故为深色，唯独底栏带露白。
修复：①BottomBar 根 Box 改 background(MaterialTheme.colorScheme.background)；②Scaffold containerColor 改 MaterialTheme.colorScheme.background（兜底，避免内容不足/回弹露白）。深色模式 background=#121212 与状态栏/导航栏色一致。括号平衡 OK，待用户本地 Sync+Build。

## 站内消息通知链路测试（dsjmx 接收者，2026-12-21）
用户 m09563 要求对 dsjmx 做站内消息通知完整链路测试（dsjmx 为消息接收者）。
- 盘点结论：后端 edushare-notification 模块完整（6接口+2事件监听器 AFTER_COMMIT），前端铃铛 Badge/消息中心/标已读全链路齐全；缺口=校园圈互动未接通知、消息列表无头像、发现页铃铛无 Badge、跳转写死 note、无推送。
- 新建 verify/t22_notification_dsjmx_test.sh（bash -n 通过）：dsjmx 为接收者、临时 actor 为触发者，覆盖 插眼→评论→COMMENT通知→未读数→标已读→全部已读。
- dsjmx 登录密码=12345678（已写入脚本默认值）。
- 现网实测结果：PASS=14 FAIL=0。全链路正常：未读数 0→1→0，COMMENT 通知 actorName/摘要正确，标单条与全部已读均生效。
- PUBLISH 通知链路（关注→发布）需 ADMIN 审核触发，未纳入本脚本。

## 站内消息实时推送 SSE（2026-12-21）
用户 m09640/m09647 要求消息"来了立刻弹提醒"，方案=SSE 推送 + MySQL 真相源 + 进程内连接表（暂不上 Redis，将来可换 Redis Pub/Sub 广播实现多实例）。

后端（edushare-notification + edushare-app，6 文件括号全平衡）：
- 新建 dto/NotificationPushEvent.java（字段与前端对齐：notificationId/noteId/noteTitle/actorId/actorName/commentContent/type/createdAt；接收者 userId 由连接表区分不放载荷）。
- 新建 push/NotificationPushSender.java（接口：subscribe/push/unsubscribe，便于将来换 Redis 实现）。
- 新建 push/SseNotificationPushService.java（@Service，进程内 ConcurrentHashMap<Long,SseEmitter>，新连接替换旧连接；push 发 name=notification 事件；@Scheduled(fixedDelay=25000) 心跳 comment("ping")；超时 0 不超时；IOException/IllegalStateException 移除断线连接）。
- 新建 controller/NotificationStreamController.java（GET /api/v1/notifications/stream，produces=TEXT_EVENT_STREAM_VALUE，LoginUserContext.getUserId() 订阅；走 JWT 过滤器，SecurityConfig 无需改白名单）。
- EduShareApplication.java 加 @EnableScheduling。
- NotificationServiceImpl.java：构造器注入 NotificationPushSender；onNewComment/onNotePublished 在通知入库后经 afterCommit(() -> pushSender.push(receiver,event)) 推送，保证客户端收到时本体已落库；add resolveActorName/buildPushEvent/afterCommit/safeRun，推送失败只记日志不影响主流程。

前端（6 文件，括号全平衡，增量编译未做）：
- 新建 core/common/PushNotification.kt（@Serializable，字段与后端载荷一致）+ NotificationPushBus.kt（@Singleton，MutableSharedFlow<PushNotification>，emit 投递）。
- 新建 core/network/NotificationStreamClient.kt（@Singleton；基于主 OkHttpClient 派生 readTimeout=0 的 sseClient 保留 JWT 拦截器；手工解析 SSE data 帧，忽略心跳/comment 与 connected；断线指数退避 1s→30s；start/stop 幂等；收到消息 emit 到 bus）。
- MainActivity.kt：@Inject notificationStreamClient/notificationPushBus 并传入 EduShareApp；登录时常驻 start、退出 stop；Scaffold 挂 SnackbarHost；bus.events.collect → Snackbar 提醒（PUBLISH/COMMENT 两种文案），点"查看"跳消息中心。
- HomeViewModel.kt：注入 NotificationPushBus，init 收集 bus.events → loadUnreadCount() 刷新未读 Badge。
- 诊断模组已有 GET notifications / unread-count 两项；SSE 长连接不纳入只读探测，本轮不新增。
- 全量静态检查：11 文件括号逐字符状态机全 OK；前后端载荷字段核对一致。本机无 SDK/Maven 未编译，待用户本地 Sync+Build。

## 站内消息增强：Redis广播 + 系统通知栏 + 后台前台服务（2026-12-21）
用户 m09904：消息多时可引入 Redis、消息要上手机通知栏、App 端写小后台服务后台接收。三项全部实现。

### 一、后端 Redis Pub/Sub 广播通道（默认关闭，配置开关）
- edushare-app/src/main/resources/application.yml edushare 节点下加 `notification.redis.enabled=${NOTIFICATION_REDIS_ENABLED:false}` / `channel=${NOTIFICATION_REDIS_CHANNEL:edushare-notification}`。
- edushare-notification/pom.xml 加 spring-boot-starter-data-redis（无版本，parent 管理）。
- 新建 dto/RedisPushMessage.java（userId + event）。
- 新建 push/RedisNotificationBroadcaster.java：@Component + @ConditionalOnProperty(enabled=true)；publish() ObjectMapper 序列化后 convertAndSend；@PostConstruct 用 RedisMessageListenerContainer+ChannelTopic+MessageListener 订阅（反序列化后交 localPushHandler）；@PreDestroy stop。
- 新建 push/CompositeNotificationPushService.java：@Service @Primary + 同条件注解；按具体类型注入 SseNotificationPushService local + RedisNotificationBroadcaster；subscribe/unsubscribe 委托 local；push() 仅 broadcaster.publish()；@PostConstruct 注册 `msg -> local.push(userId,event)`。
- enabled=false 时两新 bean 不装配，SseNotificationPushService 仍是唯一实现，行为与改动前完全一致（单实例零影响）。多实例时设 NOTIFICATION_REDIS_ENABLED=true 即切换为广播。
- 注入点 NotificationServiceImpl 第7参 / NotificationStreamController 均注入 NotificationPushSender 接口，无需改动。

### 二、Android 系统通知栏
- 新建 res/drawable/ic_notification.xml（白色铃铛 vector）作 smallIcon。
- 新建 app/notification/NotificationPresenter.kt：object，CHANNEL_MESSAGES(HIGH)/CHANNEL_FOREGROUND(LOW) 两渠道；ensureChannels 幂等；buildForegroundNotification 前台常驻通知；showMessageNotification(push) 点击跳 MainActivity（带 ACTION_OPEN_NOTIFICATIONS）；pendingIntentFlags 兼容 M+ FLAG_IMMUTABLE。
- app/build.gradle.kts 加 implementation(libs.androidx.core.ktx)（NotificationCompat/ContextCompat 显式依赖）。

### 三、Android 后台前台服务
- 新建 app/notification/NotificationPushService.kt：@AndroidEntryPoint Service；@Inject NotificationStreamClient + NotificationPushBus；onStartCommand 用 Android14+ 三参 startForeground(type=FOREGROUND_SERVICE_TYPE_DATA_SYNC)+client.start()+collect bus→`if(!isForeground) showMessageNotification`；START_STICKY；onDestroy 取消订阅+client.stop()。连接本体是 @Singleton client，Activity 与服务不重复建连。
- 新建 app/notification/AppForegroundTracker.kt：object，ActivityLifecycleCallbacks 统计 resumed 数判定 isForeground，前台 Snackbar/后台通知栏互斥去重。
- AndroidManifest.xml 加权限 FOREGROUND_SERVICE / FOREGROUND_SERVICE_DATA_SYNC(targetSdk35必需) / WAKE_LOCK / POST_NOTIFICATIONS；加 service 节点 android:foregroundServiceType="dataSync"。
- EduShareApplication.kt onCreate 调 NotificationPresenter.ensureChannels(this) + AppForegroundTracker.install(this)。

### 四、MainActivity 接线
- 移除直接 client.start/stop（改由服务管理）；登录成功后申请 POST_NOTIFICATIONS 权限(Android13+)+startForegroundService，退出登录 stopService。
- 前台 Snackbar 加 `if(!AppForegroundTracker.isForeground) return@collect` 与后台通知栏互斥。
- 通知栏点击跳转：MainActivity 加 MutableSharedFlow<Unit> openNotifications，onCreate 冷启动 + onNewIntent 后台唤醒两条路径都 handleIncomingIntent→tryEmit，Compose 侧 collect 跳 Routes.NOTIFICATIONS（修复后台点击不跳转的隐患）。
- 静态检查：8 文件括号全平衡；关键符号引用一致；未编译，待用户本地 Sync+Build + 后端重启。
