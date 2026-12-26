<p align="center">
  <img src="EduShare_App_Logo/web/edushare-app-icon-512.png" width="120" alt="智学汇 EduShare Logo" />
</p>

<h1 align="center">智学汇（EduShare）</h1>
<p align="center">校园知识共同体 · 让每份知识都被沉淀</p>

<p align="center">版本 <b>v2.0.0</b>（2026-12-26）· Android <code>versionName 2.0.0 / versionCode 2</code></p>

---

## 项目简介

智学汇（EduShare）是一套面向高校师生的**课程学习、笔记分享、知识沉淀与校园交流**平台，包含：

- **C 端业务后端**（Spring Boot 3 + MyBatis-Plus + MySQL + Redis）：用户认证、课程、学习通导入、笔记、审核、AI、知识库、通知、App 配置与版本发布等。
- **B 端管理后端**（独立 Spring Boot）：管理端鉴权、内容管理、审核队列、系统消息、AI Key / env 配置、开屏图、广告投放、App 宣传页与版本发布。
- **用户端 Web**（Vue 3 + Element Plus + Pinia）：完整学习与交流界面 + App 官网落地页。
- **管理端 Web**（Vue 3 + Element Plus）：运营管理后台。
- **Android 客户端**（Kotlin + Jetpack Compose + Hilt + Retrofit + Room）：24 个 Gradle 模块，纯 Kotlin 实现。

详细需求与设计见根目录三份项目文档及 `docs/` 目录，版本变更见 [CHANGELOG.md](CHANGELOG.md)。

## 功能特性

- **账号与认证**：注册 / 登录 / 退出、JWT 访问令牌 + 刷新令牌、修改密码、头像 AI 审核、学校认证（OCR + AI/人工审核）。
- **会话与安全**：单端在线；App 登录空闲 **7 天**、Web **2 小时**，有操作自动续期（滑动过期）；同一设备重新登录不会误报「另一设备登录」；SSE/轮询等后台被动请求不续期；退出仅作废当前会话。
- **课程体系**：课程主体 / 开课实例、学期 / 教师 / 来源平台、课程成员、章节、知识点、课程封面、学习通课程导入。
- **笔记与知识**：Markdown/富文本笔记、附件、版本快照、分享审核、点赞、收藏、评论（含嵌套与图片）、全文搜索、掌握状态；公共知识库入库、版本、审计、收藏夹及共享授权。
- **校园圈**：图文帖子、点赞、评论、审核、本校 / 全校园可见范围。
- **AI 学习助手**：DeepSeek 接入（或 Mock 模式）、异步笔记分析、知识问答、个人学习上下文（笔记正文、操作行为、收藏/掌握、评论、校园圈、站内消息、知识库）、AI 内容缓存与记录。
- **消息通知**：站内消息中心、SSE 实时推送（Redis Pub/Sub 跨实例）、系统消息、未读数角标、Android 后台前台服务保活 + 通知栏提醒。
- **App 宣传与更新**：管理端配置应用名称 / 宣传语 / 介绍 / 开发团队 / 网页版入口 / 应用截图（配宣传语）；版本发布（版本号、更新日志、APK 上传或 URL、强制更新）；Web 落地页；App 启动自动检查更新 + 设置页手动检查。
- **管理后台**：统计概览、用户 / 笔记 / 校园圈管理、审核队列、操作日志、AI API Key / env 配置（支持在线修改 C 端 AI env）、管理员账号、系统消息、开屏图、广告投放、App 宣传与版本。
- **Android 特色**：接口联通测试模组（按任务累积的分组接口自检）、离线写队列同步、文件下载 / 打开、分享口令 / 剪贴板直达、深色模式。

## 仓库结构

```text
脱敏代码/
├── README.md                      # 项目说明（本文件）
├── CHANGELOG.md                   # 更新日志
├── docs/                          # 开发文档（API 契约 / 部署 / AI 配置 / 进度等）
├── 智学汇（EduShare）软件需求规格说明书.md
├── 智学汇（EduShare）软件开发设计文档.md
├── 智学汇（EduShare）软件开发企划书.md
├── edushare-server/               # C 端业务后端（Maven 多模块，Spring Boot 3.2.5 / Java 17）
├── edushare-admin-server/         # B 端管理后端（Spring Boot 3.2.5 / Java 17）
├── edushare-web/                  # 用户端 Web（Vue 3 + Vite + Element Plus）
├── edushare-admin/                # 管理端 Web（Vue 3 + Vite + Element Plus）
├── EduShareNext/                  # Android 客户端（Kotlin + Compose，多模块 Gradle 工程）
├── sql/                           # 建表脚本（schema.sql）与幂等迁移脚本（db-migration-*.sql）
├── verify/                        # 后端接口自动化验证脚本（t01 ~ t22）
├── deploy/                        # 部署说明（DEPLOY.md）
└── EduShare_App_Logo/             # App Logo / 启动图标等品牌资源
```

