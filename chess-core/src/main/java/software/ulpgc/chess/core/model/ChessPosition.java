package software.ulpgc.chess.core.model;

import java.util.Optional;

/** Everything a FEN string describes: the board plus whose turn it is, castling rights, en passant and counters. */
public record ChessPosition(Board board, Piece.Color activeColor, String castlingRights,
                            Optional<Position> enPassantTarget,
                            int halfmoveClock, int fullmoveNumber) {
}
