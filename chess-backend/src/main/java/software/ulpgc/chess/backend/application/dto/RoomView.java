package software.ulpgc.chess.backend.application.dto;

import java.util.List;

/**
 * Full state of a room as sent to clients. {@code placement} is the FEN piece-placement field.
 * {@code check} is true when the side to move is in check. {@code result} (WHITE_WINS, BLACK_WINS,
 * DRAW) and {@code endReason} (CHECKMATE, STALEMATE) are null while the game goes on.
 */
public record RoomView(String id, String code, String status, PlayerView white, PlayerView black,
                       String activeColor, boolean check, String result, String endReason,
                       String placement, List<MoveView> moves) {
}
