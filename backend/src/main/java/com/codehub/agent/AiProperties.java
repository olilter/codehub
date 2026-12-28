package com.codehub.agent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** AI 辅助评审配置：provider 可切换 mock / openai（OpenAI 兼容端点，含 Token Plan、Ollama） */
@Data
@ConfigurationProperties(prefix = "codehub.ai")
public class AiProperties {
    private boolean enabled = true;
    /** mock | openai */
    private String provider = "mock";
    private String baseUrl;
    private String apiKey;
    private String model;
    /** Agent 循环最大步数（每步=一次模型调用） */
    private int maxSteps = 6;
    /** 单次模型调用超时（秒） */
    private int timeoutSeconds = 120;
}