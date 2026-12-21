package com.archreview.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/** Connects a real STOMP client to the running server and checks who hears about what. */
class RealtimeIT extends IntegrationTest {
    @LocalServerPort
    int port;

    WebSocketStompClient client;

    @BeforeEach
    void client() {
        client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void stop() {
        client.stop();
    }

    @Test
    void reviewersAndTheSubmitterHearAboutChangesAfterCommit() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        String jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        long id = createRequest(alex, "Live updates", "INTERNAL");

        BlockingQueue<Map<String, Object>> staffFeed = new LinkedBlockingQueue<>();
        BlockingQueue<Map<String, Object>> alexFeed = new LinkedBlockingQueue<>();
        StompSession staff = connect(jordan);
        StompSession owner = connect(alex);
        subscribe(staff, "/topic/requests", staffFeed);
        subscribe(owner, "/user/queue/requests", alexFeed);
        Thread.sleep(300); // let the subscriptions register

        transition(alex, id, "SUBMIT", null).andExpect(status().isOk());

        Map<String, Object> toStaff = staffFeed.poll(5, TimeUnit.SECONDS);
        Map<String, Object> toAlex = alexFeed.poll(5, TimeUnit.SECONDS);
        assertThat(toStaff).isNotNull();
        assertThat(toAlex).isNotNull();
        assertThat(((Number) toStaff.get("requestId")).longValue()).isEqualTo(id);
        assertThat(toStaff).containsEntry("type", "SUBMIT");
        assertThat(toAlex).containsEntry("status", "SUBMITTED").containsEntry("actorName", "alex");
        // Events carry ids and labels only; the request itself is fetched over REST.
        assertThat(toAlex).doesNotContainKeys("purpose", "title");
    }

    @Test
    void refusedChangesAreNeverBroadcast() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        String jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        long id = createRequest(alex, "Restricted", "RESTRICTED");
        BlockingQueue<Map<String, Object>> staffFeed = new LinkedBlockingQueue<>();
        subscribe(connect(jordan), "/topic/requests", staffFeed);
        Thread.sleep(300);

        transition(alex, id, "SUBMIT", null).andExpect(status().isConflict()); // needs a document first
        assertThat(staffFeed.poll(1, TimeUnit.SECONDS)).isNull();
    }

    @Test
    void connectingWithoutATokenIsRefused() {
        CompletableFuture<StompSession> attempt = client.connectAsync("ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(), new StompHeaders(), new StompSessionHandlerAdapter() {});
        assertThat(attempt).failsWithin(5, TimeUnit.SECONDS);
    }

    @Test
    void submittersCannotListenToTheStaffTopic() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        CompletableFuture<Throwable> refused = new CompletableFuture<>();
        StompHeaders connect = new StompHeaders();
        connect.add("Authorization", "Bearer " + alex);
        StompSession session = client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connect,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void handleException(StompSession s, StompCommand c, StompHeaders h, byte[] p, Throwable e) {
                        refused.complete(e);
                    }

                    @Override
                    public void handleTransportError(StompSession s, Throwable e) {
                        refused.complete(e);
                    }

                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return String.class;
                    }

                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        refused.complete(new IllegalStateException("ERROR frame: " + headers.getFirst("message")));
                    }
                }).get(5, TimeUnit.SECONDS);
        session.subscribe("/topic/requests", new StompSessionHandlerAdapter() {});
        assertThat(refused.get(5, TimeUnit.SECONDS)).isNotNull();
        assertThat(session.isConnected()).isFalse();
    }

    private StompSession connect(String token) throws Exception {
        StompHeaders connect = new StompHeaders();
        connect.add("Authorization", "Bearer " + token);
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connect,
                new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);
    }

    private void subscribe(StompSession session, String destination, BlockingQueue<Map<String, Object>> into) {
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) {
                into.add((Map<String, Object>) payload);
            }
        });
    }
}
