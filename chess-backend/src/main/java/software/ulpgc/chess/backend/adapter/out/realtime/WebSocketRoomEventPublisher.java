package software.ulpgc.chess.backend.adapter.out.realtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.websocket.WsContext;
import software.ulpgc.chess.backend.application.dto.RoomEvent;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Output adapter: remembers which WebSocket connections watch each room and pushes events as JSON. */
public class WebSocketRoomEventPublisher implements RoomEventPublisher {
    private final Map<String, Set<WsContext>> subscribers = new ConcurrentHashMap<>();
    private final ObjectMapper json;

    public WebSocketRoomEventPublisher(ObjectMapper json) {
        this.json = json;
    }

    public void subscribe(String roomId, WsContext connection) {
        subscribers.computeIfAbsent(roomId, id -> ConcurrentHashMap.newKeySet()).add(connection);
    }

    public void unsubscribe(WsContext connection) {
        subscribers.values().forEach(connections -> connections.remove(connection));
    }

    @Override
    public void publish(String roomId, RoomEvent event) {
        String message;
        try {
            message = json.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
        for (WsContext connection : subscribers.getOrDefault(roomId, Set.of()))
            if (connection.session.isOpen()) connection.send(message);
    }
}
