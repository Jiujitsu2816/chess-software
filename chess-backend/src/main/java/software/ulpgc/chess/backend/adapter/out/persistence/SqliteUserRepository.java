package software.ulpgc.chess.backend.adapter.out.persistence;

import software.ulpgc.chess.backend.application.port.out.UserRepository;
import software.ulpgc.chess.backend.domain.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

/** Stores users with their token in the users table. */
public class SqliteUserRepository implements UserRepository {
    private final Database database;

    public SqliteUserRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(User user, String token) {
        try (Connection connection = database.connect();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO users (id, name, token, created_at) VALUES (?, ?, ?, ?)")) {
            insert.setString(1, user.id());
            insert.setString(2, user.name());
            insert.setString(3, token);
            insert.setString(4, Instant.now().toString());
            insert.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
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
}
