# 智学汇 EduShare 服务器部署说明（server.example.com / 1panel Docker）

## 端口规划（已在项目内配好，无需再改）
| 服务 | 目录 | 端口 | 说明 |
|---|---|---|---|
| C 端用户后端 | edushare-server | 8080 | 主业务 API，含 /api/v1/storage/upload |
| B 端管理后端 | edushare-admin-server | 8081 | 管理 API，文件上传经 CORE_BASE_URL 代理到 C 端 |
| 用户端 web | edushare-web | 5173 | vite build 生成 dist，由 nginx 托管 |
| 管理端 web | edushare-admin | 5174 | 同上 |

## 域名反代与跨域处理
- 域名映射（Nginx 反代，HTTPS）：
  - C 端 API：https://api.example.com -> 8080
  - B 端 API：https://admin-api.example.com -> 8081
  - 用户端 Web：https://www.example.com -> 5173
  - 管理端 Web：https://admin.example.com -> 5174
- 两个 web 的 API 基线已**直接写死在源码默认值**（src/api/index.js 的 API_BASE），构建后 dist 自动内嵌服务器地址：
  - 用户端 -> https://api.example.com/api/v1
  - 管理端 -> https://admin-api.example.com/api/v1
- 管理端上传、证书图代理图片均使用 API_BASE 绝对地址，不再依赖 5174 同源反代。
- Android：build.gradle.kts 默认 API_BASE_URL=https://api.example.com/api/v1/、WEB_BASE_URL=https://www.example.com（分享链接变为 https://www.example.com/#/share/...）；可用环境变量 API_BASE_URL / WEB_BASE_URL 或 gradle.properties 的 apiBaseUrl / webBaseUrl 覆盖。
- 两个后端均开启全局 CORS：allowedOriginPatterns 默认 *（可通过环境变量 EDUSHARE_CORS_ORIGINS 收紧为逗号分隔来源列表，例如 https://www.example.com,https://admin.example.com）、allowCredentials=true、放行 OPTIONS；Bearer Token、跨域上传与 SSE withCredentials 均已放行。
- 如需切换地址，可设置构建期环境变量 VITE_API_BASE_URL 覆盖，或直接改 src/api/index.js 的 API_BASE 默认值后重新 build。

## 编译（在服务器或有工具链的机器）
```bash
# C 端后端
cd edushare-server && mvn -pl edushare-app -am package -DskipTests
# 产物：edushare-app/target/edushare-server.jar（当前版本 2.0.0）

# B 端后端
cd edushare-admin-server && mvn package -DskipTests
# 产物：target/edushare-admin-server-2.0.0.jar（当前版本 2.0.0）

# 两个 web
cd edushare-web && npm i && npm run build     # 产物 dist/
cd edushare-admin && npm i && npm run build   # 产物 dist/
```

## Docker 运行（1panel 建 4 个容器）
后端镜像用 eclipse-temurin:17-jre；web 用 nginx:alpine 挂载 dist 到 /usr/share/nginx/html。
- 后端容器需设置环境变量（见下），并把 8080/8081 映射到宿主机同名端口。
- B 端容器需能访问 C 端：CORE_BASE_URL 默认 https://api.example.com（容器与宿主机均可访问该 HTTPS 反代，避免 localhost/::1 或 IP 直连失败）。

## 环境变量（两个后端共用，务必显式设置覆盖默认值）
DB_HOST / DB_PORT / DB_USER / DB_PASSWORD：MySQL（现默认指向腾讯云 db.example.com:23946）。
REDIS_HOST / REDIS_PORT / REDIS_PASSWORD：Redis（现默认 server.example.com:6379）。
JWT_SECRET：≥32 字节，两个后端必须一致（现默认同一开发密钥，生产务必替换）。
CORE_BASE_URL：B 端代理上传用，默认 http://server.example.com:8080。
AI_PROVIDER / DEEPSEEK_API_KEY：AI 能力。
COS_SECRET_ID / COS_SECRET_KEY / COS_BUCKET / COS_REGION：对象存储（默认已配腾讯云 COS）。

