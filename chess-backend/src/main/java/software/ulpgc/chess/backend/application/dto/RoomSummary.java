package software.ulpgc.chess.backend.application.dto;

/** One row of the room list. {@code black} is null while the room waits for an opponent. */
public record RoomSummary(String id, String code, String status, String white, String black, int moves) {
}
