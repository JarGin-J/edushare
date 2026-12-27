# 智学汇（EduShare）服务端部署文档

**对应设计文档：** EDUSHARE-SDD-001 第 10 章

## 环境要求

- Ubuntu Linux
- JDK 17（或 21）
- MySQL 8
- Nginx（HTTPS）
- Redis / MinIO：按实际需要引入，MVP 非前置条件

## 部署结构

```
Android App → Nginx(HTTPS) → Spring Boot → MySQL / 文件存储 / DeepSeek API
```

## 步骤

1. **初始化数据库**

   ```bash
   mysql -u root -p < sql/schema.sql          # 自动建库 edushare-test 并建全部表
   mysql -u root -p < sql/data.sql            # 初始化示例数据
   # 若是对已有库增量升级（加审核角色/来源字段）：
   mysql -u root -p edushare-test < sql/migration_audit.sql
   ```

2. **配置环境变量**（敏感信息不写入仓库）

   | 变量 | 说明 | 示例 |
   | ---- | ---- | ---- |
   | DB_HOST / DB_PORT | 数据库地址 | localhost / 3306 |
   | DB_USER / DB_PASSWORD | 数据库账号 | edushare / ****** |
   | JWT_SECRET | JWT 密钥（≥32 字节） | ****** |
   | FILE_STORAGE_PATH | 文件存储目录 | /data/edushare/files |
   | FILE_MAX_SIZE_MB | 上传大小上限 | 20 |
   | AI_PROVIDER | mock / deepseek | mock |
   | DEEPSEEK_API_KEY | AI 密钥（仅服务端） | ****** |
   | AI_MODEL_NAME / AI_MODEL_VERSION | 模型标识 | deepseek-chat / v1 |
   | AI_MIN_PARTICIPANTS | 群体分析最低人数 | 5 |

3. **构建与启动**

   ```bash
   cd edushare-server
   mvn -pl edushare-app -am package -DskipTests
   java -jar edushare-app/target/edushare-server.jar
   ```

   健康检查：启动后访问 `http://<host>:8080/swagger-ui.html`。

4. **Nginx HTTPS（示例）**

   ```nginx
   server {
       listen 443 ssl;
       server_name api.example.com;
       ssl_certificate     /path/fullchain.pem;
       ssl_certificate_key /path/privkey.pem;
       location / {
           proxy_pass http://127.0.0.1:8080;
           proxy_set_header Host $host;
           proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
           proxy_set_header X-Forwarded-Proto $scheme;
       }
   }
   ```

## 接口验证

服务启动后，用 `verify/` 下的自动化测试脚本逐任务回归（详见 `verify/README.md`）：

```bash
cd verify
bash t07_ai_test.sh http://10.8.0.2:8080     # 第二个参数为服务根地址
```

T01–T09 脚本覆盖认证、课程、导入、文件、笔记、审核、AI 分析、知识库、统计全部接口，当前全部 PASS。脚本按 body 中的业务 `code` 断言（业务错误同为 HTTP 200），能区分网络不通（HTTP 000）、鉴权失败与业务异常。

## 安全注意事项

- JWT_SECRET、DEEPSEEK_API_KEY、数据库密码必须通过环境变量注入，不得提交 Git。
- Android 客户端使用 HTTPS，API Base URL 在 `BuildConfig.API_BASE_URL` 配置。
- 学习通密码与会话凭证不得上传到本服务端。
- 正式入库知识内容默认长期保存，不设置学期结束自动清理任务。
