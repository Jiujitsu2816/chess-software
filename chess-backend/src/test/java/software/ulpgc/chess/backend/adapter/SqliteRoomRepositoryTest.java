package software.ulpgc.chess.backend.adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.chess.backend.adapter.out.persistence.Database;
import software.ulpgc.chess.backend.adapter.out.persistence.SqliteRoomRepository;
import software.ulpgc.chess.backend.adapter.out.persistence.SqliteUserRepository;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.backend.domain.User;
import software.ulpgc.chess.core.model.Position;

import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the requirement that games survive a restart: a new Database over the same file reads the data. */
class SqliteRoomRepositoryTest {

    @Test
    void roomsAndMovesSurviveReopeningTheDatabase(@TempDir Path directory) {
        String file = directory.resolve("test.db").toString();
        Instant now = Instant.parse("2026-01-01T10:00:00Z");

        Database first = new Database(file);
        new SqliteUserRepository(first).save(new User("w", "Alice"), "tok-w");
        new SqliteUserRepository(first).save(new User("b", "Bob"), "tok-b");
        Room room = Room.create("r1", "ABC123", "w", now);
        room.join("b");
        room.play("w", Position.fromNotation("e2"), Position.fromNotation("e4"), now);
        new SqliteRoomRepository(first).save(room);

        Database reopened = new Database(file);
        Room loaded = new SqliteRoomRepository(reopened).findByCode("ABC123").orElseThrow();
        assertEquals("r1", loaded.id());
        assertEquals("b", loaded.blackId());
        assertEquals(1, loaded.moves().size());
        assertEquals(Position.fromNotation("e4"), loaded.moves().get(0).to());
        assertEquals(now, loaded.createdAt());
        assertEquals("Alice", new SqliteUserRepository(reopened).findByToken("tok-w").orElseThrow().name());
    }

    @Test
    void saveAppendsOnlyNewMoves(@TempDir Path directory) {
        Database database = new Database(directory.resolve("append.db").toString());
        new SqliteUserRepository(database).save(new User("w", "Alice"), "tok-w");
        new SqliteUserRepository(database).save(new User("b", "Bob"), "tok-b");
        SqliteRoomRepository rooms = new SqliteRoomRepository(database);
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        Room room = Room.create("r1", "ABC123", "w", now);
        room.join("b");
        rooms.save(room);
        room.play("w", Position.fromNotation("d2"), Position.fromNotation("d4"), now);
        rooms.save(room);
        rooms.save(room);
        assertEquals(1, rooms.findById("r1").orElseThrow().moves().size());
        assertEquals(0, rooms.findWaiting().size(), "room with two players is not waiting");
    }
}
