package com.edushare.app.controller.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import java.io.IOException;

/** POST /ai-keys 请求体。 */
public class AiKeyRequest {

    private String provider;
    private String apiKey;
    private String baseUrl;
    private String modelName;
    /** 兼容前端传 true/false 或 1/0 */
    @JsonDeserialize(using = FlexibleEnabledDeserializer.class)
    private Integer enabled = 1;

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = (enabled == null || enabled == 0) ? 0 : 1; }

    /** 将 true/false、1/0、字符串统一转为数据库所需的 1/0。 */
    public static class FlexibleEnabledDeserializer extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            JsonToken t = p.currentToken();
            if (t == JsonToken.VALUE_FALSE) return 0;
            if (t == JsonToken.VALUE_TRUE) return 1;
            if (t == JsonToken.VALUE_NULL) return 1;
            if (t == JsonToken.VALUE_NUMBER_INT) return p.getIntValue() == 0 ? 0 : 1;
            if (t == JsonToken.VALUE_STRING) {
                String s = p.getText().trim();
                return ("false".equalsIgnoreCase(s) || "0".equals(s)) ? 0 : 1;
            }
            return 1;
        }
    }
}
