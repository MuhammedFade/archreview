package com.archreview.assistant;

import com.archreview.user.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {
    private final AssistantService service;
    private final AssistantProperties props;
    private final CurrentUser currentUser;

    public AssistantController(AssistantService service, AssistantProperties props, CurrentUser currentUser) {
        this.service = service;
        this.props = props;
        this.currentUser = currentUser;
    }

    public record Status(boolean enabled, String provider, String model, int remainingToday) {}

    public record ChatTurn(@NotBlank @Pattern(regexp = "user|assistant") String role,
                           @NotBlank @Size(max = 4000) String content) {}

    public record ChatRequest(@NotEmpty @Size(max = 40) List<@Valid ChatTurn> messages, Map<String, Object> draft) {}

    public record ChatReply(String reply, int remainingToday) {}

    @GetMapping("/status")
    public Status status() {
        if (!service.enabled()) {
            return new Status(false, null, null, 0);
        }
        return new Status(true, props.providerHost(), props.model(), service.remainingToday(currentUser.get()));
    }

    @PostMapping("/chat")
    public ChatReply chat(@Valid @RequestBody ChatRequest request) {
        var user = currentUser.get();
        List<AssistantService.Turn> turns = request.messages().stream()
                .map(t -> new AssistantService.Turn(t.role(), t.content())).toList();
        String reply = service.reply(turns, request.draft(), user);
        return new ChatReply(reply, service.remainingToday(user));
    }

    @ExceptionHandler(AssistantService.AssistantOffException.class)
    ProblemDetail off(AssistantService.AssistantOffException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Assistant is off", e.getMessage());
    }

    @ExceptionHandler(AssistantService.DailyLimitException.class)
    ProblemDetail limit(AssistantService.DailyLimitException e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "Daily limit reached", e.getMessage());
    }

    @ExceptionHandler(ChatModel.ModelUnavailableException.class)
    ProblemDetail unavailable(ChatModel.ModelUnavailableException e) {
        return problem(e.isRateLimited() ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_GATEWAY,
                "Assistant unavailable", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
