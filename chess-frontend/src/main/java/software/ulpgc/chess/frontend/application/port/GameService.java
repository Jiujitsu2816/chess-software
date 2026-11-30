package software.ulpgc.chess.frontend.application.port;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

/**
 * Service port used by the UI. The UI never talks to the game engine or the network
 * directly; an adapter (local today, HTTP/WebSocket later) implements this interface.
 */
public interface GameService {
    void newGame();
    void loadFen(String fen);
    void move(Position from, Position to);
    Board board();
    Piece.Color activeColor();
    ChessGame.Status status();
    boolean inCheck();
}
