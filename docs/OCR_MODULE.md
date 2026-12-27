# 图片 OCR 识别模块（edushare-ocr）

后端新增独立模块 `edushare-ocr`，提供图片文字识别。**以本地识别模型为主**，大模型视觉 API 为可选通道。

## 一、双通道设计

| 通道 | 引擎 | 特点 | 适用 |
|------|------|------|------|
| local（默认/重点） | Tess4J（Tesseract 5 原生库） | 完全本地、不上传图片、不耗 API Key、免费、隐私好 | 笔记/作业/文档拍照识别 |
| api（可选） | 视觉大模型 `/chat/completions` | 复杂版面/手写体更强，需外网与 Key | 本地识别效果不佳时 |
| auto | 本地优先，失败自动降级 API | 兼顾隐私与效果 | 生产推荐（配好 API 后） |

## 二、本地模型（重点）

### 依赖
- `net.sourceforge.tess4j:tess4j:5.8.0`：内含 Tesseract 原生库（Windows/Linux/Mac x86_64），Maven 自动下载，**无需单独安装 Tesseract 程序**。
- 预处理纯 Java `BufferedImage` 实现（灰度 → 自动对比度 → Otsu 二值化 → 双线性缩放），不引入 OpenCV，避免 native 库部署风险。

### 训练数据（关键）
Tesseract 需要语言训练数据 `*.traineddata`，Apache 2.0 协议，**本项目不随仓库附带二进制文件**，请按下面方式准备：

1. 下载训练数据（任选）：
   - 官方 tessdata：`https://github.com/tesseract-ocr/tessdata`（快速模型）
   - 官方 tessdata_best：`https://github.com/tesseract-ocr/tessdata_best`（精度更高、体积更大）
   - 简体中文 `chi_sim.traineddata`、英文 `eng.traineddata`
2. 放到配置目录（默认 `./tessdata`，即后端进程工作目录下），例如：
   ```
   edushare-server/tessdata/chi_sim.traineddata
   edushare-server/tessdata/eng.traineddata
   ```
   或在 IDEA 运行配置的 Working directory 下放 `tessdata/`。
3. 多语言用 `+` 连接：`chi_sim+eng`。
4. 可通过环境变量 `OCR_TESSDATA_PATH` 指定绝对路径，`OCR_LANGUAGE` 指定语言组合。

> 训练数据是「可替换的本地模型」：换目录/换语言包即可扩展识别语言，无需改代码。未放训练数据时 `available()=false`，接口会返回 `7001 OCR_ENGINE_UNAVAILABLE` 并在 `message` 里给出缺失诊断，应用不会启动失败。

### 提升识别率的预处理
- 拍照件建议 `OCR_SCALE=2.0`（放大 2 倍），小字可设 3.0。
- `OCR_PSM`：6=单块文本（默认，适合笔记段落），7=单行，11=稀疏文本，3=全自动。
- `OCR_OEM=3`：LSTM 神经网络模式（推荐），需 tessdata_best/fast 训练数据。

## 三、配置项（application.yml，均可用环境变量覆盖）

```yaml
edushare:
  ocr:
    engine: ${OCR_ENGINE:local}          # local / api / auto
    tessdata-path: ${OCR_TESSDATA_PATH:./tessdata}
    language: ${OCR_LANGUAGE:chi_sim+eng}
    oem: ${OCR_OEM:3}
    psm: ${OCR_PSM:6}
    scale: ${OCR_SCALE:2.0}
    preprocess: ${OCR_PREPROCESS:true}
    max-image-mb: ${OCR_MAX_IMAGE_MB:10}
    api:
      enabled: ${OCR_API_ENABLED:false}
      base-url: ${OCR_API_BASE_URL:https://api.openai.com/v1}
      api-key: ${OCR_API_KEY:}
      model: ${OCR_API_MODEL:gpt-4o-mini}
      timeout-seconds: ${OCR_API_TIMEOUT_SECONDS:60}
```

大模型通道为 OpenAI 兼容 `/chat/completions` 协议，视觉模型（gpt-4o/-mini、通义千问 VL 等）均可对接；密钥只在服务端，不写入仓库。

## 四、接口

### POST /api/v1/ocr/recognize
请求体：
```json
{
  "imageBase64": "data:image/png;base64,......",
  "engine": "local",
  "preprocess": true,
  "psm": 3
}
```
或按已上传文件识别：
```json
{ "fileId": 12, "engine": "auto" }
```
- `engine` 为空时用全局默认；可单请求覆盖 local/api/auto。
- `psm`（可选）单次覆盖页面分割模式：`3`=全自动分块（文字分散在多区域时更好）、`6`=单块文本（默认，适合整段）、`11`=稀疏文本、`7`=单行。不传则用全局 `OCR_PSM`。
- 若深底白字识别差，预处理已内置自动反色（暗像素过半时反转为白底黑字）。
- 返回标准 `Result<OcrResult>`：`text` 全文、`lines` 分行、`engine`、`model`、`confidence`（本地有，api 为 -1）、`elapsedMs`、`fallback`、`warning`。

### GET /api/v1/ocr/status
返回引擎状态诊断：策略、本地是否可用、训练数据逐语言 OK/缺失、API 是否配置、模型名。用于排查"为什么识别不了"。

## 五、自测
脚本：`verify/t17_ocr_test.sh`（本机无 Java/工具链，需在有环境的机器执行）。
- `GET /ocr/status`：检查本地引擎/训练数据状态。
- `POST /ocr/recognize`（本地）：用一张简单文字图 base64，断言 code=200、text 非空、engine=local。
- 未配置 API 时请求 `engine=api` 应返回明确错误码 7004，而非 500。
