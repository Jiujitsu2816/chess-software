package software.ulpgc.chess.core.rules;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.notation.FenDeserializer;
import software.ulpgc.chess.core.notation.FenSerializer;

import static org.junit.jupiter.api.Assertions.*;

class ChessGameRulesTest {

    private static ChessGame fromFen(String fen) {
        return ChessGame.fromPosition(new FenDeserializer().deserialize(fen));
    }

    private static ChessGame start() {
        return new ChessGame(Board.initialPosition(), Piece.Color.WHITE);
    }

    /** Plays moves written as "e2e4", or "e7e8n" for promotion to a knight. */
    private static void play(ChessGame game, String... moves) {
        for (String move : moves) {
            Piece.Type promotion = move.length() == 5 ? switch (move.charAt(4)) {
                case 'q' -> Piece.Type.QUEEN;
                case 'r' -> Piece.Type.ROOK;
                case 'b' -> Piece.Type.BISHOP;
                case 'n' -> Piece.Type.KNIGHT;
                default -> throw new IllegalArgumentException(move);
            } : null;
            game.move(Position.fromNotation(move.substring(0, 2)), Position.fromNotation(move.substring(2, 4)), promotion);
        }
    }

    private static Piece at(ChessGame game, String square) {
        return game.getBoard().getSquare(Position.fromNotation(square)).getPiece();
    }

    private static void assertIllegal(ChessGame game, String move) {
        assertThrows(IllegalMoveException.class, () -> play(game, move), move + " should be illegal");
    }

    // ---- Castling

    @Test
    void whiteCastlesKingSideMovingTheRook() {
        ChessGame game = start();
        play(game, "e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1");
        assertEquals(Piece.Type.KING, at(game, "g1").getType());
        assertEquals(Piece.Type.ROOK, at(game, "f1").getType());
        assertNull(at(game, "h1"));
        assertNull(at(game, "e1"));
        assertFalse(game.getCastlingRights().kingSide(Piece.Color.WHITE));
        assertFalse(game.getCastlingRights().queenSide(Piece.Color.WHITE));
    }

    @Test
    void blackCastlesQueenSide() {
        ChessGame game = fromFen("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1");
        play(game, "e8c8");
        assertEquals(Piece.Type.KING, at(game, "c8").getType());
        assertEquals(Piece.Type.ROOK, at(game, "d8").getType());
        assertNull(at(game, "a8"));
    }

    @Test
    void cannotCastleThroughPieces() {
        assertIllegal(start(), "e1g1");
    }

    @Test
    void cannotCastleAfterTheKingMoved() {
        ChessGame game = fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        play(game, "e1f1", "e8f8", "f1e1", "f8e8");
        assertIllegal(game, "e1g1");
    }

    @Test
    void cannotCastleWithARookThatMoved() {
        ChessGame game = fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        play(game, "h1h2", "a8a7", "h2h1", "a7a8");
        assertIllegal(game, "e1g1");
        play(game, "e1c1");
        assertEquals(Piece.Type.KING, at(game, "c1").getType(), "queen side still allowed");
    }

    @Test
    void cannotCastleOutOfOrThroughOrIntoCheck() {
        assertIllegal(fromFen("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1"), "e1g1");  // in check
        assertIllegal(fromFen("5rk1/8/8/8/8/8/8/R3K2R w KQ - 0 1"), "e1g1");   // f1 attacked
        assertIllegal(fromFen("6rk/8/8/8/8/8/8/R3K2R w KQ - 0 1"), "e1g1");    // g1 attacked
        ChessGame bAttacked = fromFen("1r4k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");   // only b1 attacked: allowed
        play(bAttacked, "e1c1");
        assertEquals(Piece.Type.KING, at(bAttacked, "c1").getType());
    }

    @Test
    void castlingRightsFromFenAreRespected() {
        assertIllegal(fromFen("r3k2r/8/8/8/8/8/8/R3K2R w Qkq - 0 1"), "e1g1");
    }

