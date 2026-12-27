<p align="center">
  <img src="EduShare_App_Logo/web/edushare-app-icon-512.png" width="120" alt="智学汇 EduShare Logo" />
</p>

<h1 align="center">智学汇 EduShare</h1>

<p align="center">校园知识共同体 · 课程学习、笔记共享、知识沉淀与校园交流</p>

<p align="center">
  <b>v2.0.0</b> · Android <code>versionName 2.0.0 / versionCode 2</code> · Java 17 / Kotlin / Vue 3
</p>

---

## 目录

- [项目简介](#项目简介)
- [功能一览](#功能一览)
- [系统组成](#系统组成)
- [技术栈](#技术栈)
- [仓库结构](#仓库结构)
- [快速开始](#快速开始)
- [环境变量](#环境变量)
- [接口与验证](#接口与验证)
- [文档](#文档)
- [脱敏与安全说明](#脱敏与安全说明)

## 项目简介

智学汇（EduShare）是一套面向高校师生的学习协作平台，覆盖「课程资料 → 笔记创作与审核 → 知识沉淀 → 校园交流 → AI 辅助学习」的完整链路。项目包含 **Android 客户端**、**用户端 Web**、**管理端 Web** 三个前端入口，以及 **C 端业务后端**、**B 端管理后端** 两个独立 Spring Boot 服务，共享 MySQL、Redis 与 JWT 密钥。

本仓库为**脱敏后的公开版本**，所有真实密钥、数据库地址、服务器 IP 与域名均已替换为占位符，可直接用于课程作业展示、代码评审或本地二次开发。

## 功能一览

| 领域 | 能力 |
|---|---|
| 账号与认证 | 注册 / 登录 / 退出、刷新令牌、修改密码、头像 AI 审核、学校认证（OCR + AI / 人工审核） |
| 会话策略 | 单端在线（不同设备互踢提醒，同设备重登静默替换）；App 空闲 7 天、Web 空闲 2 小时失效，操作自动续期；SSE 与后台轮询不续期 |
| 课程学习 | 课程主体 / 开课实例、学期 / 教师 / 班级 / 来源平台、课程成员、章节与知识点、课程封面、学习通课程导入与匹配 |
| 笔记与知识 | 笔记编辑、附件上传与查看、版本快照、分享审核、点赞、收藏与默认收藏夹、评论（嵌套 / 图片）、搜索、掌握状态；公共知识库入库、版本、审计与共享授权 |
| 校园圈 | 图文帖子、点赞、评论、审核、本校 / 全校园可见范围、仅图片发帖模式 |
| AI 助手 | DeepSeek 接入（可切换 Mock）、AI 笔记分析、知识问答；PERSONAL 上下文融合用户资料、笔记正文、操作行为、收藏掌握、评论、校园圈与知识库；AI 内容缓存与在线 env 配置 |
| 消息通知 | 站内消息、未读数、系统消息、Redis Pub/Sub + SSE 实时推送、Android 后台前台服务保活与通知栏强提醒 |
| 存储与发布 | 本地 / 腾讯云 COS 对象存储、自定义访问域名、签名 URL 重签、APK 上传自定义文件名、App 宣传落地页与版本更新检查 |
| 管理后台 | 统计概览、用户 / 笔记 / 校园圈管理、内容审核、操作日志、AI API Key / C 端 env 在线修改、管理员账号、系统消息、开屏图、广告投放、App 宣传与版本发布 |
| Android 特色 | 纯 Kotlin + Jetpack Compose，24 个 Gradle 模块；接口联通测试模组（按任务分组累积式自检）、离线写队列同步、分享口令 / 剪贴板直达、深色模式 |

## 系统组成

```text
                    ┌──────────────────────┐
                    │  Android (Compose)   │
                    └──────────┬───────────┘
                               │ HTTPS /api/v1
┌──────────────────┐           │           ┌────────────────────────┐
│ 用户端 Web :5173 │───────────┼───────────│ C 端业务后端 :8080     │
└──────────────────┘           │           │ 认证/课程/笔记/AI/存储 │
                               │           └─────▲──────────▲───────┘
┌──────────────────┐           │                 │          │ JWT / MySQL / Redis
│ 管理端 Web :5174 │─────┐     │                 │ 代理上传 │
└──────────────────┘     │     │                 │          │
                         ▼     │           ┌─────┴──────────┴───────┐
                  ┌────────────────┐       │ B 端管理后端 :8081     │
                  │ 管理端 Web API │──────▶│ 管理/审核/推送/env配置 │
                  └────────────────┘       └────────────────────────┘
```

- C 端与 B 端共用 MySQL、Redis 与 `JWT_SECRET`，管理端 token 可透传给 C 端存储上传接口。
- B 端 `CORE_BASE_URL` 指向 C 端，用于文件上传代理与证书图片读取；C 端 `EDUSHARE_C_ENV_FILE` 支持管理端在线修改 AI env 文件。

## 技术栈

| 模块 | 主要技术 |
|---|---|
| C 端后端 | Java 17、Spring Boot 3.2.5、Spring Security、JWT、MyBatis-Plus 3.5.5、MySQL 8、Redis、SpringDoc OpenAPI、WebClient、Jsoup、Tess4J |
| B 端管理后端 | Java 17、Spring Boot 3.2.5、Spring Security、JWT、MyBatis-Plus、Redis |
| Web 前端 | Vue 3、Vite 6、Pinia、Vue Router（Hash 模式）、Element Plus、Axios、ECharts |
| Android | Kotlin、Jetpack Compose、Hilt、Retrofit + kotlinx.serialization、Room、DataStore、OkHttp、WorkManager、Coil |
| 对象存储 | 本地文件 / 腾讯云 COS（REST + COS V5 签名，支持自定义源站域名与签名 URL） |
| AI | DeepSeek API（可切换 Mock Provider） |

## 仓库结构

```text
.
├── README.md                  # 项目说明（本文件）
├── CHANGELOG.md               # 版本变更记录
├── .gitignore
├── edushare-server/           # C 端业务后端（Maven 多模块）
├── edushare-admin-server/     # B 端管理后端（Spring Boot）
├── edushare-web/              # 用户端 Web（Vue 3 + Vite）
├── edushare-admin/            # 管理端 Web（Vue 3 + Vite）
├── EduShareNext/              # Android 客户端（Kotlin + Compose，多模块）
├── EduShare_App_Logo/         # App 图标、Logo 与启动图资源
├── sql/                       # 建表、迁移、种子与测试数据脚本
├── docs/                      # API 契约、部署、AI / OCR / 存储 / 学习通模块文档
├── verify/                    # t01～t22 接口验证脚本
└── deploy/                    # Docker / Nginx 部署说明
```

## 快速开始

> 本仓库为脱敏版本，默认配置使用 `CHANGE_ME_*` 与 `*.example.com` 占位符。运行前请通过环境变量注入自己的 MySQL、Redis、JWT 与 AI / COS 配置。

### 1. 准备数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS \`edushare-test\` DEFAULT CHARSET utf8mb4;"
mysql -u root -p edushare-test < sql/schema.sql
mysql -u root -p edushare-test < sql/data.sql
# 旧库升级：按版本顺序执行 sql/db-migration-*.sql（幂等）
# 演示业务数据：mysql -u root -p edushare-test < sql/seed-realistic-data.sql
```

### 2. 启动后端（JDK 17 + Maven 3.8+）

```bash
# C 端业务后端，默认 8080
cd edushare-server
mvn -pl edushare-app -am package -DskipTests
java -jar edushare-app/target/edushare-server.jar

# B 端管理后端，默认 8081
cd ../edushare-admin-server
mvn package -DskipTests
java -jar target/edushare-admin-server-2.0.0.jar
```

健康检查：`http://localhost:8080/v3/api-docs`、`http://localhost:8081/v3/api-docs`。

### 3. 启动 Web 前端（Node.js 18+）

```bash
cd edushare-web && npm install && npm run dev     # 用户端，默认 5173
cd edushare-admin && npm install && npm run dev   # 管理端，默认 5174
```

前端 API 基地址默认指向示例域名，可通过构建期环境变量覆盖：

```bash
VITE_API_BASE_URL=http://localhost:8080/api/v1 npm run dev
```

生产构建：`npm run build`，产物位于各自 `dist/`，可由 Nginx 托管。

### 4. 构建 Android 客户端

用 Android Studio 打开 `EduShareNext/`，Sync 后运行（JDK 17、Android SDK 35、minSdk 26）。后端地址默认在 `EduShareNext/app/build.gradle.kts` 中配置为示例域名，可通过环境变量或 `gradle.properties` 覆盖：

```bash
API_BASE_URL=http://10.0.2.2:8080/api/v1/ WEB_BASE_URL=http://localhost:5173 ./gradlew assembleDebug
```

或在 `gradle.properties` 中配置 `apiBaseUrl` / `webBaseUrl`。

> **提示**：项目采用单端在线策略，同一账号在 App 与 Web 同时登录会互相挤下线，演示时请使用不同账号。

## 环境变量

| 变量 | 说明 |
|---|---|
| `DB_HOST` / `DB_PORT` / `DB_USER` / `DB_PASSWORD` | MySQL 连接（示例 `db.example.com:3306`） |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接 |
| `JWT_SECRET` | JWT 签名密钥（≥32 字节，C / B 两端必须一致） |
| `JWT_EXPIRE_HOURS` / `JWT_REFRESH_DAYS` / `JWT_WEB_REFRESH_HOURS` / `JWT_WEB_ACCESS_MINUTES` | 令牌有效期（App 7 天 / Web 2 小时） |
| `AI_PROVIDER` / `DEEPSEEK_API_KEY` / `DEEPSEEK_BASE_URL` / `AI_MODEL_NAME` | AI 配置（`mock` 或 `deepseek`） |
| `COS_SECRET_ID` / `COS_SECRET_KEY` / `COS_BUCKET` / `COS_REGION` | 腾讯云 COS 参数 |
| `COS_PUBLIC_BASE_URL` / `COS_ENDPOINT_SUFFIX` | 自定义 COS 访问域名（默认 `https://cos.example.com`） |
| `CORE_BASE_URL` | B 端访问 C 端的地址（默认 `http://127.0.0.1:8080`） |
| `EDUSHARE_CORS_ORIGINS` | 跨域允许来源（逗号分隔，默认 `*`） |
| `EDUSHARE_C_ENV_FILE` / `EDUSHARE_B_ENV_FILE` | 管理端在线编辑的 env 文件路径（默认 `/opt/edushare/c-server.env` / `/opt/edushare/b-server.env`） |
| `STORAGE_PROVIDER` | 存储后端：`local` 或 `cos` |

## 接口与验证

主要接口分组：

- 认证：`POST /api/v1/auth/register|login|refresh|logout`、`POST /api/v1/auth/change-password`
- 用户：`GET/PUT /api/v1/users/me`、头像、学校认证、个人统计
- 课程：`GET /api/v1/courses`、`/courses/all`、`/courses/{id}`、`/learningpass/**`
- 笔记：`GET/POST /api/v1/notes`、`/notes/search`、附件、点赞、收藏、评论、掌握状态
- 校园圈：`GET/POST /api/v1/campus/posts` 及评论、点赞
- AI：`/api/v1/ai/**`（分析任务、问答会话、个人报告、AI env 管理）
- 知识库：`/api/v1/knowledge/**`
- 消息：`GET /api/v1/notifications`、`/notifications/stream`（SSE）
- 存储：`POST /api/v1/storage/upload`（支持 `fileName` 自定义文件名）
- App 发布：`GET /api/v1/app-release/latest`、`GET /api/v1/app-release/landing`（匿名只读）
- 管理端：`/api/v1/admin/**`（需 ADMIN 角色，含 `/admin/app-release/**`、`/admin/app-config/splash`、`/admin/ai-env`、`/admin/advertisements` 等）

`verify/` 提供 t01～t22 接口验证脚本（Bash / PowerShell / HTTP），默认指向本地服务：

```bash
bash verify/t02_course_test.sh http://localhost:8080
```

完整接口契约见 `docs/API_CONTRACT.md`，服务启动后也可访问 Swagger UI（`/swagger-ui.html`）。

## 文档

| 文档 | 内容 |
|---|---|
| [CHANGELOG.md](CHANGELOG.md) | 版本更新日志 |
| [docs/API_CONTRACT.md](docs/API_CONTRACT.md) | 前后端接口契约 |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | 部署与运维说明 |
| [docs/AI_CONFIG.md](docs/AI_CONFIG.md) | AI 配置说明 |
| [docs/STORAGE_MODULE.md](docs/STORAGE_MODULE.md) | 对象存储模块说明 |
| [docs/LEARNINGPASS_WEBVIEW.md](docs/LEARNINGPASS_WEBVIEW.md) | 学习通抓取方案 |
| [docs/OCR_MODULE.md](docs/OCR_MODULE.md) | OCR 模块说明 |
| [docs/DEVELOPMENT_PROGRESS.md](docs/DEVELOPMENT_PROGRESS.md) | 开发进度记录 |
| [sql/DATA_MODEL_DESIGN.md](sql/DATA_MODEL_DESIGN.md) | 数据库模型设计 |
| [deploy/DEPLOY.md](deploy/DEPLOY.md) | Docker / Nginx 部署参考 |
| [verify/README.md](verify/README.md) | 接口验证脚本使用说明 |

## 脱敏与安全说明

本公开仓库相对源工程已做如下处理：

- 数据库、Redis、COS、DeepSeek、JWT 等密钥与默认密码统一替换为 `CHANGE_ME_*` 占位符；
- 数据库主机名、公网 IP、真实域名分别替换为 `db.example.com`、`server.example.com` 与 `*.example.com`；
- 文档中的个人真实姓名与本地绝对路径已替换为示例；
- 已排除构建产物（`target/`、`build/`、`dist/`、`node_modules/`、`.gradle/`）、IDE 配置、本机 `local.properties`、OCR 训练数据、运行日志与数据库备份；
- `sql/verify/docs/deploy` 等目录已一并补齐，便于完整复现项目结构。

运行前请自行注入真实环境变量，并务必替换 `JWT_SECRET`、数据库密码与 AI / COS 密钥；示例账号与演示数据仅用于本地联调，切勿直接用于生产环境。

---

© 2026 智学汇 EduShare · 用于课程学习与教学展示。
