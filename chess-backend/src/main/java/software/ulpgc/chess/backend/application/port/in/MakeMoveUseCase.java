package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RoomView;

public interface MakeMoveUseCase {
    RoomView makeMove(String token, String roomId, String from, String to);
}
