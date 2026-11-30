package software.ulpgc.chess.core.notation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessPosition;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

import static org.junit.jupiter.api.Assertions.*;

class FenDeserializerTest {
    private final Deserializer<ChessPosition> parser = new FenDeserializer();

    @Test
    void parsesInitialPosition() {
        ChessPosition initial = parser.deserialize(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
        assertEquals(Board.initialPosition().toString(), initial.board().toString());
        assertEquals(Piece.Color.WHITE, initial.activeColor());
        assertEquals("KQkq", initial.castlingRights());
        assertTrue(initial.enPassantTarget().isEmpty());
        assertEquals(0, initial.halfmoveClock());
        assertEquals(1, initial.fullmoveNumber());
    }

    @Test
    void parsesCustomPosition() {
        ChessPosition custom = parser.deserialize("8/8/8/8/4P3/8/8/K6k b - e3 12 42");
        assertEquals(Piece.Color.WHITE, pieceAt(custom, "a1").getColor(), "Rank orientation");
        assertEquals(Piece.Color.BLACK, pieceAt(custom, "h1").getColor(), "File orientation");
        assertEquals(Piece.Type.PAWN, pieceAt(custom, "e4").getType(), "Sparse placement");
        assertEquals(Piece.Color.BLACK, custom.activeColor());
        assertEquals("-", custom.castlingRights());
        assertEquals(Position.fromNotation("e3"), custom.enPassantTarget().orElseThrow());
        assertEquals(12, custom.halfmoveClock());
        assertEquals(42, custom.fullmoveNumber());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"8/8/8/8/8/8/8/8", "8/8/8/8/8/8/8 w - - 0 1",
            "9/8/8/8/8/8/8/8 w - - 0 1", "7/8/8/8/8/8/8/8 w - - 0 1",
            "8P/8/8/8/8/8/8/8 w - - 0 1", "44/8/8/8/8/8/8/8 w - - 0 1",
            "7X/8/8/8/8/8/8/8 w - - 0 1", "8/8/8/8/8/8/8/8 x - - 0 1",
            "8/8/8/8/8/8/8/8 w KK - 0 1", "8/8/8/8/8/8/8/8 w - e4 0 1",
            "8/8/8/8/8/8/8/8 w - - -1 1", "8/8/8/8/8/8/8/8 w - - 0 0",
            "8/8/8/8/8/8/8/8 w - - 999999999999 1"})
    void rejectsInvalidFen(String fen) {
        assertThrows(IllegalArgumentException.class, () -> parser.deserialize(fen));
    }

    private static Piece pieceAt(ChessPosition position, String square) {
        return position.board().getSquare(Position.fromNotation(square)).getPiece();
    }
}
