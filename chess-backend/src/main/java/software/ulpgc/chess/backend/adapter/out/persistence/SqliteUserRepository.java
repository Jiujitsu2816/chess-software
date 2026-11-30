package software.ulpgc.chess.backend.adapter.out.persistence;

import software.ulpgc.chess.backend.application.port.out.UserRepository;
import software.ulpgc.chess.backend.domain.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

public class SqliteUserRepository implements UserRepository {
    private final Database database;

    public SqliteUserRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(User user, String token) {
        execute("INSERT INTO users (id, name, token, created_at) VALUES (?, ?, ?, ?)",
                user.id(), user.name(), token, Instant.now().toString());
    }

    @Override
    public Optional<User> findById(String id) {
        return query("SELECT id, name FROM users WHERE id = ?", id);
    }

    @Override
    public Optional<User> findByToken(String token) {
        return query("SELECT id, name FROM users WHERE token = ?", token);
    }

    private Optional<User> query(String sql, String parameter) {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, parameter);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(new User(result.getString("id"), result.getString("name")))
                        : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
    }

    private void execute(String sql, Object... parameters) {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) statement.setObject(i + 1, parameters[i]);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
    }
}
