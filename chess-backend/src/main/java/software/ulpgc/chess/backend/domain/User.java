package software.ulpgc.chess.backend.domain;

/** A person using the system. Their secret token is kept by UserRepository, not in the domain. */
public record User(String id, String name) {
}
