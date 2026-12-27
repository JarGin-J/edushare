# 智学汇（EduShare）AI Prompt 与模型配置说明

**对应设计文档：** EDUSHARE-SDD-001 第 7 章、需求规格 FR-029~FR-047

## 模型配置（application.yml 环境变量）

| 配置 | 说明 | 默认 |
| ---- | ---- | ---- |
| edushare.ai.provider | mock / deepseek | mock |
| edushare.ai.api-key | DeepSeek 密钥（仅服务端，环境变量 DEEPSEEK_API_KEY） | 空 |
| edushare.ai.base-url | API 地址 | https://api.deepseek.com |
| edushare.ai.model-name | 模型名称 | deepseek-chat |
| edushare.ai.model-version | 模型版本 | v1 |
| edushare.ai.min-participants | 群体分析最低人数 | 5 |

## 两种实现

- **MockAiProvider**（provider=mock，默认）：返回符合结构化契约的可预测结果，用于本地开发与联调，无需真实密钥。
- **DeepSeekAiProvider**（provider=deepseek，**已实现**）：通过 WebClient 调用 DeepSeek `/chat/completions`，`response_format=json_object` 强制结构化输出，解析后按 JSON 契约规范化为 `NoteAnalysisResult`（分数裁剪 0-100、置信度裁剪 0-1、列表判空、缺失字段安全默认）。密钥只保存在服务端，不写入 Android。

**启用真实接入**：设置环境变量 `AI_PROVIDER=deepseek` 且 `DEEPSEEK_API_KEY=<你的密钥>`，重启服务。可选 `DEEPSEEK_BASE_URL`（默认 https://api.deepseek.com）、`AI_MODEL_NAME`（默认 deepseek-chat）。未配置密钥时启动不报错，但调用分析会抛出「DEEPSEEK_API_KEY 未配置」，此时请切回 `AI_PROVIDER=mock`。

## 结构化输出契约（设计文档 7.3）

```json
{
  "summary": "本篇笔记主要介绍 Java 面向对象基础",
  "completeness": 85,
  "accuracy": 90,
  "logic": 88,
  "knowledgePoints": [
    { "name": "封装", "coverage": 90, "confidence": 0.92,
      "evidence": "笔记中介绍了访问控制和属性隐藏" }
  ],
  "possibleErrors": [
    { "content": "疑似错误原文", "reason": "与常见定义不一致",
      "suggestion": "建议核对教材相关章节" }
  ],
  "suggestions": ["补充继承的实际代码示例"]
}
```

对应 Java DTO：`edushare-ai/.../dto/NoteAnalysisResult.java`；Android 对应 `core/network/EduShareApi.NoteAnalysis`。

## Prompt 模板（已内置于 DeepSeekAiProvider，可按评测集微调）

```
你是课程笔记分析助手。请仅基于提供的笔记文本进行辅助分析。
【输入】笔记文本、课程名称、章节（可选）、已有知识点列表（可选）
【要求】
1. 提取知识点，给出覆盖程度(0-100)、置信度(0-1)与原文证据。
2. 分析内容完整度/准确性/逻辑结构，各给出 0-100 分数。
3. 识别疑似概念错误并给出原文证据与修改建议。
4. 输出严格符合上述 JSON 结构，不要输出额外文字。
【约束】
- 分数为辅助评价，不得表述为真实掌握程度或考试成绩。
- 不要求模型评价学生本人，只分析笔记内容。
```

## 数据安全规则

- 发送给模型的数据遵循最小必要原则：仅笔记文本 + 课程/章节上下文；不提交用户隐私和其他学生私有数据。
- 保存模型名称、版本与分析时间，便于追溯（ai_note_evaluation 表）。
- 模型返回内容需经 JSON 校验与规范化，不直接当作可信业务数据。
- 同一版本笔记避免重复分析；笔记修改后触发新版本分析。
