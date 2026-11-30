package software.ulpgc.chess.backend.application.port.out;

/** Source of identifiers, codes and tokens. Injected so tests can make them predictable. */
public interface IdGenerator {
    String newId();

    String newRoomCode();

    String newToken();
}
