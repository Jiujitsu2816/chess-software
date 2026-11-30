package software.ulpgc.chess.backend.fake;

import software.ulpgc.chess.backend.application.port.out.UserRepository;
import software.ulpgc.chess.backend.domain.User;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Test double of the UserRepository port. */
public class InMemoryUserRepository implements UserRepository {
    private final Map<String, User> byId = new HashMap<>();
    private final Map<String, String> tokens = new HashMap<>();

    @Override public void save(User user, String token) { byId.put(user.id(), user); tokens.put(token, user.id()); }
    @Override public Optional<User> findById(String id) { return Optional.ofNullable(byId.get(id)); }
    @Override public Optional<User> findByToken(String token) {
        return Optional.ofNullable(tokens.get(token)).map(byId::get);
    }
}
