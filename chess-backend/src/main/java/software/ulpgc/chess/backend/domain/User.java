package software.ulpgc.chess.backend.domain;

/** A player identified by an id and a display name. The session token is an adapter concern. */
public record User(String id, String name) {
}
