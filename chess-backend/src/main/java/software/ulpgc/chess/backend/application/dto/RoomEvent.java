package software.ulpgc.chess.backend.application.dto;

/**
 * Notification pushed to the clients of a room.
 * Types: player_joined, move_played, game_over (with {@code room}) and chat (with {@code message}).
 */
public record RoomEvent(String type, RoomView room, ChatMessage message) {
    public static RoomEvent of(String type, RoomView room) {
        return new RoomEvent(type, room, null);
    }

    public static RoomEvent chat(ChatMessage message) {
        return new RoomEvent("chat", null, message);
    }
}
