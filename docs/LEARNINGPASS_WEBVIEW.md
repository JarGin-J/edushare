# 学习通课程导入链路（WebView 抓取）— T11 实现指引

> 用户确认（2026-12-04）：采用「WebView 用户登录 + 拦截课程列表响应」方案。
> 当前状态：后端 `/api/v1/learningpass/import|match` 已按统一 JSON 契约完成（T03，18/18 PASS）。
> 本文件只定义 Android 端抓取与衔接方式；T11 实现课程库页面时按此落地。

## 1. 链路流程

```
用户点「导入学习通课程」
        │
        ▼
WebView 打开手机版登录页 https://passport2.chaoxing.com/mlogin（移动版 UA + adjustResize）
        │
        ▼
用户在网页内自行输入账号密码并登录（App 不接触密码）
        │
        ▼
进入课程列表页，页面内部发起 POST：
https://mooc1-1.chaoxing.com/mooc-ans/visit/courselistdata
        │
        ▼
注入的 JS 捕获该 POST 的响应 JSON
        │
        ▼
JS Bridge 回传课程 JSON → App 解析为 ImportedCourseDTO[]（统一 JSON）
        │
        ▼
POST /api/v1/learningpass/import（携带 JWT）→ 后端匹配与归集
        │
        ▼
展示结果：added / existing / updated / unmatched / archived
```

## 2. 安全红线（设计文档 3.6，必须遵守）

- **不向智学汇服务器提交学习通账号或密码**——登录完全发生在 WebView 内的 chaoxing.com 页面，App 只拿课程元数据。
- 不保存学习通密码与会话凭证，不写入 Room / DataStore / 日志。
- 不绕过验证码与访问控制；只处理用户授权、页面正常可见的课程元数据。
- 不读取成绩、作业等非必要信息。
- **JS Bridge 限制可信来源**：仅对 `chaoxing.com` 域名的页面注入脚本并开放 `@JavascriptInterface` 回调；其它域名不得调用。

## 3. 抓取实现方向（T11）

Android WebView 的 `shouldInterceptRequest` 只能拦请求、拿响应体困难，采用**注入 JS hook** 方式：

1. `WebViewClient.onPageFinished` 时，仅当当前 URL host 匹配 `chaoxing.com`，用 `evaluateJavascript` 注入 hook 脚本。
2. 脚本包装 `XMLHttpRequest.prototype.open/send`（及 `fetch`），识别 URL 含 `courselistdata` 的请求，在响应就绪时取 `responseText`。
3. 通过 JS Bridge 把 JSON 字符串回传给 App：`window.EduShareBridge.onCourseList(json)`。
4. App 侧 `@JavascriptInterface onCourseList(String json)` 接收 → 解析 → 组装 `CourseImportRequest` → 调后端 import。

> 注意：hook 需在页面自身脚本注册 XHR 之前注入（用 `addJavascriptInterface` + 早注入，或 `WebChromeClient` 时机前移），避免漏掉首次请求。T11 实测时按页面实际加载时序调整。

## 4. 字段映射（待实测确认）

后端 `ImportedCourseDTO` 六个字段，需按 `courselistdata` 真实响应 JSON 映射：

| 后端字段 | 含义 | 来源（待抓包确认） |
|----------|------|--------------------|
| `courseName` | 课程名称 | 响应中的课程名字段 |
| `teacherName` | 授课教师 | 响应中的教师字段 |
| `schoolName` | 学校 | 页面/响应中的学校字段（可能缺失） |
| `semester` | 学期 | 响应中的学期字段（可能缺失） |
| `courseCode` | 课程编号 | 响应中的课程编号（可能缺失） |
| `classCode` | 教学班编号 | 响应中的班级/教学班编号（可能缺失） |

- 允许字段缺失（`ImportedCourseDTO` 全部可空），缺失项置 `null`，不要臆造。
- **真实响应字段名必须在 T11 抓包后确认**，本文档不预设具体 key；映射写在 Android 侧解析处，与后端契约无关。

## 5. 与后端的衔接（无需改后端）

