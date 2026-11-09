package vn.dnse.openapi.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okio.ByteString;
import org.junit.jupiter.api.Test;
import vn.dnse.openapi.websocket.subscription.SubscriptionOptions;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DnseWebSocketConnectionLifecycleTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void missingPongReconnectsAndRestoresSubscriptions() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            MutableClock clock = new MutableClock();
            CountDownLatch firstPing = new CountDownLatch(1);
            CountDownLatch restored = new CountDownLatch(1);
            CountDownLatch resumedPings = new CountDownLatch(2);
            server.enqueue(peer("first", (socket, message) -> {
                if ("ping".equals(message.path("action").asText())) firstPing.countDown();
            }));
            server.enqueue(peer("second", (socket, message) -> {
                if ("subscribe".equals(message.path("action").asText())) {
                    assertEquals("tick.G1.json", message.path("channels").path(0).path("name").asText());
                    assertEquals("FPT", message.path("channels").path(0).path("symbols").path(0).asText());
                    restored.countDown();
                } else if ("ping".equals(message.path("action").asText())) {
                    socket.send(ByteString.encodeUtf8("{\"action\":\"pong\"}"));
                    resumedPings.countDown();
                }
            }));
            server.start();

            try (DnseWebSocketClient client = new DnseWebSocketClient(config(server)
                    .clock(clock)
                    .heartbeatInterval(Duration.ofMillis(25))
                    .reconnectPolicy(ReconnectPolicy.forever(Duration.ofMillis(10), Duration.ofMillis(20)))
                    .build())) {
                client.connect().get(2, TimeUnit.SECONDS);
                client.subscribeTrades(List.of("FPT"), "G1");
                assertTrue(firstPing.await(1, TimeUnit.SECONDS));
                clock.advance(Duration.ofMillis(75));

                assertTrue(restored.await(2, TimeUnit.SECONDS), "missing pong should trigger reconnect and restore");
                assertTrue(resumedPings.await(1, TimeUnit.SECONDS), "heartbeat should continue on the new transport");
                assertEquals("second", client.sessionId());
                assertTrue(client.isReady());
                assertEquals(2, server.getRequestCount());
            }
        }
    }

    @Test
    void runtimeFailureWithReconnectDisabledTransitionsToDisconnected() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(peer("first", (socket, message) -> {
                if ("subscribe".equals(message.path("action").asText())) socket.close(1012, "restart");
            }));
            server.start();
            CountDownLatch disconnected = new CountDownLatch(1);

            try (DnseWebSocketClient client = new DnseWebSocketClient(config(server).build())) {
                client.onStateChanged(event -> {
                    if (event.current() == ConnectionState.DISCONNECTED) disconnected.countDown();
                });
                client.connect().get(2, TimeUnit.SECONDS);
                client.subscribeTrades(List.of("FPT"), "G1");

                assertTrue(disconnected.await(2, TimeUnit.SECONDS), "disabled reconnect must update the public state");
                assertEquals(ConnectionState.DISCONNECTED, client.state());
                assertFalse(client.isHealthy());
                assertFalse(client.isReady());
                assertEquals(1, server.getRequestCount());
            }
        }
    }

    @Test
    void missingPongWithReconnectDisabledClosesTheTransport() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            MutableClock clock = new MutableClock();
            CountDownLatch ping = new CountDownLatch(1);
            CountDownLatch disconnected = new CountDownLatch(1);
            server.enqueue(peer("first", (socket, message) -> {
                if ("ping".equals(message.path("action").asText())) ping.countDown();
            }));
            server.start();

            try (DnseWebSocketClient client = new DnseWebSocketClient(config(server)
                    .clock(clock).heartbeatInterval(Duration.ofMillis(25)).build())) {
                client.onStateChanged(event -> {
                    if (event.current() == ConnectionState.DISCONNECTED) disconnected.countDown();
                });
                client.connect().get(2, TimeUnit.SECONDS);
                assertTrue(ping.await(1, TimeUnit.SECONDS));
                clock.advance(Duration.ofMillis(75));

                assertTrue(disconnected.await(2, TimeUnit.SECONDS));
                assertFalse(client.isHealthy());
                assertFalse(client.isReady());
                assertEquals(1, server.getRequestCount());
            }
        }
    }

    @Test
    void manualReconnectRestoresBatchesBeforeConnectCompletes() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            CountDownLatch restored = new CountDownLatch(2);
            List<Integer> restoredSizes = Collections.synchronizedList(new ArrayList<>());
            server.enqueue(peer("first", (socket, message) -> { }));
            server.enqueue(peer("second", (socket, message) -> {
                if ("subscribe".equals(message.path("action").asText())) {
                    restoredSizes.add(message.path("channels").path(0).path("symbols").size());
                    restored.countDown();
                }
            }));
            server.start();

            try (DnseWebSocketClient client = new DnseWebSocketClient(config(server).build())) {
                client.connect().get(2, TimeUnit.SECONDS);
                client.subscribeTrades(java.util.Map.of("G1", List.of("FPT", "VNM", "HPG")),
                        SubscriptionOptions.builder().batchSize(2).build());
                client.disconnect().get(2, TimeUnit.SECONDS);
                assertEquals(ConnectionState.CLOSED, client.state());
                assertFalse(client.isReady());

                client.connect().get(2, TimeUnit.SECONDS);

                assertTrue(client.isReady(), "connect should complete after readiness has been updated");
                assertTrue(client.subscriptionsReady());
                assertFalse(client.subscriptionRestoreInProgress());
                assertNull(client.lastSubscriptionRestoreError());
                assertTrue(restored.await(1, TimeUnit.SECONDS));
                assertEquals(List.of(2, 1), restoredSizes);
                assertEquals("second", client.sessionId());
            }
        }
    }

    @Test
    void unlimitedStartupRetryContinuesBeyondTheDefaultRetryBudget() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            for (int i = 0; i < 12; i++) server.enqueue(new MockResponse().setResponseCode(503));
            server.enqueue(peer("after-twelve-retries", (socket, message) -> { }));
            server.start();

            try (DnseWebSocketClient client = new DnseWebSocketClient(config(server)
                    .initialConnectionPolicy(InitialConnectionPolicy.RETRY)
                    .reconnectPolicy(ReconnectPolicy.forever(Duration.ofMillis(5), Duration.ofMillis(10)))
                    .build())) {
                client.connect().get(5, TimeUnit.SECONDS);

                assertEquals(13, server.getRequestCount());
                assertEquals("after-twelve-retries", client.sessionId());
                assertTrue(client.isReady());
            }
        }
    }

    private static MockResponse peer(String session, BiConsumer<WebSocket, JsonNode> handler) {
        return new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            @Override
            public void onOpen(WebSocket socket, Response response) {
                socket.send(ByteString.encodeUtf8("{\"session_id\":\"" + session + "\"}"));
            }

            @Override
            public void onMessage(WebSocket socket, ByteString bytes) {
                try {
                    JsonNode message = MAPPER.readTree(bytes.utf8());
                    if ("auth".equals(message.path("action").asText())) {
                        socket.send(ByteString.encodeUtf8("{\"action\":\"auth_success\"}"));
                    } else {
                        handler.accept(socket, message);
                    }
                } catch (IOException error) {
                    throw new AssertionError(error);
                }
            }

            @Override
            public void onClosing(WebSocket socket, int code, String reason) {
                socket.close(code, reason);
            }
        });
    }

    private static DnseWebSocketConfig.Builder config(MockWebServer server) {
        return DnseWebSocketConfig.builder()
                .apiKey("test-key").apiSecret("test-secret")
                .baseUrl(server.url("/").toString().replaceFirst("^http", "ws").replaceAll("/$", ""))
                .connectTimeout(Duration.ofSeconds(1))
                .handshakeTimeout(Duration.ofSeconds(1))
                .heartbeatInterval(Duration.ZERO)
                .reconnectPolicy(new ReconnectPolicy(false, 0, Duration.ofMillis(10), Duration.ofMillis(10)));
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));

        void advance(Duration duration) { now.updateAndGet(value -> value.plus(duration)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
        @Override public Instant instant() { return now.get(); }
    }
}
