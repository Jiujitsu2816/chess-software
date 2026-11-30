package software.ulpgc.chess.backend.adapter.out.realtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.websocket.WsContext;
import software.ulpgc.chess.backend.application.dto.RoomEvent;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Output adapter: remembers which WebSocket connections watch each room, pushes events to them
 * as JSON, and tells the room who is connected (presence) whenever someone connects or leaves.
 */
public class WebSocketRoomEventPublisher implements RoomEventPublisher {
    /** userId is null for spectators who connect without a token. */
    private record Subscription(String roomId, String userId) {}

    private final Map<WsContext, Subscription> connections = new ConcurrentHashMap<>();
    private final ObjectMapper json;

    public WebSocketRoomEventPublisher(ObjectMapper json) {
        this.json = json;
    }

    public void subscribe(String roomId, String userId, WsContext connection) {
        connections.put(connection, new Subscription(roomId, userId));
        publishPresence(roomId);
    }

    public void unsubscribe(WsContext connection) {
        Subscription gone = connections.remove(connection);
        if (gone != null) publishPresence(gone.roomId());
    }

    @Override
    public void publish(String roomId, RoomEvent event) {
        String message = toJson(event);
        connections.forEach((connection, subscription) -> {
            if (subscription.roomId().equals(roomId) && connection.session.isOpen()) connection.send(message);
        });
    }

    private void publishPresence(String roomId) {
        publish(roomId, RoomEvent.presence(connections.values().stream()
                .filter(subscription -> subscription.roomId().equals(roomId))
                .map(Subscription::userId).filter(Objects::nonNull).distinct().toList()));
    }

    private String toJson(RoomEvent event) {
        try {
            return json.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
