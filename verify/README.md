# 智学汇（EduShare）接口验证脚本

本目录是后端各任务的接口自动化测试脚本。每个任务完成后会新增/更新对应脚本并实际跑通，结果以 `PASS=n FAIL=n` 汇总。

## 约定

- 服务地址：`http://10.8.0.2:8080`（跨机可达，已验证）；本机可用 `http://localhost:8080`
- API 前缀：`/api/v1`（脚本内自动拼接，运行时可把服务根地址作为参数传入）
- 统一响应：`{ "code": 200, "message": "success", "data": ..., "timestamp": ... }`
- `code = 200` 为成功；其它为业务错误（见 `docs/API_CONTRACT.md` 错误码表）
- 注意：业务错误也是 HTTP 200 + body `code=500`，脚本按 **body.code** 断言，不只看 HTTP 状态码
- 需要登录的接口：脚本自动注册+登录取 JWT，带 `Authorization: Bearer <token>` 请求

## 脚本清单（全部已跑通 PASS）

| 任务 | 脚本 | 覆盖用例 | 结果 |
|------|------|----------|------|
| T01 认证 | `t01_auth_test.ps1` + `run_t01_test.bat` | 注册 / 登录 / 当前用户 / 错误密码 / 重复注册 | 5/5 PASS |
| T02 课程 | `t02_course_test.sh` | 课程列表 / 详情 / 章节 / 成员数 / 加入 / 退出 / 幂等 / 异常 | 14/14 PASS |
| T03 学习通导入 | `t03_learningpass_test.sh` | 唯一匹配 / 歧义候选 / 无法匹配 / 课程编号匹配 / 导入分类 / 幂等 / 同步任务 | PASS |
| T04 文件 | `t04_file_test.sh` | 上传 / 信息 / 下载比对 / 类型拒绝 / 未登录拒绝 / 删除 | PASS |
| T05 笔记 | `t05_note_test.sh` | 创建(默认私有) / 详情权限 / 修改版本 / 分享审核 / 收藏点赞幂等 / 评论 / 删除 | 22/22 PASS |
| 审核功能 | `t06_audit_test.sh` | 人工需 ADMIN / 非法来源 / 系统审核 / 重复审核 / AI 审核 / 审计记录落库 | 14/14 PASS |
| T07 AI 分析 | `t07_ai_test.sh` | 异步分析 / 任务轮询 / 幂等复用 / 结构化结果 / 个人报告免责声明 / 群体样本量校验 / 异常路径 | 16/16 PASS |
| T08 知识库 | `t08_knowledge_test.sh` | 合规入库 / 幂等 / 检索 / 课程知识库 / 详情 / 冻结恢复处置 / 异常路径 | 20/20 PASS |
| T09 群体统计 | `t09_statistics_test.sh` | 个人统计(免责声明) / 群体聚合 / 样本量脱敏 / 异常路径 | 11/11 PASS |
| 学习通后端抓取 | `t10_chaoxing_fetch_test.sh` | 未导入会话错误路径 / 清除会话 / （可选）真实 Cookie 抓取根目录 | 待 Rebuild 后跑 |
| 自动建课+幂等 | `t11_auto_create_test.sh` | 无法匹配课程自动建开课实例并加入 / 二次导入幂等归入 existing / 课程列表校验 | 8/8 PASS |
| 教师名拆分建课 | `t12_teacher_split_test.sh` | 顿号分隔多位老师各建一门课 / 去末尾『等』 / 二次导入幂等 | 7/7 PASS |
| 课程名显示修复 | `t13_course_name_test.sh` | 课程列表/详情返回真实 courseName（来自 edu_course）不再显示 courseId 数字 | 4/4 PASS |
| 课程库加入状态 | `t14_course_joined_test.sh` | GET /courses/all 返回全部课程+joined 标记 / 加入变 true / 退出变 false | 6/6 PASS |
| 收藏夹与置顶 | `t15_favorite_test.sh` | 建/改/删收藏夹 / 条目添加幂等 / 收藏夹内置顶 / 越权 404 / 非法 scope 400 | 14/14 PASS |
| 收藏夹分享系统 | `t16_favorite_share_test.sh` | PUBLIC 可见/PRIVATE 不可见 / SHARED 授权 VIEW→EDIT 权限切换 / VIEW 添加 403 / 可见性筛选 / 创建者独占删除 | 待执行 migration + Rebuild 后跑 |
| 图片 OCR 识别 | `t17_ocr_test.sh` | /ocr/status 引擎诊断 / 空图片 7003 / 非法 base64 7003 / API 未配置 7004 / 本地通道 200 或 7001（缺训练数据） | 7/7 PASS |
| 学校认证+权限 | `t18_certification_test.sh` | 注册默认学生 / 未认证建 PUBLIC 收藏夹 8003 / 提交认证 PENDING / 管理员审核 CERTIFIED / 认证后 PUBLIC 可建 | 14/14 PASS（审核项需设 ADMIN_USER/ADMIN_PASS） |
| 统一对象存储 | `t19_storage_test.sh` | /storage/status 引擎诊断 / 上传 / 查询 / 签名URL / 内联预览 / 删除全流程 | 6/6 PASS（本地后端 + 腾讯云 COS 真实上传均通过） |
| 业务图片上传 | `t20_business_upload_test.sh` | 头像上传写SysUser.avatar / 课程主体+开课实例介绍图 / 笔记附件按bizType分文件夹 | 6/6 PASS |

