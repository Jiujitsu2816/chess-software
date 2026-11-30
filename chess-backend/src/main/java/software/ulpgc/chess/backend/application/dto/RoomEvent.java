package software.ulpgc.chess.backend.application.dto;

/** Notification sent to subscribers of a room. {@code type} is player_joined or move_played. */
public record RoomEvent(String type, RoomView room) {
}
