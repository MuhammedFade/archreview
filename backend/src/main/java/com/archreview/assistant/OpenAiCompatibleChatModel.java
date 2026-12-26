package com.archreview.assistant;

import java.net.http.HttpClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/** Calls POST {baseUrl}/chat/completions, the request shape Groq, OpenRouter and others accept. */
@Component
public class OpenAiCompatibleChatModel implements ChatModel {
    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleChatModel.class);

    private final AssistantProperties props;
    private final RestClient http;

    public OpenAiCompatibleChatModel(AssistantProperties props) {
        this.props = props;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(props.timeout()).build());
        factory.setReadTimeout(props.timeout());
        this.http = RestClient.builder().baseUrl(props.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String complete(List<Message> messages) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", props.model());
        body.put("messages", messages);
        body.put("max_tokens", props.maxTokens());
        body.put("temperature", 0.3);
        if (props.reasoningEffort() != null && !props.reasoningEffort().isBlank()) {
            body.put("reasoning_effort", props.reasoningEffort());
        }
        try {
            JsonNode response = http.post().uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            String text = response == null ? null : response.path("choices").path(0).path("message").path("content").asString(null);
            if (text == null || text.isBlank()) {
                throw new ModelUnavailableException("The assistant didn't return an answer. Try asking again.", false);
            }
            return text.strip();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 429) {
                throw new ModelUnavailableException(
                        "The free assistant has reached its limit for now. Try again in a minute, or later today.", true);
            }
            log.warn("Assistant API returned {}", e.getStatusCode().value());
            throw new ModelUnavailableException("The assistant isn't available right now. Try again later.", false);
        } catch (ResourceAccessException e) {
            log.warn("Assistant API unreachable: {}", e.getMessage());
            throw new ModelUnavailableException("The assistant isn't available right now. Try again later.", false);
        }
    }
}
