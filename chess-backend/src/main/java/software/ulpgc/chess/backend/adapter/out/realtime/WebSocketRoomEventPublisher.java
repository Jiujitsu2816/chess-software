package software.ulpgc.chess.backend.adapter.out.realtime;

import io.javalin.websocket.WsContext;
import software.ulpgc.chess.backend.application.dto.RoomEvent;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Outbound adapter: keeps the WebSocket connections subscribed to each room and pushes
 * events to them as JSON. Subscribing is done by the web adapter.
 */
public class WebSocketRoomEventPublisher implements RoomEventPublisher {
    private final Map<String, Set<WsContext>> subscribers = new ConcurrentHashMap<>();
    private final JsonCodec json;

    public WebSocketRoomEventPublisher(JsonCodec json) {
        this.json = json;
    }

    public void subscribe(String roomId, WsContext connection) {
        subscribers.computeIfAbsent(roomId, id -> ConcurrentHashMap.newKeySet()).add(connection);
    }

    public void unsubscribeAll(WsContext connection) {
        subscribers.values().forEach(connections -> connections.remove(connection));
    }

    @Override
    public void publish(String roomId, RoomEvent event) {
        String message = json.write(event);
        for (WsContext connection : subscribers.getOrDefault(roomId, Set.of())) {
            if (connection.session.isOpen()) connection.send(message);
        }
    }

    /** Small indirection so this adapter does not depend on a particular JSON library. */
    public interface JsonCodec {
        String write(Object value);
    }
}
