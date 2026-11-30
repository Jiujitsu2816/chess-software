package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.RegisteredUser;

public interface RegisterUserUseCase {
    RegisteredUser register(String name);
}