    // ---- En passant and promotion

    @Test
    void enPassantCapturesThePawnBesideAndOnlyImmediately() {
        ChessGame game = start();
        play(game, "e2e4", "a7a6", "e4e5", "d7d5", "e5d6");
        assertEquals(Piece.Type.PAWN, at(game, "d6").getType());
        assertNull(at(game, "d5"), "captured pawn removed");

        ChessGame late = start();
        play(late, "e2e4", "a7a6", "e4e5", "d7d5", "h2h3", "h7h6");
        assertIllegal(late, "e5d6");
    }

    @Test
    void pawnPromotesToQueenByDefaultOrToTheChosenPiece() {
        ChessGame queen = fromFen("k7/4P3/8/8/8/8/8/4K3 w - - 0 1");
        play(queen, "e7e8");
        assertEquals(Piece.Type.QUEEN, at(queen, "e8").getType());

        ChessGame knight = fromFen("k7/4P3/8/8/8/8/8/4K3 w - - 0 1");
        play(knight, "e7e8n");
        assertEquals(Piece.Type.KNIGHT, at(knight, "e8").getType());
        assertEquals(Piece.Color.WHITE, at(knight, "e8").getColor());

        ChessGame king = fromFen("k7/4P3/8/8/8/8/8/4K3 w - - 0 1");
        assertThrows(IllegalMoveException.class, () -> king.move(Position.fromNotation("e7"),
                Position.fromNotation("e8"), Piece.Type.KING));
    }

    // ---- Check

    @Test
    void cannotLeaveTheKingInCheckOrMoveAPinnedPiece() {
        ChessGame pinned = fromFen("4r1k1/8/8/8/8/8/4B3/4K3 w - - 0 1");
        assertIllegal(pinned, "e2d3");
        ChessGame intoCheck = fromFen("4r1k1/8/8/8/8/8/8/3K4 w - - 0 1");
        assertIllegal(intoCheck, "d1e1");
    }

    @Test
    void mustAnswerCheck() {
        ChessGame game = fromFen("4r1k1/8/8/8/8/8/P7/4K3 w - - 0 1");
        assertTrue(game.isInCheck());
        assertIllegal(game, "a2a3");
        play(game, "e1d1");
        assertFalse(game.isOver());
    }

    @Test
    void theKingCanNeverBeCaptured() {
        ChessGame game = start();
        play(game, "e2e4", "f7f6", "d1h5");
        assertTrue(game.isInCheck());
        assertIllegal(game, "a7a6");  // ignoring the check is not allowed
    }

    // ---- End of game

    @Test
    void foolsMateEndsTheGameWithBlackWinning() {
        ChessGame game = start();
        play(game, "f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(ChessGame.Status.CHECKMATE, game.getStatus());
        assertTrue(game.isOver());
        assertEquals(Piece.Color.BLACK, game.winner().orElseThrow());
        assertIllegal(game, "a2a3");
    }

    @Test
    void scholarsMateEndsTheGameWithWhiteWinning() {
        ChessGame game = start();
        play(game, "e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7");
        assertEquals(ChessGame.Status.CHECKMATE, game.getStatus());
        assertEquals(Piece.Color.WHITE, game.winner().orElseThrow());
    }

    @Test
    void stalemateEndsTheGameWithoutWinner() {
        ChessGame game = fromFen("7k/8/5Q2/8/8/8/8/6K1 w - - 0 1");
        play(game, "f6g6");
        assertEquals(ChessGame.Status.STALEMATE, game.getStatus());
        assertTrue(game.winner().isEmpty());
        assertFalse(game.isInCheck());
    }

    @Test
    void rejectedMoveLeavesTheGameUnchanged() {
        ChessGame game = start();
        String before = FenSerializer.placement(game.getBoard());
        assertIllegal(game, "e1e2");
        assertEquals(before, FenSerializer.placement(game.getBoard()));
        assertEquals(Piece.Color.WHITE, game.getActiveColor());
    }
}