## 数据库
sql/ 目录为全部建表与迁移脚本。全新库依次执行 schema.sql、data.sql，再按版本号执行 db-migration-* 增量脚本；开屏图表对应 db-migration-v18-splash.sql。

**操作日志写入修复**：现网库必须执行 db-migration-v19-operation-log-fix.sql（幂等），补齐 sys_operation_log 的 username/success/detail 三列，否则用户/管理员操作日志会因 Unknown column 写入失败（业务代码静默吞异常，表面无报错但日志表无数据）。全新库执行修正后的 schema.sql 已含这三列，无需再跑 v19。

**学校 ID 口径统一**：现网库须执行 db-migration-v24-school-id-sync.sql（幂等），把已认证用户的 sys_user.school_id 回填/纠正为 cert_school_id（均为 edu_school.id），否则用户资料、仅本校课程、管理端学校分布统计读 school_id 会为空。v20（cert_report_image_url）、v21/v22（广告）、v23（默认收藏夹）亦需按版本执行。

**App 宣传页与版本发布**：现网库须执行 db-migration-v25-app-release.sql（幂等），新增 app_release（版本发布/更新日志，version_code 唯一，is_current 标记当前发布版本）与 app_landing_config（App 名、宣传语、介绍、开发团队、网页版入口、应用截图 JSON）两表并写入 1.0.0 初始版本。管理端「App 宣传与版本」页可编辑全部内容并上传 APK（`/api/v1/admin/upload?bizType=apk&objectKeyOnly=true`，B 端需放开 multipart 至 50MB）；C 端匿名接口 `GET /api/v1/app-release/latest`（App 更新检查）与 `GET /api/v1/app-release/landing`（落地页，下载地址按 objectKey 实时重签）已加入安全白名单。

**真人感业务数据**：现网库可执行 `sql/seed-realistic-data.sql`（幂等追加，不清空、不覆盖已有数据）。新增 10 所学校（保留 id=1 四川大学锦江学院）、14 名已认证学生（密码 123456，真实中文姓名与专业简介）、10 门课程与 10 个开课实例及课程成员、12 个章节与 7 个知识点、16 篇非模板化学习笔记（SHARED+APPROVED，绑定真实开课实例，含点赞/收藏/评论）、12 条校园圈帖子（含本校可见与全校园可见，含点赞/评论与计数回填）。已弃用 `seed-demo-data.sql` / `seed-campus-posts.sql` 的虚构大学与模板数据，勿再执行 `reset-all-data.sql` 清空现网真实数据。

## 管理端在线修改 C 端 AI env（需挂载 env 文件）

C 端容器必须把宿主机 env 文件挂载到 `/opt/edushare/c-server.env`（或通过环境变量 `EDUSHARE_C_ENV_FILE` 指定容器内的挂载路径），并确保 C 端进程以 `--env-file /opt/edushare/c-server.env` 启动、对该文件有读写权限。文件格式每行 `KEY=VALUE`，白名单键：`DEEPSEEK_API_KEY` / `DEEPSEEK_BASE_URL` / `AI_MODEL_NAME` / `AI_PROVIDER`。

管理端「AI API Key 管理」页的「C 端 env 配置」卡片可读写该挂载文件；保存后**必须重启 C 端容器**使新 env 进入 Java 进程（Java 进程无法修改自身环境变量）。明文只在内网 B→C 转发并写入挂载文件，不回显、不写操作日志。未挂载 env 文件时写操作会返回「写入 env 文件失败」。

B 端也支持读取自己的 env 文件：把宿主机 env 文件挂载到 B 端容器 `/opt/edushare/b-server.env`（或设置 `EDUSHARE_B_ENV_FILE` 指定路径），B 端会优先读取进程 env，其次读取该文件；管理端「AI API Key 管理」页顶部会显示 B 端 env 是否已配置 DEEPSEEK_API_KEY 及掩码。

## 登录会话策略（App 空闲 7 天 / Web 空闲 2 小时）

