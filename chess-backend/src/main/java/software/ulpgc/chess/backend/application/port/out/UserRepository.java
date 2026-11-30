package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.domain.User;

import java.util.Optional;

public interface UserRepository {
    void save(User user, String token);
    Optional<User> findById(String id);
    Optional<User> findByToken(String token);
}
