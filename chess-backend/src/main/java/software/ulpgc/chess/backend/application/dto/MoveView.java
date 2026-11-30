package software.ulpgc.chess.backend.application.dto;

/** {@code promotion} is null unless a pawn promoted (QUEEN, ROOK, BISHOP or KNIGHT). */
public record MoveView(int ply, String color, String from, String to, String promotion, String playedAt) {
}
