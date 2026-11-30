package software.ulpgc.chess.backend.application.dto;

/** Answer to a registration. The client sends {@code token} as "Authorization: Bearer token". */
public record RegisteredUser(String id, String name, String token) {
}
