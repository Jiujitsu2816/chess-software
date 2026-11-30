package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RoomView;

public interface JoinRoomUseCase {
    RoomView joinRoom(String token, String code);
}
