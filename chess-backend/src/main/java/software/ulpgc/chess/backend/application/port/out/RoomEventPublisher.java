package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.application.dto.RoomEvent;

public interface RoomEventPublisher {
    void publish(String roomId, RoomEvent event);
}
