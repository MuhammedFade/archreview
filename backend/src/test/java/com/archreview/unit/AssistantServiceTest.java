package com.archreview.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.archreview.assistant.AssistantProperties;
import com.archreview.assistant.AssistantService;
import com.archreview.assistant.ChatModel;
import com.archreview.common.BadRequestException;
import com.archreview.user.AppUser;
import com.archreview.user.Role;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AssistantServiceTest {
    final List<List<ChatModel.Message>> calls = new ArrayList<>();
    final ChatModel fake = messages -> {
        calls.add(messages);
        return "Add the hosting region.";
    };

    static AssistantProperties props(String key, int limit) {
        return new AssistantProperties(key, "https://api.example.test/v1", "test-model", "low", 500, limit, Duration.ofSeconds(5));
    }

    static AppUser user(long id) {
        AppUser u = new AppUser("u" + id + "@example.com", "User " + id, "x", Role.SUBMITTER);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    static List<AssistantService.Turn> ask(String q) {
        return List.of(new AssistantService.Turn("user", q));
    }

    @Test
    void sendsTheGuideTheDraftAndTheQuestion() {
        var service = new AssistantService(fake, props("key", 5));
        String reply = service.reply(ask("What's missing?"), Map.of("title", "Survey tool"), user(1));
        assertThat(reply).isEqualTo("Add the hosting region.");
        List<ChatModel.Message> sent = calls.getFirst();
        assertThat(sent.get(0).role()).isEqualTo("system");
        assertThat(sent.get(0).content()).contains("architecture and security review");
        assertThat(sent.get(1).content()).contains("\"title\":\"Survey tool\"");
        assertThat(sent.getLast()).isEqualTo(new ChatModel.Message("user", "What's missing?"));
    }

    @Test
    void keepsOnlyTheRecentTurns() {
        var service = new AssistantService(fake, props("key", 5));
        List<AssistantService.Turn> turns = IntStream.range(0, 30)
                .mapToObj(n -> new AssistantService.Turn(n % 2 == 0 ? "user" : "assistant", "turn " + n)).toList();
        List<AssistantService.Turn> withQuestion = new ArrayList<>(turns.subList(0, 29));
        service.reply(withQuestion, null, user(1));
        assertThat(calls.getFirst()).hasSize(1 + 12);
        assertThat(calls.getFirst().getLast().content()).isEqualTo("turn 28");
    }

    @Test
    void limitsQuestionsPerPersonPerDay() {
        var service = new AssistantService(fake, props("key", 2));
        service.reply(ask("one"), null, user(1));
        service.reply(ask("two"), null, user(1));
        assertThat(service.remainingToday(user(1))).isZero();
        assertThatThrownBy(() -> service.reply(ask("three"), null, user(1)))
                .isInstanceOf(AssistantService.DailyLimitException.class);
        assertThat(service.remainingToday(user(2))).isEqualTo(2);
        service.reply(ask("other person"), null, user(2));
    }

    @Test
    void isOffWithoutAKey() {
        var service = new AssistantService(fake, props(" ", 5));
        assertThat(service.enabled()).isFalse();
        assertThatThrownBy(() -> service.reply(ask("hi"), null, user(1)))
                .isInstanceOf(AssistantService.AssistantOffException.class);
        assertThat(calls).isEmpty();
    }

    @Test
    void theLastMessageMustBeAQuestion() {
        var service = new AssistantService(fake, props("key", 5));
        assertThatThrownBy(() -> service.reply(List.of(new AssistantService.Turn("assistant", "hello")), null, user(1)))
                .isInstanceOf(BadRequestException.class);
    }
}