单端在线（同账号同一时间仅一个有效会话）：另一台设备或另一端登录会把原设备挤下线并提醒；同一台设备重新登录只替换会话、不产生「另一设备登录」下线提醒（客户端登录时传 `deviceId`：App 用 ANDROID_ID、Web 用本地持久化 UUID，旧客户端未传时按同设备处理以免误报）。`UserSessionStore` 仍用单 key `edushare:session:{userId}`（Redis，值含 sid|平台|deviceId），每次真实操作自动续期（滑动过期）：App 空闲 7 天失效、Web 空闲 2 小时失效；SSE 长连接与前端标记 `X-Edushare-Passive: 1` 的后台轮询只校验不续期。JWT 长 token（refresh）按平台设置有效期并通过 `/api/v1/auth/refresh` 滑动换发新 token；Web 端 access token 默认 60 分钟（`JWT_WEB_ACCESS_MINUTES`）以触发静默续期。参数：`JWT_REFRESH_DAYS:7`、`JWT_WEB_REFRESH_HOURS:2`、`JWT_WEB_ACCESS_MINUTES:60`。**升级后旧会话格式不再识别，所有用户需重新登录一次**；退出登录只作废当前会话。无需数据库迁移。

## COS 自定义域名与 APK 自定义文件名

- COS 上传/读取/删除与签名 URL 默认使用自定义源站域名 `https://cos.example.com`（CNAME 指向 `CHANGE_ME_COS_BUCKET.cos.ap-chengdu.myqcloud.com`）；由 `edushare.storage.cos.public-base-url` 与 `edushare.storage.cos.endpoint-suffix` 默认值提供，可用环境变量 `COS_PUBLIC_BASE_URL` / `COS_ENDPOINT_SUFFIX` 覆盖。网站端使用 `fetch` 下载附件时，请在 COS 控制台为该自定义域名配置 CORS 允许前端来源。
- 管理端上传 APK 时可填写自定义文件名（admin upload 新增可选表单字段 `fileName`，经 B 端 `/api/v1/admin/upload` 透传到 C 端 `/api/v1/storage/upload`）：对象 key 形如 `apk/yyyy/MM/文件名.apk`，后端会清洗非法字符、强制扩展名与上传文件一致、无后缀时自动补全；不填写仍使用 uuid 文件名。

## APK 上传与 Nginx 大文件限制

- 管理端「App 宣传与版本」上传 APK 的链路：`edushare-admin` → B 端 `POST /api/v1/admin/upload`（50MB / 60MB multipart）→ C 端 `POST /api/v1/storage/upload`（50MB / 60MB multipart）→ COS 自定义域名 `https://cos.example.com`。
- 管理端 Web 若由 Nginx 反代到 8081，**必须在对应 server/location 配置 `client_max_body_size 60m;`**（默认 1m 会直接返回 413，前端只提示「上传失败」）；修改后 `nginx -s reload`。
- 实测通过自定义域名上传 COS：2MB 约 3.6s、12MB 约 21s、32MB 约 56s，50MB 约 90s；因此 C 端 COS 主域名上传超时 120s、失败回退默认源站域名 180s，B 端代理上传等待 300s。
- 若仍失败，先打开浏览器 F12 Network 查看 `/admin/upload` 的 HTTP 状态与响应 message，再查 B 端与 C 端日志中的 `上传 COS 失败` / `上传对象失败`。

- 实测服务器到腾讯云 COS 出口带宽约 132 KB/s（10MB APK 直连 C 端 8080 耗时 75.7s，26MB 真实 APK 成功落库；49MB 按此速率约需 370s）。因此 C 端 COS PUT 等待上限设为 480s、HttpClient 响应超时 540s，B 端代理等待 480s；仅连接失败才回退 COS 默认源站域名（自定义域名与默认源站同解析到一组 COS IP，读取/写入超时回退无收益）。
- 若需稳定上传接近 50MB 的 APK，建议先排查服务器到 COS 出口链路/联系云厂商核查限速，或改用分片上传；仅放宽超时会显著延长用户等待，不解决带宽瓶颈。Nginx 管理端反代同样需 `proxy_read_timeout 540s;`。
## 健康检查
- C 端：http://server.example.com:8080/v3/api-docs
- B 端：http://server.example.com:8081/v3/api-docs
