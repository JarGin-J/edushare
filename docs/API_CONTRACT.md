# 智学汇（EduShare）API 契约文档

**接口前缀：** `/api/v1`　　**版本：** V1.0　　**对应设计文档：** EDUSHARE-SDD-001 第 6 章

## 通用约定

统一响应结构（所有接口）：

```json
{ "code": 200, "message": "success", "data": {}, "timestamp": 1796100000000 }
```

- `code=200` 成功；非 200 见 `edushare-common/ErrorCode.java`。
- 分页结构：`{ "records": [], "total": 100, "page": 1, "size": 20, "pages": 5 }`。
- 认证：除注册/登录/文档外，均需在请求头带 `Authorization: Bearer <JWT>`。
- 文件：multipart/form-data。

## 6.1 用户接口

| 方法 | 接口 | 说明 | 认证 |
| ---- | ---- | ---- | ---- |
| POST | /auth/register | 注册 | 否 |
| POST | /auth/login | 登录，返回 JWT | 否 |
| POST | /auth/logout | 退出（客户端清除凭证） | 是 |
| GET | /users/me | 当前用户信息 | 是 |
| PUT | /users/me | 修改昵称/头像/简介 | 是 |

请求/响应 DTO 见 `edushare-system/.../dto/`：RegisterRequest、LoginRequest、LoginResponse、UpdateProfileRequest、UserInfoResponse。

## 6.2 课程接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| GET | /courses?page&size | 我加入的课程（分页） |
| GET | /courses/{id} | 课程详情 |
| GET | /courses/{id}/members | 课程成员数 |
| GET | /courses/{id}/chapters | 课程章节 |
| GET | /courses/{id}/notes | 课程笔记 |
| GET | /courses/{id}/materials | 课程资料 |
| POST | /courses/{id}/join | 加入课程 |
| POST | /courses/{id}/leave | 退出课程（不影响已入库知识） |

## 6.3 学习通导入接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| POST | /learningpass/import | 导入课程数据，区分新增/已有/更新/无法匹配/已归档 |
| POST | /learningpass/match | 课程匹配（唯一自动加入，歧义返回候选） |
| GET | /learningpass/tasks/{id} | 查看同步任务 |
| GET | /learningpass/tasks | 同步历史 |
| POST | /learningpass/chaoxing/session | 导入学习通会话 Cookie（仅 Cookie，不含账号密码） |
| DELETE | /learningpass/chaoxing/session | 清除当前用户学习通会话 |
| GET | /learningpass/chaoxing/courses?recursive=false | 后端 Jsoup 抓取课程（根目录，返回文件夹层级+去重课程） |
| POST | /learningpass/chaoxing/courses/import?recursive=false | 抓取并直接走课程匹配导入 |

> 后端抓取安全约定：只接收会话 Cookie（账号密码永不提交），Cookie 内存保存按用户隔离、TTL 过期、不落库不写日志。当前仅实现 HAR 已证实的根目录 `courselistdata`；文件夹遍历协议未证实，只留带防护骨架。详见 `docs/LEARNINGPASS_WEBVIEW.md` 第 7 节。

导入请求体示例（字段允许为空，禁用未验证的 DOM 选择器）：

```json
{ "source": "LEARNING_PASS", "courses": [
  { "courseName": "Java程序设计", "teacherName": "张老师", "schoolName": "某某大学",
    "semester": "2026秋季", "courseCode": "JAVA001", "classCode": "CLASS001" }
]}
```

## 6.4 笔记接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| POST | /notes | 创建笔记（share=false 保持私有） |
| GET | /notes/{id} | 笔记详情（私有仅拥有者可访问） |
| PUT | /notes/{id} | 修改笔记（产生新版本） |
| DELETE | /notes/{id} | 删除本人笔记（已入库按不同处置逻辑） |
| POST | /notes/{id}/share | 分享到课程空间（进入审核） |
| POST / DELETE | /notes/{id}/favorite | 收藏 / 取消收藏 |
| POST | /notes/{id}/like | 点赞 |
| POST / GET | /notes/{id}/comments | 添加 / 查看评论 |
| GET | /notes/search | 按标题/课程/章节/知识点/关键词搜索 |