## 技术栈

| 模块 | 技术 |
|---|---|
| C 端后端 | Java 17、Spring Boot 3.2.5、Spring Security、JWT（jjwt 0.12.5）、MyBatis-Plus 3.5.5、MySQL 8、Redis、SpringDoc OpenAPI、WebClient、Jsoup、Tess4J |
| B 端管理后端 | Java 17、Spring Boot 3.2.5、Spring Security、JWT、MyBatis-Plus、Redis |
| Web 前端 | Vue 3、Vite、Pinia、Vue Router（Hash）、Element Plus、Axios |
| Android | Kotlin、Jetpack Compose、Hilt、Retrofit + kotlinx.serialization、Room、DataStore、OkHttp、WorkManager、Coil |
| 存储 | 本地文件或腾讯云 COS 对象存储（可配置） |
| AI | DeepSeek API（可切换 Mock provider） |

## 本地构建与运行

> 本仓库为脱敏后的作业/展示版本。所有密钥、数据库地址、公网 IP、真实域名等已替换为占位值（`CHANGE_ME_*` / `*.example.com`），运行前请通过环境变量注入自己的配置。

### 1. 初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS \`edushare-test\` DEFAULT CHARSET utf8mb4;"
mysql -u root -p edushare-test < sql/schema.sql
# 如需示例数据：mysql -u root -p edushare-test < sql/data.sql
# 旧库升级：按顺序执行 sql/db-migration-*.sql（幂等），再按需执行 seed-*.sql
mysql -u root -p edushare-test < sql/data.sql
```

### 2. 启动服务端（需 JDK 17 + Maven 3.8+）

```bash
# C 端（默认端口 8080）
cd edushare-server
mvn -pl edushare-app -am package -DskipTests
java -jar edushare-app/target/edushare-server.jar

# B 端（默认端口 8081）
cd ../edushare-admin-server
mvn package -DskipTests
java -jar target/edushare-admin-server-2.0.0.jar
```

常用环境变量（均可用 yml 中默认值兜底，生产 **务必** 通过环境变量覆盖）：

| 变量 | 说明 |
|---|---|
| `DB_HOST` / `DB_PORT` / `DB_USER` / `DB_PASSWORD` | MySQL 连接（示例：`db.example.com:3306`，占位密码 `CHANGE_ME_DB_PASSWORD`） |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接 |
| `JWT_SECRET` | JWT 密钥（≥32 字节，C/B 两端保持一致） |
| `JWT_EXPIRE_HOURS` / `JWT_REFRESH_DAYS` / `JWT_WEB_REFRESH_HOURS` / `JWT_WEB_ACCESS_MINUTES` | 令牌有效期（默认 App 长令牌 7 天、Web 2 小时、Web access 60 分钟） |
| `DEEPSEEK_API_KEY` / `DEEPSEEK_BASE_URL` / `AI_PROVIDER` / `AI_MODEL_NAME` | AI 配置（provider 可为 mock / deepseek） |
| `COS_SECRET_ID` / `COS_SECRET_KEY` / `COS_BUCKET` / `COS_REGION` | 腾讯云 COS（默认 provider=cos，可改 local） |
| `CORE_BASE_URL` | B 端代理访问 C 端地址（默认 `http://127.0.0.1:8080`） |
| `EDUSHARE_CORS_ORIGINS` | 允许跨域的前端来源（逗号分隔，默认 `*`） |

### 3. 启动 Web 前端（需 Node.js 18+）

```bash
cd edushare-web && npm install && npm run dev     # 默认 5173
cd edushare-admin && npm install && npm run dev   # 默认 5174
```

生产构建：`npm run build`，产物在各自 `dist/`。前端 API 基地址默认已指向示例域名（`https://api.example.com/api/v1` / `https://admin-api.example.com/api/v1`），可通过构建期环境变量 `VITE_API_BASE_URL` 覆盖。

### 4. Android 客户端

