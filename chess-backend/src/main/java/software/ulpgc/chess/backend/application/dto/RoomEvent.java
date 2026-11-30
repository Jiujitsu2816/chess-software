package software.ulpgc.chess.backend.application.dto;

/** Notification sent to subscribers of a room: player_joined, move_played or game_over. */
public record RoomEvent(String type, RoomView room) {
}
