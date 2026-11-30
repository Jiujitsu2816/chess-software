package software.ulpgc.chess.backend.fake;

import software.ulpgc.chess.backend.application.port.out.IdGenerator;

/** Deterministic ids and codes for tests: id-1, id-2, ...; ROOM01, ROOM02, ...; token-1, ... */
public class SequentialIdGenerator implements IdGenerator {
    private int ids;
    private int codes;
    private int tokens;

    @Override public String newId() { return "id-" + (++ids); }
    @Override public String newRoomCode() { return String.format("ROOM%02d", ++codes); }
    @Override public String newToken() { return "token-" + (++tokens); }
}
