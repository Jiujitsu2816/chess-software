package software.ulpgc.chess.backend.domain;

/** Life cycle of a room: created by one player, started when the second joins, finished by mate or stalemate. */
public enum GameStatus {
    WAITING_FOR_OPPONENT,
    IN_PROGRESS,
    FINISHED
}
