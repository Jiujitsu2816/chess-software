package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RoomView;

public interface CreateRoomUseCase {
    RoomView createRoom(String token);
}
