package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RoomView;

public interface MakeMoveUseCase {
    /** {@code promotion} is optional (QUEEN, ROOK, BISHOP, KNIGHT); queen is used when it is null. */
    RoomView makeMove(String token, String roomId, String from, String to, String promotion);
}
