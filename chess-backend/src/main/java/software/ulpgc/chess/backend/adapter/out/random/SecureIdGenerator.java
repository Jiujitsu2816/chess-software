package software.ulpgc.chess.backend.adapter.out.random;

import software.ulpgc.chess.backend.application.port.out.IdGenerator;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

/** Ids are UUIDs, tokens are 256 random bits, room codes are short and easy to read aloud. */
public class SecureIdGenerator implements IdGenerator {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;
    private final SecureRandom random = new SecureRandom();

    @Override
    public String newId() {
        return UUID.randomUUID().toString();
    }

    /** Six characters without ambiguous ones (0/O, 1/I), so codes can be read aloud. */
    @Override
    public String newRoomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++)
            code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
        return code.toString();
    }

    @Override
    public String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
