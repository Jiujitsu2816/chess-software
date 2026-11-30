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
        Move first = room.play("white", Position.fromNotation("e2"), Position.fromNotation("e4"), null, NOW);
        assertEquals(1, first.ply());
        assertEquals(Piece.Color.WHITE, first.color());
        assertEquals(Piece.Color.BLACK, room.activeColor());
        room.play("black", Position.fromNotation("e7"), Position.fromNotation("e5"), null, NOW);
        assertEquals(2, room.moves().size());
    }

    @Test
    void rejectsMoveOutOfTurnAndLeavesStateUnchanged() {
        Room room = roomWithTwoPlayers();
        BackendException exception = assertThrows(BackendException.class,
                () -> room.play("black", Position.fromNotation("e7"), Position.fromNotation("e5"), null, NOW));
        assertEquals(BackendException.Code.NOT_YOUR_TURN, exception.code());
        assertTrue(room.moves().isEmpty());
    }

    @Test
    void rejectsIllegalMoveWithIllegalMoveCode() {
        Room room = roomWithTwoPlayers();
        BackendException exception = assertThrows(BackendException.class,
                () -> room.play("white", Position.fromNotation("e2"), Position.fromNotation("e5"), null, NOW));
        assertEquals(BackendException.Code.ILLEGAL_MOVE, exception.code());
        assertTrue(room.moves().isEmpty());
    }

    @Test
    void outsidersCannotMoveAndGameMustStart() {
        Room room = Room.create("r1", "ABC123", "white", NOW);
        BackendException notStarted = assertThrows(BackendException.class,
                () -> room.play("white", Position.fromNotation("e2"), Position.fromNotation("e4"), null, NOW));
        assertEquals(BackendException.Code.GAME_NOT_STARTED, notStarted.code());
        room.join("black");
        BackendException outsider = assertThrows(BackendException.class,
                () -> room.play("stranger", Position.fromNotation("e2"), Position.fromNotation("e4"), null, NOW));
        assertEquals(BackendException.Code.NOT_PARTICIPANT, outsider.code());
    }

    private static void play(Room room, String... moves) {
        for (int i = 0; i < moves.length; i++) {
            String player = i % 2 == 0 ? "white" : "black";
            room.play(player, Position.fromNotation(moves[i].substring(0, 2)),
                    Position.fromNotation(moves[i].substring(2, 4)), null, NOW);
        }
    }

    @Test
    void checkmateFinishesTheRoomAndBlocksFurtherMoves() {
        Room room = roomWithTwoPlayers();
        play(room, "f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(GameStatus.FINISHED, room.status());
        assertEquals(Room.Result.BLACK_WINS, room.result().orElseThrow());
        assertEquals("CHECKMATE", room.endReason().orElseThrow().name());
        assertTrue(room.inCheck());
        BackendException over = assertThrows(BackendException.class,
                () -> room.play("white", Position.fromNotation("a2"), Position.fromNotation("a3"), null, NOW));
        assertEquals(BackendException.Code.GAME_OVER, over.code());
    }

    @Test
    void castlingIsAcceptedThroughTheRoom() {
        Room room = roomWithTwoPlayers();
        play(room, "e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1");
        assertEquals(Piece.Type.ROOK, room.board().getSquare(Position.fromNotation("f1")).getPiece().getType());
    }

    @Test
    void leavingTheKingInCheckIsAnIllegalMove() {
        Room room = roomWithTwoPlayers();
        play(room, "e2e4", "f7f6", "d1h5");
        BackendException exception = assertThrows(BackendException.class,
                () -> room.play("black", Position.fromNotation("a7"), Position.fromNotation("a6"), null, NOW));
        assertEquals(BackendException.Code.ILLEGAL_MOVE, exception.code());
        assertEquals("Your king is in check", exception.getMessage());
    }

    @Test
    void restoringReplaysMovesIncludingPromotion() {
        Room room = roomWithTwoPlayers();
        play(room, "a2a4", "b7b5", "a4b5", "a7a6", "b5a6", "c8b7", "a6b7", "h7h6");
        Move promotion = room.play("white", Position.fromNotation("b7"), Position.fromNotation("a8"),
                Piece.Type.KNIGHT, NOW);
        assertEquals(Piece.Type.KNIGHT, promotion.promotion());
        Room restored = Room.restore(room.id(), room.code(), room.whiteId(), room.blackId(), room.moves(), NOW);
        assertEquals(Piece.Type.KNIGHT, restored.board().getSquare(Position.fromNotation("a8")).getPiece().getType());
        assertEquals(Piece.Color.BLACK, restored.activeColor());
    }
}