## 6.5 文件接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| POST | /files/upload | 上传（类型/大小校验、服务端生成存储名、sha256） |
| GET | /files/{id} | 文件信息 |
| GET | /files/{id}/download | 下载（权限校验） |
| DELETE | /files/{id} | 删除有权限的文件 |

支持格式：txt、pdf、docx、jpg、jpeg、png；大小上限服务端配置（默认 20MB）。

## 6.6 AI 接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| POST | /ai/notes/{id}/analyze | 发起异步分析，返回 taskId |
| GET | /ai/tasks/{id} | 查询任务状态（WAITING/PROCESSING/SUCCESS/FAILED） |
| GET | /ai/notes/{id}/result | 获取结构化分析结果 |
| GET | /ai/personal/report | 个人学习报告 |
| GET | /ai/courses/{id}/insight | 课程群体分析（匿名聚合+样本量） |

## 6.7 知识库接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| GET | /knowledge/search | 跨学期、分类检索 |
| GET | /knowledge/{id} | 知识详情 |
| GET | /knowledge/points | 知识点列表 |
| GET | /knowledge/points/{id}/related | 关联知识 |
| GET | /knowledge/courses/{id} | 课程知识库 |
| POST | /knowledge/ingest?noteId= | 审核通过的分享笔记入库（幂等） |
| POST | /knowledge/{id}/dispose?action= | 处置（FREEZE 冻结 / RESTORE 恢复 / REMOVE 移除） |
| POST | /favorites/knowledge/{contentId}/pin?scope=GLOBAL\|COURSE&pinned= | 知识置顶（知识库全局 / 课程内） |

知识内容搜素结果按 `pin_global → pin_course → id` 排序，并附带 `courseName`（供前端按课程分组）。

## 6.7.1 收藏夹（合集，个人私有）

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| GET | /favorites | 我的收藏夹列表 |
| POST | /favorites | 新建收藏夹（body: name/description/sortOrder） |
| PUT | /favorites/{id} | 编辑收藏夹 |
| DELETE | /favorites/{id} | 删除收藏夹（级联删条目） |
| GET | /favorites/{id}/items | 收藏夹条目（置顶优先） |
| POST | /favorites/{id}/items | 添加条目（body: itemType=KNOWLEDGE\|FILE,itemId,title；幂等） |
| DELETE | /favorites/{id}/items?itemType=&itemId= | 移除条目 |
| POST | /favorites/{id}/items/{itemId}/pin?pinned= | 收藏夹内置顶开关 |

## 6.8 审核接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| POST | /audit/notes | 笔记分享审核（source=MANUAL 需 ADMIN 角色；SYSTEM/AI 为内部能力） |
| GET | /audit/notes/{noteId}/records | 查看某笔记的审核记录 |

## 6.9 统计接口

| 方法 | 接口 | 说明 |
| ---- | ---- | ---- |
| GET | /statistics/personal | 个人统计（含学习趋势、复习建议、免责声明） |
| GET | /statistics/courses/{offeringId}/group | 课程群体统计（匿名聚合，样本不足不下发细分） |

## 错误码

见 `edushare-common/src/main/java/com/edushare/common/exception/ErrorCode.java`。4xx 段为客户端错误（401 未登录、403 无权限、404 不存在），1xxx 认证、2xxx 课程、3xxx 笔记文件、4xxx AI、5xxx 知识库。

> 说明：以上接口的 Controller、Service 业务实现、DTO、实体、Mapper 与 Android API 契约均已完成，后端各任务已通过 `verify/` 下的自动化测试脚本逐项验证 PASS。启动后可通过 `/swagger-ui.html` 查看由 @Tag/@Operation 生成的接口文档。
