package software.ulpgc.chess.backend.adapter.out.persistence;

import software.ulpgc.chess.backend.application.port.out.RoomRepository;
import software.ulpgc.chess.backend.domain.Move;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Stores rooms in the rooms table and their moves in the moves table. Moves are never changed once
 * played, so save() inserts only the plies that are not stored yet.
 */
public class SqliteRoomRepository implements RoomRepository {
    private final Database database;

    public SqliteRoomRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Room room) {
        try (Connection connection = database.connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement upsert = connection.prepareStatement("""
                    INSERT INTO rooms (id, code, white_id, black_id, created_at) VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT(id) DO UPDATE SET black_id = excluded.black_id""")) {
                upsert.setString(1, room.id());
                upsert.setString(2, room.code());
                upsert.setString(3, room.whiteId());
                upsert.setString(4, room.blackId());
                upsert.setString(5, room.createdAt().toString());
                upsert.executeUpdate();
            }
            try (PreparedStatement insertMove = connection.prepareStatement("""
                    INSERT OR IGNORE INTO moves (room_id, ply, color, from_square, to_square, promotion, played_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
                for (Move move : room.moves()) {
                    insertMove.setString(1, room.id());
                    insertMove.setInt(2, move.ply());
                    insertMove.setString(3, move.color().name());
                    insertMove.setString(4, move.from().toString());
                    insertMove.setString(5, move.to().toString());
                    insertMove.setString(6, move.promotion() == null ? null : move.promotion().name());
                    insertMove.setString(7, move.playedAt().toString());
                    insertMove.addBatch();
                }
                insertMove.executeBatch();
            }
            connection.commit();
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
    }

    @Override
    public Optional<Room> findById(String id) {
        return findOne("SELECT * FROM rooms WHERE id = ?", id);
    }

    @Override
    public Optional<Room> findByCode(String code) {
        return findOne("SELECT * FROM rooms WHERE code = ?", code);
    }

    @Override
    public List<Room> findRecent(int limit) {
        List<Room> result = new ArrayList<>();
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM rooms ORDER BY created_at DESC LIMIT ?")) {
            statement.setInt(1, limit);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.add(toRoom(connection, rows));
            }
            return result;
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
    }

    private Optional<Room> findOne(String sql, String parameter) {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, parameter);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(toRoom(connection, rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Database error", exception);
        }
    }

    private Room toRoom(Connection connection, ResultSet row) throws SQLException {
        String id = row.getString("id");
        return Room.restore(id, row.getString("code"), row.getString("white_id"), row.getString("black_id"),
                loadMoves(connection, id), Instant.parse(row.getString("created_at")));
    }

    private List<Move> loadMoves(Connection connection, String roomId) throws SQLException {
        List<Move> moves = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM moves WHERE room_id = ? ORDER BY ply")) {
            statement.setString(1, roomId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    moves.add(new Move(
                            rows.getInt("ply"),
                            Piece.Color.valueOf(rows.getString("color")),
                            Position.fromNotation(rows.getString("from_square")),
                            Position.fromNotation(rows.getString("to_square")),
                            promotion(rows.getString("promotion")),
                            Instant.parse(rows.getString("played_at"))));
                }
            }
        }
        return moves;
    }

    private static Piece.Type promotion(String stored) {
        return stored == null ? null : Piece.Type.valueOf(stored);
    }
}
