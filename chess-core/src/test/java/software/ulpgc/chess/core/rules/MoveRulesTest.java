package software.ulpgc.chess.core.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.notation.FenDeserializer;
import software.ulpgc.chess.core.notation.FenSerializer;

import static org.junit.jupiter.api.Assertions.*;

class MoveRulesTest {

    @ParameterizedTest(name = "{0}-{1} is legal in the start position")
    @CsvSource({"e2,e4", "e2,e3", "g1,f3", "b1,c3"})
    void acceptsLegalOpeningMoves(String from, String to) {
        Board board = Board.initialPosition();
        assertDoesNotThrow(() -> MoveRules.validate(board, Position.fromNotation(from), Position.fromNotation(to)));
    }

    @ParameterizedTest(name = "{0}-{1} is illegal in the start position")
    @CsvSource({"e2,e5", "a1,a3", "g1,g3", "e2,d3", "d1,d3", "c1,c4"})
    void rejectsIllegalOpeningMoves(String from, String to) {
        Board board = Board.initialPosition();
        assertThrows(IllegalMoveException.class,
                () -> MoveRules.validate(board, Position.fromNotation(from), Position.fromNotation(to)));
    }

    @Test
    void rookCannotJumpOverPieces() {
        Board board = new FenDeserializer().deserialize("8/8/8/8/P7/8/8/R3K3 w - - 0 1").board();
        assertThrows(IllegalMoveException.class,
                () -> MoveRules.validate(board, Position.fromNotation("a1"), Position.fromNotation("a5")));
        assertDoesNotThrow(() -> MoveRules.validate(board, Position.fromNotation("a1"), Position.fromNotation("a3")));
    }

    @Test
    void pawnCapturesOnlyDiagonally() {
        Board board = new FenDeserializer().deserialize("8/8/8/3p4/4P3/8/8/8 w - - 0 1").board();
        assertDoesNotThrow(() -> MoveRules.validate(board, Position.fromNotation("e4"), Position.fromNotation("d5")));
        assertDoesNotThrow(() -> MoveRules.validate(board, Position.fromNotation("e4"), Position.fromNotation("e5")));
        assertThrows(IllegalMoveException.class,
                () -> MoveRules.validate(board, Position.fromNotation("e4"), Position.fromNotation("e6")),
                "double step only from the starting rank");
    }

    @Test
    void pawnCannotCaptureForward() {
        Board board = new FenDeserializer().deserialize("8/8/8/4p3/4P3/8/8/8 w - - 0 1").board();
        assertThrows(IllegalMoveException.class,
                () -> MoveRules.validate(board, Position.fromNotation("e4"), Position.fromNotation("e5")));
    }

    @Test
    void gameRejectsMoveOutOfTurnAndKeepsTurnAfterInvalidMove() {
        ChessGame game = new ChessGame(Board.initialPosition(), Piece.Color.WHITE);
        assertThrows(IllegalArgumentException.class,
                () -> game.move(Position.fromNotation("e7"), Position.fromNotation("e5")));
        assertThrows(IllegalMoveException.class,
                () -> game.move(Position.fromNotation("e2"), Position.fromNotation("e5")));
        assertEquals(Piece.Color.WHITE, game.getActiveColor());
        game.move(Position.fromNotation("e2"), Position.fromNotation("e4"));
        assertEquals(Piece.Color.BLACK, game.getActiveColor());
    }

    @Test
    void serializesPlacementAsFen() {
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR",
                FenSerializer.placement(Board.initialPosition()));
        assertEquals("8/8/8/8/4P3/8/8/K6k",
                FenSerializer.placement(new FenDeserializer().deserialize("8/8/8/8/4P3/8/8/K6k b - e3 12 42").board()));
    }
}
