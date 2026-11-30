package software.ulpgc.chess.backend.application.dto;

public record MoveView(int ply, String color, String from, String to, String playedAt) {
}
