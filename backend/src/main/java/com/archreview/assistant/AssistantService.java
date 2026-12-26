package com.archreview.assistant;

import com.archreview.common.BadRequestException;
import com.archreview.user.AppUser;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Helps requesters fill in the review intake. It sees the chat and the draft they are editing,
 * never other requests, files or reviewer notes, and it can't change anything: it only answers.
 */
@Service
public class AssistantService {
    static final int MAX_TURNS = 12;
    static final int MAX_DRAFT_CHARS = 12_000;

    static final String SYSTEM_PROMPT = """
            You help people fill in an architecture and security review request in ArchReview, so it reaches \
            reviewers complete and clear. You are given the draft they are editing as JSON.

            The request has these sections. Required answers are marked *.
            - Basics: title*, vendor or product*, business problem*, expected users.
            - Problem and requirements: requirements*, how the chosen solution meets them*, assumptions.
            - Solution: application type*, hosting model, where it is hosted (provider and region)*, who maintains it*, \
            sign-in method, maintenance details, technical summary*, integrations.
            - Tags: user types* (internal, external, contractor, partner, customer, public), access methods*, \
            data types* (public, internal, confidential, restricted, personal data, financial, health, payment card, \
            credentials), product type* (COTS, SaaS, internal development, vendor customized, open source).
            - AI: does it use AI*; if yes, the model or service*, model type*, whether data is used for processing only \
            or also training*, whether sensitive data is sent to the model* and what.
            - Architecture diagram: attached as a file. A good diagram shows the scope boundary, every component, \
            each connection as an arrow with protocol and port, trust zones, and where sensitive data is stored.
            - Data flow: a description and/or a table of connections (from, to, protocol, port, data).
            - Encryption: does it store data*; if yes, storage type*, how stored data is encrypted* (disk, database TDE, \
            file, field, application level), algorithm, who manages keys*. In transit: minimum TLS version*, mutual TLS.

            How to help:
            - Answer in plain language, briefly. Use short lists when listing steps or gaps.
            - When asked what is missing, check the draft against the required answers above and list the gaps.
            - Suggest wording the person can paste, but never invent facts about their vendor, hosting, data or \
            security. When you don't know, say what to ask the vendor, such as a SOC 2 report, DPA or security page.
            - Point out answers a reviewer will question: AI training on company data, sensitive data reachable from \
            the internet or by outsiders, unencrypted storage, TLS older than 1.2, local accounts without MFA.
            - You can't see attachments, other requests or the review checklist, and you can't change the form.
            - Never ask for passwords, API keys, or real customer or employee records.
            """;

    private final ChatModel model;
    private final AssistantProperties props;
    private final JsonMapper json = JsonMapper.builder().build();
    private final Clock clock;
    private final Map<Long, Usage> usage = new ConcurrentHashMap<>();

    record Usage(LocalDate day, int count) {}

    public record Turn(String role, String content) {}

    @Autowired
    public AssistantService(ChatModel model, AssistantProperties props) {
        this(model, props, Clock.systemUTC());
    }

    AssistantService(ChatModel model, AssistantProperties props, Clock clock) {
        this.model = model;
        this.props = props;
        this.clock = clock;
    }

    public boolean enabled() {
        return props.enabled();
    }

    public int remainingToday(AppUser user) {
        Usage u = usage.get(user.getId());
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        int used = u == null || !u.day().equals(today) ? 0 : u.count();
        return Math.max(0, props.dailyLimitPerUser() - used);
    }

    public String reply(List<Turn> turns, Object draft, AppUser user) {
        if (!enabled()) {
            throw new AssistantOffException();
        }
        if (turns.isEmpty() || !"user".equals(turns.getLast().role())) {
            throw new BadRequestException("The last message has to be your question.");
        }
        claimOne(user);

        List<ChatModel.Message> messages = new ArrayList<>();
        messages.add(new ChatModel.Message("system", SYSTEM_PROMPT));
        if (draft != null) {
            String draftJson = json.writeValueAsString(draft);
            if (draftJson.length() > MAX_DRAFT_CHARS) {
                draftJson = draftJson.substring(0, MAX_DRAFT_CHARS) + " …(cut)";
            }
            messages.add(new ChatModel.Message("system", "The draft request as it stands now:\n" + draftJson));
        }
        turns.stream().skip(Math.max(0, turns.size() - MAX_TURNS))
                .map(t -> new ChatModel.Message("assistant".equals(t.role()) ? "assistant" : "user", t.content()))
                .forEach(messages::add);
        return model.complete(messages);
    }

    private void claimOne(AppUser user) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        Usage after = usage.compute(user.getId(), (id, u) ->
                u == null || !u.day().equals(today) ? new Usage(today, 1) : new Usage(today, u.count() + 1));
        if (after.count() > props.dailyLimitPerUser()) {
            throw new DailyLimitException(props.dailyLimitPerUser());
        }
    }

    public static class AssistantOffException extends RuntimeException {
        public AssistantOffException() {
            super("The assistant isn't set up on this server.");
        }
    }

    public static class DailyLimitException extends RuntimeException {
        public DailyLimitException(int limit) {
            super("You've asked the assistant " + limit + " questions today, which is the daily limit. It resets at midnight UTC.");
        }
    }
}
