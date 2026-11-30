package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.backend.application.dto.*;

import java.util.List;

/** Input port: everything a client can ask the backend to do. Errors are BackendException. */
public interface RoomUseCases {
    RegisteredUser register(String name);

    /** The user behind a token, so a live connection knows who is online. */
    PlayerView identify(String token);

    RoomView createRoom(String token);

    RoomView joinRoom(String token, String code);

    /** {@code promotion} is optional (QUEEN, ROOK, BISHOP, KNIGHT); queen when null. */
    RoomView makeMove(String token, String roomId, String from, String to, String promotion);

    RoomView getRoom(String roomId);

    /** Recent rooms of any status: join the waiting ones, open the others to watch or review them. */
    List<RoomSummary> listRooms();

    List<MoveView> history(String roomId);

    /** Room chat: only the two players can write; the message is broadcast, not stored. */
    ChatMessage sendMessage(String token, String roomId, String text);
}
