# 统一对象存储模块（edushare-storage）

为「用户头像、上传的文件/图片、课程介绍图片及未来场景」提供统一存储能力：**文件本体存对象存储，链接与元数据写入数据库 `storage_object` 表**。

## 一、双后端

| 后端 | 标识 | 说明 | 密钥 |
|------|------|------|------|
| 本地文件系统（默认） | local | 文件落到 `./data/storage`，开箱即用 | 无需 |
| 腾讯云 COS | cos | 标准 COS V5 签名 + WebClient REST 调用，不依赖官方 SDK | 需 SecretId/SecretKey/Bucket/Region |

切换只需一个开关 `STORAGE_PROVIDER`（当前 `application.yml` 已配 cos + 密钥默认值，本地工程开箱即用）；要切回本地设 `STORAGE_PROVIDER=local`。密钥以环境变量优先，轮换时重设 `COS_SECRET_KEY` 即可覆盖，无需改代码。

## 二、配置（application.yml，环境变量覆盖）

```yaml
edushare:
  storage:
    provider: ${STORAGE_PROVIDER:local}        # local / cos
    max-size-mb: ${STORAGE_MAX_SIZE_MB:50}
    local:
      path: ${STORAGE_LOCAL_PATH:./data/storage}
      public-base-url: ${STORAGE_LOCAL_PUBLIC_BASE_URL:}
    cos:
      secret-id: ${COS_SECRET_ID:}
      secret-key: ${COS_SECRET_KEY:}
      bucket: ${COS_BUCKET:}
      region: ${COS_REGION:ap-guangzhou}
      public-base-url: ${COS_PUBLIC_BASE_URL:}    # CDN/自定义域名（可选）
      endpoint-suffix: ${COS_ENDPOINT_SUFFIX:}    # 自定义访问域名（可选）
      sign-expire-seconds: ${COS_SIGN_EXPIRE_SECONDS:3600}
```

**密钥接入方式**：用户拿到 COS API Key 后，在 IDEA 运行配置的 Environment variables 里设置 `COS_SECRET_ID`、`COS_SECRET_KEY`、`COS_BUCKET`、`COS_REGION`，并把 `STORAGE_PROVIDER=cos`，重启即可。密钥只走环境变量，不写入仓库、不写日志。

## 三、COS 签名实现说明

`cos/CosSigner.java` 实现腾讯云 COS 签名 v5（HMAC-SHA1）：
- `sign()` 生成 PUT/GET/DELETE 的 Authorization 头
- `presignUrl()` 生成预签名下载 URL（私有读桶用）
- 算法参考官方文档：https://cloud.tencent.com/document/product/436/7778

## 四、对象 key 规则

`{bizType}/{yyyy/MM}/{uuid}.{ext}`，例如 `course_intro/2026/08/ab12cd34.jpg`
- bizType 只允许字母数字下划线中划线，防注入
- 存储名服务端生成，原始文件名只存元数据，防路径穿越

## 五、接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/v1/storage/upload?file=&bizType=` | 上传文件，返回 id/objectKey/url |
| GET | `/api/v1/storage/objects/{id}` | 对象信息（含访问 URL）|
| GET | `/api/v1/storage/objects/{id}/preview` | 内联预览（图片/PDF 直接显示）|
| GET | `/api/v1/storage/objects/{id}/download` | 下载 |
| GET | `/api/v1/storage/objects/{id}/url?expireSeconds=` | 签名 URL（COS 私有读）|
| DELETE | `/api/v1/storage/objects/{id}` | 删除对象 |
| GET | `/api/v1/storage/status` | 引擎状态诊断 |

所有接口需登录（JWT），访问/删除校验上传者身份。

## 六、数据库

执行 `sql/migration_storage_object.sql`（在已建库 edushare-test 上）创建 `storage_object` 表。新库则由 `schema.sql` 自动包含。

## 七、业务接入（按 bizType 分文件夹）

各业务模块提供专用上传接口，内部调用 `StorageService.upload(userId, file, bizType)`，COS 里按 `bizType/` 自动分文件夹：

| 业务 | 接口 | bizType（COS 文件夹） | 写入字段 |
|------|------|----------------------|----------|
| 用户头像 | `POST /api/v1/users/avatar?file=` | `avatar/` | 自动写 `SysUser.avatar` |
| 课程主体介绍图 | `POST /api/v1/courses/course/{courseId}/cover?file=` | `course_intro/` | `edu_course.cover_url` |
| 开课实例介绍图 | `POST /api/v1/courses/{id}/cover?file=` | `course_intro/` | `edu_course_offering.cover_url`（覆盖主体默认图）|
| 笔记附件 | `POST /api/v1/notes/attachment?file=` | `note_file/` | 返回 URL 供正文 Markdown 引用，storage_object 记录关联 |

COS 控制台里 `avatar/2026/08/xxx.jpg`、`course_intro/2026/08/xxx.jpg`、`note_file/2026/08/xxx.jpg` 即为对应文件夹。

**迁移**：课程 cover_url 字段需执行 `sql/migration_business_storage.sql`（头像字段已有，笔记附件无需新列）。

## 八、自测

`verify/t19_storage_test.sh`（存储基础接口）、`verify/t20_business_upload_test.sh`（业务上传分文件夹，本机无 Java 工具链，需在有环境的机器执行）：
- `/storage/status`：查看当前 provider/backend
- 上传一个小图片，断言 code=200、url 非空、backend 与配置一致
- 查询对象信息、预览、生成签名 URL、删除
