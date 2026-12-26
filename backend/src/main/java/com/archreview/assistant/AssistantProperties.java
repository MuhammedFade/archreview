package com.archreview.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for the request assistant. It talks to any OpenAI-compatible chat API; the defaults
 * point at Groq's free plan. With no API key the assistant is off and the form hides it.
 */
@ConfigurationProperties(prefix = "app.assistant")
public record AssistantProperties(
        String apiKey,
        @DefaultValue("https://api.groq.com/openai/v1") String baseUrl,
        @DefaultValue("openai/gpt-oss-20b") String model,
        /** Sent as reasoning_effort when set; Groq's gpt-oss models accept low, medium or high. */
        @DefaultValue("low") String reasoningEffort,
        @DefaultValue("700") int maxTokens,
        /** Questions each person can ask per day, so one user can't spend the whole free allowance. */
        @DefaultValue("20") int dailyLimitPerUser,
        @DefaultValue("30s") java.time.Duration timeout) {

    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** The provider's host name, shown to users so they know where their text goes. */
    public String providerHost() {
        try {
            return java.net.URI.create(baseUrl).getHost();
        } catch (IllegalArgumentException e) {
            return baseUrl;
        }
    }
}
