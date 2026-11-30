package software.ulpgc.chess.backend.domain;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RoomTest {
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private Room roomWithTwoPlayers() {
        Room room = Room.create("r1", "ABC123", "white", NOW);
        room.join("black");
        return room;
    }

    @Test
    void startsWaitingUntilSecondPlayerJoins() {
        Room room = Room.create("r1", "ABC123", "white", NOW);
        assertEquals(GameStatus.WAITING_FOR_OPPONENT, room.status());
        room.join("black");
        assertEquals(GameStatus.IN_PROGRESS, room.status());
    }

    @Test
    void rejectsThirdPlayerAndSameUserJoiningTwice() {
        Room room = Room.create("r1", "ABC123", "white", NOW);
        BackendException same = assertThrows(BackendException.class, () -> room.join("white"));
        assertEquals(BackendException.Code.SAME_PLAYER, same.code());
        room.join("black");
        BackendException full = assertThrows(BackendException.class, () -> room.join("intruder"));
        assertEquals(BackendException.Code.ROOM_FULL, full.code());
    }

    @Test
    void alternatesTurnsAndRecordsMoves() {
        Room room = roomWithTwoPlayers();
        Move first = room.play("white", Position.fromNotation("e2"), Position.fromNotation("e4"), NOW);
        assertEquals(1, first.ply());
        assertEquals(Piece.Color.WHITE, first.color());
        assertEquals(Piece.Color.BLACK, room.activeColor());
        room.play("black", Position.fromNotation("e7"), Position.fromNotation("e5"), NOW);
        assertEquals(2, room.moves().size());
    }

    @Test
    void rejectsMoveOutOfTurnAndLeavesStateUnchanged() {
        Room room = roomWithTwoPlayers();
        BackendException exception = assertThrows(BackendException.class,
                () -> room.play("black", Position.fromNotation("e7"), Position.fromNotation("e5"), NOW));
        assertEquals(BackendException.Code.NOT_YOUR_TURN, exception.code());
        assertTrue(room.moves().isEmpty());
    }

    @Test
    void rejectsIllegalMoveWithIllegalMoveCode() {
        Room room = roomWithTwoPlayers();
        BackendException exception = assertThrows(BackendException.class,
                () -> room.play("white", Position.fromNotation("e2"), Position.fromNotation("e5"), NOW));
        assertEquals(BackendException.Code.ILLEGAL_MOVE, exception.code());
        assertTrue(room.moves().isEmpty());
    }

    @Test
    void outsidersCannotMoveAndGameMustStart() {
        Room room = Room.create("r1", "ABC123", "white", NOW);
        BackendException notStarted = assertThrows(BackendException.class,
                () -> room.play("white", Position.fromNotation("e2"), Position.fromNotation("e4"), NOW));
        assertEquals(BackendException.Code.GAME_NOT_STARTED, notStarted.code());
        room.join("black");
        BackendException outsider = assertThrows(BackendException.class,
                () -> room.play("stranger", Position.fromNotation("e2"), Position.fromNotation("e4"), NOW));
        assertEquals(BackendException.Code.NOT_PARTICIPANT, outsider.code());
    }
}
