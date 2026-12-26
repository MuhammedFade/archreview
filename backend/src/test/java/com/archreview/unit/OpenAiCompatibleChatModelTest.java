package com.archreview.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.archreview.assistant.AssistantProperties;
import com.archreview.assistant.ChatModel;
import com.archreview.assistant.OpenAiCompatibleChatModel;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpenAiCompatibleChatModelTest {
    HttpServer server;
    final AtomicReference<String> body = new AtomicReference<>();
    final AtomicReference<String> auth = new AtomicReference<>();
    volatile int status = 200;
    volatile String response = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"  Name the region.  \"}}]}";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", ex -> {
            body.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            byte[] out = response.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    OpenAiCompatibleChatModel model() {
        return new OpenAiCompatibleChatModel(new AssistantProperties("secret-key",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "openai/gpt-oss-20b", "low", 300, 5,
                Duration.ofSeconds(5)));
    }

    @Test
    void sendsAnOpenAiStyleRequestAndReturnsTheAnswer() {
        String reply = model().complete(List.of(new ChatModel.Message("user", "What's missing?")));
        assertThat(reply).isEqualTo("Name the region.");
        assertThat(auth.get()).isEqualTo("Bearer secret-key");
        assertThat(body.get()).contains("\"model\":\"openai/gpt-oss-20b\"")
                .contains("\"max_tokens\":300")
                .contains("\"reasoning_effort\":\"low\"")
                .contains("\"content\":\"What's missing?\"");
    }

    @Test
    void reportsTheFreeLimitPlainly() {
        status = 429;
        response = "{\"error\":{\"message\":\"Rate limit reached\"}}";
        assertThatThrownBy(() -> model().complete(List.of(new ChatModel.Message("user", "hi"))))
                .isInstanceOfSatisfying(ChatModel.ModelUnavailableException.class, e -> {
                    assertThat(e.isRateLimited()).isTrue();
                    assertThat(e.getMessage()).contains("limit");
                });
    }

    @Test
    void hidesProviderErrors() {
        status = 500;
        response = "{\"error\":{\"message\":\"internal detail\"}}";
        assertThatThrownBy(() -> model().complete(List.of(new ChatModel.Message("user", "hi"))))
                .isInstanceOfSatisfying(ChatModel.ModelUnavailableException.class, e -> {
                    assertThat(e.isRateLimited()).isFalse();
                    assertThat(e.getMessage()).doesNotContain("internal detail");
                });
    }
}