- 课程匹配、五类结果分类、歧义候选、同步任务均由 T03 后端完成，Android 只负责：
  - 抓取 → 统一 JSON → `POST /api/v1/learningpass/import`
  - 歧义时展示 `CourseMatchDTO` 候选列表，用户点选后调用确认加入。
- **注意**：`LearningPassController` 当前没有单独的 confirm 端点；`confirmAndJoin` 走的是 `POST /api/v1/courses/{id}/join`（`joinSource` 传 `LEARNING_PASS`）。T11 歧义确认按此调用。若希望有专用端点，届时再补。

## 6. 失败兜底

- 抓取失败 / 页面结构变化 / 登录超时：保留手动录入课程的备用方式（FR-013），用户手动填 `ImportedCourseDTO` 六字段后走同一 import 接口。

---

## 7. 后端抓取方案（Cookie 会话复用 + Jsoup，已实现）

> 这是与「前端 WebView JS 抓取」并行的**第二条导入路径**。用户已授权：仅把登录后的**会话 Cookie**（不含账号密码）提交后端复用；账号密码永不提交、Cookie 只存内存不落库不写日志（视为对 SRS 第 451 行"登录凭证不得提交后端"的修订，仅针对会话 Cookie）。

### 已证实 / 未证实边界

- **已证实（HAR）**：根目录请求 `POST /mooc-ans/visit/courselistdata`，参数 `courseType=1&courseFolderId=0&baseEducation=0&superstarClass=&courseFolderSize=1`，返回 HTML 含课程列表。
- **未证实**：文件夹内部课程的请求协议。HAR 只见 `<!--文件夹列表-->` 注释、无实际文件夹节点。因此**不编造文件夹接口**，先完成根目录，遍历只留带防护的骨架（深度≤3、去重、限频位置预留）。

### 后端接口（前缀 /api/v1/learningpass/chaoxing）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/session` | 导入会话 Cookie（body: `{cookie, referer?}`），按用户隔离、TTL 过期 |
| DELETE | `/session` | 清除当前用户会话 |
| GET | `/courses?recursive=false` | 抓取课程，返回统一 JSON（文件夹层级 + 扁平去重课程） |
| POST | `/courses/import?recursive=false` | 抓取并直接走现有课程匹配导入流程 |

### 输出 JSON 结构

```json
{
  "code": 200, "message": "success",
  "data": {
    "success": true,
    "total": 6,
    "folders": [{"folderId":"0","folderName":"全部课程","courses":[...],"children":[]}],
    "courses": [
      {"courseId":"...","clazzId":"...","personId":"...","courseName":"...",
       "teacher":"...","semester":"...","coverUrl":"...","courseUrl":"...",
       "folderId":"0","folderName":"全部课程"}
    ]
  }
}
```

### 解析与去重

- Jsoup 多选择器容错（`#courseList li.course` / `li.course` / `[courseid]` 等），字段优先取 `title` 属性（比可见文本稳定）。
- **三键去重**：`courseId + "_" + clazzId + "_" + personId`，绝不按 `courseName` 去重（同名不同班级会被错误合并）。
- 检测登录跳转页：HTTP 200 也可能是登录页，用 `looksLikeLoginPage()` 识别并提示重新导入 Cookie，不只看状态码。

### 代码位置

`edushare-server/edushare-learningpass/src/main/java/com/edushare/learningpass/chaoxing/` 下：
`config/` 无（TTL 走 application.yml `edushare.chaoxing.session-ttl-minutes`）、
`session/`（ChaoxingSession / ChaoxingSessionStore）、
`service/`（ChaoxingCourseFetchService）、
`parser/`（CourseHtmlParser）、
`dto/`（Course/Folder/Result/SessionImportRequest）、
`controller/`（ChaoxingController）。

### 待办（需抓包确认后补）

1. 进入学习通文件夹的真实请求（URL/Method/参数/响应），确认后填 `fetchFolderSkeleton()` 的 TODO 位置。
2. 用真实 HAR 校验 `#courseList li.course` 选择器与 `title` 字段是否匹配；如不符调整 `CourseHtmlParser` 的选择器数组。
3. 会话 TTL、限频间隔按实测调整。
