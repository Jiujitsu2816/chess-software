package software.ulpgc.chess.backend.adapter.out.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Opens SQLite connections and creates the schema if it does not exist yet. */
public class Database {
    private final String url;

    public Database(String path) {
        this.url = "jdbc:sqlite:" + path;
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        token TEXT NOT NULL UNIQUE,
                        created_at TEXT NOT NULL)""");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS rooms (
                        id TEXT PRIMARY KEY,
                        code TEXT NOT NULL UNIQUE,
                        white_id TEXT NOT NULL REFERENCES users(id),
                        black_id TEXT REFERENCES users(id),
                        created_at TEXT NOT NULL)""");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS moves (
                        room_id TEXT NOT NULL REFERENCES rooms(id),
                        ply INTEGER NOT NULL,
                        color TEXT NOT NULL,
                        from_square TEXT NOT NULL,
                        to_square TEXT NOT NULL,
                        promotion TEXT,
                        played_at TEXT NOT NULL,
                        PRIMARY KEY (room_id, ply))""");
            addColumnIfMissing(statement, "moves", "promotion", "TEXT");
        } catch (SQLException exception) {
            throw new IllegalStateException("Cannot initialise database at " + path, exception);
        }
    }

    /** Small migration for databases created before the column existed. */
    private static void addColumnIfMissing(Statement statement, String table, String column, String type)
            throws SQLException {
        try (var columns = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (columns.next()) if (columns.getString("name").equals(column)) return;
        }
        statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
    }

    public Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }
}
