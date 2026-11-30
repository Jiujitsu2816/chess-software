package software.ulpgc.chess.backend.application.dto;

import java.util.List;

/**
 * Notification pushed to the clients of a room. Only the field that matches the type is set:
 * player_joined, move_played and game_over carry {@code room}; chat carries {@code message};
 * presence carries {@code online}, the ids of the users connected to the room.
 */
public record RoomEvent(String type, RoomView room, ChatMessage message, List<String> online) {
    public static RoomEvent of(String type, RoomView room) {
        return new RoomEvent(type, room, null, null);
    }

    public static RoomEvent chat(ChatMessage message) {
        return new RoomEvent("chat", null, message, null);
    }

    public static RoomEvent presence(List<String> online) {
        return new RoomEvent("presence", null, null, online);
    }
}
