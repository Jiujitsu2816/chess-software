package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.application.dto.RoomEvent;

/** Output port: pushes an event to everyone watching a room. */
public interface RoomEventPublisher {
    void publish(String roomId, RoomEvent event);
}
