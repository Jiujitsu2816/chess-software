package software.ulpgc.chess.backend.application.dto;

import java.util.List;

/** Full state of a room as sent to clients. {@code placement} is the FEN piece-placement field. */
public record RoomView(String id, String code, String status, PlayerView white, PlayerView black,
                       String activeColor, String placement, List<MoveView> moves) {
}