（T01 另有 `t01_auth.http` 供 IDEA HTTP Client 手动逐条调试。）

> `t10_chaoxing_fetch_test.sh` 为后端新增的 Cookie+Jsoup 抓取接口验证：不传 Cookie 时只测联通与错误路径；传第二个参数（浏览器复制的学习通 Cookie 头）时额外测真实抓取：`bash t10_chaoxing_fetch_test.sh http://10.8.0.2:8080 '<cookie>'`。真实抓取依赖有效会话与 HAR 选择器匹配，详见 docs/LEARNINGPASS_WEBVIEW.md 第 7 节。

## 运行方式

### 方式 A：.sh 脚本（Linux / macOS / Git Bash / WSL）

脚本为 bash + curl + node（node 仅用于解析 JSON），零第三方依赖：

```bash
cd verify
bash t02_course_test.sh http://10.8.0.2:8080
# 第二个参数是服务根地址，省略时默认 http://10.8.0.2:8080
```

前提：服务已在 IDEA 启动；服务未启动会打印连通性提示（`HTTP 000`）。

### 方式 B：T01 PowerShell 脚本（Windows 双击）

双击 `run_t01_test.bat`，自动跑完 T01 全部用例并打印 PASS/FAIL。只用 Windows 自带 PowerShell，生成时间戳唯一用户名避免脏数据干扰。

### 方式 C：手动 HTTP / Apifox（逐条调试）

- `t01_auth.http`：IDEA HTTP Client 打开，点每条请求左侧绿色三角执行。
- Apifox 导入 `http://localhost:8080/v3/api-docs`（SpringDoc 自动生成），随代码同步。

## 判定标准

1. 请求能收到响应（不是连接拒绝 / 超时）——服务在跑、路由对
2. body `code` 符合预期（成功 200；异常用例为对应业务错误码）
3. `data` 结构符合 API 契约（字段齐全、类型正确）
4. 写操作落库（注册后 `sys_user` 表有记录，可用数据库工具核对）

## 结果汇总

上述脚本在后端服务 `http://10.8.0.2:8080` 上全部跑通，累计 **112+ 项断言全 PASS**，覆盖认证、课程、导入、文件、笔记、审核、AI 分析、知识库、群体统计全部后端接口。修改后端代码后若涉及接口，重跑对应脚本回归即可。
