package software.ulpgc.chess.backend.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.ulpgc.chess.backend.adapter.in.web.HttpApi;
import software.ulpgc.chess.backend.adapter.out.realtime.WebSocketRoomEventPublisher;
import software.ulpgc.chess.backend.application.service.RoomService;
import software.ulpgc.chess.backend.fake.InMemoryRoomRepository;
import software.ulpgc.chess.backend.fake.InMemoryUserRepository;
import software.ulpgc.chess.backend.fake.SequentialIdGenerator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** End-to-end HTTP test: real Javalin server, in-memory doubles for the output ports. */
class HttpApiTest {
    private static final String ORIGIN = "http://localhost:8081";
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();
    private Javalin app;
    private String base;

    @BeforeEach
    void start() {
        WebSocketRoomEventPublisher realtime = new WebSocketRoomEventPublisher(mapper);
        RoomService service = new RoomService(new InMemoryUserRepository(), new InMemoryRoomRepository(), realtime,
                new SequentialIdGenerator(), Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC));
        HttpApi api = new HttpApi(service, realtime, ORIGIN);
        app = api.create(mapper).start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterEach
    void stop() {
        app.stop();
    }

    @Test
    void playsAGameThroughTheContract() throws Exception {
        JsonNode alice = post("/api/users", "{\"name\":\"Alice\"}", null, 201);
        JsonNode bob = post("/api/users", "{\"name\":\"Bob\"}", null, 201);
        String aliceToken = alice.get("token").asText();
        String bobToken = bob.get("token").asText();

        JsonNode room = post("/api/rooms", null, aliceToken, 201);
        String roomId = room.get("id").asText();
        assertEquals("WAITING_FOR_OPPONENT", room.get("status").asText());

        JsonNode open = get("/api/rooms", 200);
        assertEquals(1, open.size());

        post("/api/rooms/join", "{\"code\":\"" + room.get("code").asText() + "\"}", bobToken, 200);
        post("/api/rooms/" + roomId + "/moves", "{\"from\":\"e2\",\"to\":\"e4\"}", aliceToken, 200);
        JsonNode after = post("/api/rooms/" + roomId + "/moves", "{\"from\":\"e7\",\"to\":\"e5\"}", bobToken, 200);
        assertEquals("WHITE", after.get("activeColor").asText());

        JsonNode history = get("/api/rooms/" + roomId + "/moves", 200);
        assertEquals(2, history.size());
        assertEquals("e4", history.get(0).get("to").asText());
    }

    @Test
    void reportsErrorsWithStableCodes() throws Exception {
        JsonNode alice = post("/api/users", "{\"name\":\"Alice\"}", null, 201);
        String token = alice.get("token").asText();
        JsonNode room = post("/api/rooms", null, token, 201);
        String roomId = room.get("id").asText();

        assertEquals("unauthorized", post("/api/rooms", null, "bad", 401).get("error").asText());
        assertEquals("room_not_found", get("/api/rooms/nope", 404).get("error").asText());
        assertEquals("game_not_started",
                post("/api/rooms/" + roomId + "/moves", "{\"from\":\"e2\",\"to\":\"e4\"}", token, 409)
                        .get("error").asText());
        assertEquals("invalid_request",
                post("/api/users", "{\"name\":\"\"}", null, 400).get("error").asText());
    }

    @Test
    void playersCanChatAndOutsidersCannot() throws Exception {
        String alice = post("/api/users", "{\"name\":\"Alice\"}", null, 201).get("token").asText();
        String eve = post("/api/users", "{\"name\":\"Eve\"}", null, 201).get("token").asText();
        String roomId = post("/api/rooms", null, alice, 201).get("id").asText();

        JsonNode message = post("/api/rooms/" + roomId + "/messages", "{\"text\":\"good luck\"}", alice, 201);
        assertEquals("Alice", message.get("author").asText());
        assertEquals("not_participant",
                post("/api/rooms/" + roomId + "/messages", "{\"text\":\"hi\"}", eve, 403).get("error").asText());
    }

    @Test
    void allowsOnlyTheConfiguredFrontendOrigin() throws Exception {
        HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(base + "/api/rooms"))
                .header("Origin", ORIGIN).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(ORIGIN, response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
    }

    @Test
    void malformedOrIncompleteRequestsUseTheContractErrorFormat() throws Exception {
        assertEquals("invalid_request", post("/api/users", "{not json", null, 400).get("error").asText());
        String token = post("/api/users", "{\"name\":\"Alice\"}", null, 201).get("token").asText();
        assertEquals("invalid_request", post("/api/rooms/join", "{}", token, 400).get("error").asText());
        String roomId = post("/api/rooms", null, token, 201).get("id").asText();
        assertEquals("invalid_request",
                post("/api/rooms/" + roomId + "/moves", "{\"from\":\"e2\"}", token, 400).get("error").asText());
    }

    @Test
    void presenceTellsTheRoomWhoIsConnected() throws Exception {
        JsonNode alice = post("/api/users", "{\"name\":\"Alice\"}", null, 201);
        JsonNode bob = post("/api/users", "{\"name\":\"Bob\"}", null, 201);
        String roomId = post("/api/rooms", null, alice.get("token").asText(), 201).get("id").asText();
        post("/api/rooms/join", "{\"code\":\"ROOM01\"}", bob.get("token").asText(), 200);

        var aliceInbox = new LinkedBlockingQueue<String>();
        WebSocket aliceSocket = connect(roomId, alice.get("token").asText(), aliceInbox);
        assertEquals(List.of(alice.get("id").asText()), online(aliceInbox));

        WebSocket bobSocket = connect(roomId, bob.get("token").asText(), new LinkedBlockingQueue<>());
        assertEquals(Set.of(alice.get("id").asText(), bob.get("id").asText()),
                Set.copyOf(online(aliceInbox)));

        bobSocket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
        assertEquals(List.of(alice.get("id").asText()), online(aliceInbox), "Bob is reported offline");
        aliceSocket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
    }

    private WebSocket connect(String roomId, String token,
                                            BlockingQueue<String> inbox) {
        return client.newWebSocketBuilder().buildAsync(
                URI.create(base.replace("http", "ws") + "/ws?roomId=" + roomId + "&token=" + token),
                new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket socket,
                                                                         CharSequence data, boolean last) {
                        inbox.add(data.toString());
                        socket.request(1);
                        return null;
                    }
                }).join();
    }

    /** Next presence event from the inbox, as the list of online user ids. */
    private List<String> online(BlockingQueue<String> inbox) throws Exception {
        while (true) {
            String message = inbox.poll(5, TimeUnit.SECONDS);
            assertNotNull(message, "expected a presence event");
            JsonNode event = mapper.readTree(message);
            if (event.get("type").asText().equals("presence")) {
                List<String> ids = new ArrayList<>();
                event.get("online").forEach(id -> ids.add(id.asText()));
                return ids;
            }
        }
    }

    private JsonNode get(String path, int expectedStatus) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET(), expectedStatus);
    }

    private JsonNode post(String path, String body, String token, int expectedStatus) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        builder.POST(body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return send(builder, expectedStatus);
    }

    private JsonNode send(HttpRequest.Builder builder, int expectedStatus) throws Exception {
        HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }
}