使用 Android Studio 打开 `EduShareNext/`，Sync 后运行。默认后端地址在 `EduShareNext/app/build.gradle.kts` 中配置为示例域名；可在本地 `gradle.properties` 或环境变量中覆盖：

```properties
apiBaseUrl=https://api.example.com/api/v1/
webBaseUrl=https://www.example.com
```

要求：JDK 17、Android SDK 35、minSdk 26；支持通过 `API_BASE_URL` / `WEB_BASE_URL` 环境变量指定。

## 主要接口

- **认证**：`POST /api/v1/auth/register|login|refresh|logout`，`POST /api/v1/auth/change-password`
- **用户**：`GET/PUT /api/v1/users/me`、头像、学校认证、关注
- **课程**：`GET /api/v1/courses`、`/courses/all`、`/courses/{id}`、`/learningpass/**`
- **笔记**：`GET/POST /api/v1/notes`、`/notes/search`、附件、点赞、收藏、评论、掌握状态
- **校园圈**：`GET/POST /api/v1/campus/posts` 及评论、点赞
- **AI**：`/api/v1/ai/**`（分析任务、问答会话、个人报告、AI env 管理）
- **知识库**：`/api/v1/knowledge/**`
- **消息**：`GET /api/v1/notifications`、`/notifications/stream`（SSE）
- **App 发布**：`GET /api/v1/app-release/latest`、`GET /api/v1/app-release/landing`（匿名只读）
- **B 端管理**：`/api/v1/admin/**`（需 ADMIN 角色；含 `/admin/app-release/**`、`/admin/app-config/splash`、`/admin/ai-env`、`/admin/advertisements` 等）

完整接口清单见 `docs/API_CONTRACT.md` 或运行服务后访问 `/swagger-ui.html`。

## 数据库与迁移

- `sql/schema.sql`：全新库完整建表脚本（含 v25 新增的 `app_release`、`app_landing_config`）。
- `sql/db-migration-v6-*.sql` ～ `sql/db-migration-v25-*.sql`：增量迁移脚本（幂等写法，兼容旧库）。
- `sql/seed-realistic-data.sql`、`sql/seed-campus-posts.sql` 等：可选的演示数据（幂等追加，不覆盖现有数据）。
- **不要**在已有数据的库执行 `sql/reset-all-data.sql`。

## 接口验证脚本

`verify/` 下提供 t01～t22 的接口自动化脚本（PowerShell / Bash），默认指向 `http://localhost:8080`，可传入自定义 BaseUrl：

```bash
bash verify/t02_course_test.sh http://localhost:8080
```

## 脱敏说明

为便于作业提交与公开仓库展示，本目录相对源工程做了以下处理：

- 所有真实数据库 / Redis / COS / DeepSeek / JWT 密钥与默认密码已替换为 `CHANGE_ME_*` 占位符；
- 数据库主机名替换为 `db.example.com`，公网 IP 替换为 `server.example.com`；
- 项目真实域名替换为示例域名：`api.example.com`、`admin-api.example.com`、`www.example.com`、`admin.example.com`；
- 文档中的个人真实姓名与本地绝对路径已替换为示例；
- 已排除构建产物（`build/`、`target/`、`dist/`、`node_modules/`）、IDE 配置、离线同步缓存、OCR 训练数据大文件与旧版遗留工程；
- 未包含任何数据库备份、运行日志或密钥文件。

如需运行，请自行配置环境变量后再启动；示例账号 / 测试数据仅用于本地联调。

## 文档

- [CHANGELOG.md](CHANGELOG.md) — 更新日志（v2.0.0 / v1.0.0）
- [docs/API_CONTRACT.md](docs/API_CONTRACT.md) — API 契约
- [docs/AI_CONFIG.md](docs/AI_CONFIG.md) — AI 配置与提示词说明
- [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) — 部署文档
- [docs/LEARNINGPASS_WEBVIEW.md](docs/LEARNINGPASS_WEBVIEW.md) — 学习通导入说明
- [docs/STORAGE_MODULE.md](docs/STORAGE_MODULE.md) — 对象存储说明
- [docs/OCR_MODULE.md](docs/OCR_MODULE.md) — OCR 模块说明
- [docs/DEVELOPMENT_PROGRESS.md](docs/DEVELOPMENT_PROGRESS.md) — 开发进度记录
- [deploy/DEPLOY.md](deploy/DEPLOY.md) — 服务器部署手册

---

© 2026 智学汇（EduShare） · 本项目用于课程学习与教学展示。
