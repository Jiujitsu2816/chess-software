package software.ulpgc.chess.frontend.adapter.local;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.ChessPosition;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.notation.Deserializer;
import software.ulpgc.chess.frontend.application.port.GameService;

import java.util.Objects;

/** In-process adapter: plays on a local ChessGame. To be replaced by an HTTP/WebSocket adapter. */
public class LocalGameService implements GameService {
    private final Deserializer<ChessPosition> deserializer;
    private ChessGame game;

    public LocalGameService(Deserializer<ChessPosition> deserializer) {
        this.deserializer = Objects.requireNonNull(deserializer, "deserializer");
        newGame();
    }

    @Override
    public void newGame() { game = new ChessGame(Board.initialPosition(), Piece.Color.WHITE); }

    @Override
    public void loadFen(String fen) {
        ChessPosition position = deserializer.deserialize(fen);
        game = ChessGame.fromPosition(position);
    }

    @Override
    public void move(Position from, Position to) { game.move(from, to); }

    @Override
    public Board board() { return game.getBoard(); }

    @Override
    public Piece.Color activeColor() { return game.getActiveColor(); }

    @Override
    public ChessGame.Status status() { return game.getStatus(); }

    @Override
    public boolean inCheck() { return game.isInCheck(); }
}
