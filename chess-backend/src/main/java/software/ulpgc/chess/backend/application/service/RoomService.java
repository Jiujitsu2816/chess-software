package software.ulpgc.chess.backend.application.service;

import software.ulpgc.chess.backend.application.dto.*;
import software.ulpgc.chess.backend.application.port.in.*;
import software.ulpgc.chess.backend.application.port.out.IdGenerator;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;
import software.ulpgc.chess.backend.application.port.out.RoomRepository;
import software.ulpgc.chess.backend.application.port.out.UserRepository;
import software.ulpgc.chess.backend.domain.BackendException;
import software.ulpgc.chess.backend.domain.GameStatus;
import software.ulpgc.chess.backend.domain.Move;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.backend.domain.User;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.notation.FenSerializer;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static software.ulpgc.chess.backend.domain.BackendException.Code.*;

/**
 * Use cases of the backend. Depends only on the domain and on ports: it knows nothing about
 * HTTP, WebSocket or SQLite.
 */
public class RoomService implements RegisterUserUseCase, CreateRoomUseCase, JoinRoomUseCase,
        MakeMoveUseCase, GetRoomUseCase, ListOpenRoomsUseCase, GetHistoryUseCase {

    private static final int MAX_NAME_LENGTH = 30;

    private final UserRepository users;
    private final RoomRepository rooms;
    private final RoomEventPublisher events;
    private final IdGenerator ids;
    private final Clock clock;

    public RoomService(UserRepository users, RoomRepository rooms, RoomEventPublisher events,
                       IdGenerator ids, Clock clock) {
        this.users = Objects.requireNonNull(users, "users");
        this.rooms = Objects.requireNonNull(rooms, "rooms");
        this.events = Objects.requireNonNull(events, "events");
        this.ids = Objects.requireNonNull(ids, "ids");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public RegisteredUser register(String name) {
        String cleanName = name == null ? "" : name.strip();
        if (cleanName.isEmpty() || cleanName.length() > MAX_NAME_LENGTH)
            throw new BackendException(INVALID_REQUEST, "Name must have 1 to " + MAX_NAME_LENGTH + " characters");
        User user = new User(ids.newId(), cleanName);
        String token = ids.newToken();
        users.save(user, token);
        return new RegisteredUser(user.id(), user.name(), token);
    }

    @Override
    public RoomView createRoom(String token) {
        User host = authenticate(token);
        String code = uniqueRoomCode();
        Room room = Room.create(ids.newId(), code, host.id(), clock.instant());
        rooms.save(room);
        return view(room);
    }

    @Override
    public RoomView joinRoom(String token, String code) {
        User guest = authenticate(token);
        String normalized = code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
        Room room = rooms.findByCode(normalized)
                .orElseThrow(() -> new BackendException(ROOM_NOT_FOUND, "No room with code " + normalized));
        room.join(guest.id());
        rooms.save(room);
        RoomView view = view(room);
        events.publish(room.id(), new RoomEvent("player_joined", view));
        return view;
    }

    @Override
    public RoomView makeMove(String token, String roomId, String from, String to, String promotion) {
        User player = authenticate(token);
        Room room = findRoom(roomId);
        Position origin = parseSquare(from);
        Position destination = parseSquare(to);
        room.play(player.id(), origin, destination, parsePromotion(promotion), clock.instant());
        rooms.save(room);
        RoomView view = view(room);
        String type = room.status() == GameStatus.FINISHED ? "game_over" : "move_played";
        events.publish(room.id(), new RoomEvent(type, view));
        return view;
    }

    @Override
    public RoomView getRoom(String roomId) {
        return view(findRoom(roomId));
    }

    @Override
    public List<RoomSummary> listOpenRooms() {
        return rooms.findWaiting().stream()
                .map(room -> new RoomSummary(room.id(), room.code(), playerName(room.whiteId())))
                .toList();
    }

    @Override
    public List<MoveView> history(String roomId) {
        return findRoom(roomId).moves().stream().map(this::moveView).toList();
    }

    private User authenticate(String token) {
        if (token == null || token.isBlank())
            throw new BackendException(UNAUTHORIZED, "Missing token");
        return users.findByToken(token)
                .orElseThrow(() -> new BackendException(UNAUTHORIZED, "Invalid token"));
    }

    private Room findRoom(String roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new BackendException(ROOM_NOT_FOUND, "No room with id " + roomId));
    }

    private String uniqueRoomCode() {
        String code;
        do {
            code = ids.newRoomCode();
        } while (rooms.findByCode(code).isPresent());
        return code;
    }

    private Position parseSquare(String notation) {
        if (notation == null || !notation.matches("[a-h][1-8]"))
            throw new BackendException(INVALID_REQUEST, "Squares must look like e2, got: " + notation);
        return Position.fromNotation(notation);
    }

    private Piece.Type parsePromotion(String promotion) {
        if (promotion == null || promotion.isBlank()) return null;
        return switch (promotion.strip().toUpperCase(Locale.ROOT)) {
            case "QUEEN" -> Piece.Type.QUEEN;
            case "ROOK" -> Piece.Type.ROOK;
            case "BISHOP" -> Piece.Type.BISHOP;
            case "KNIGHT" -> Piece.Type.KNIGHT;
            default -> throw new BackendException(INVALID_REQUEST,
                    "Promotion must be QUEEN, ROOK, BISHOP or KNIGHT, got: " + promotion);
        };
    }

    private RoomView view(Room room) {
        return new RoomView(
                room.id(),
                room.code(),
                room.status().name(),
                player(room.whiteId()),
                room.blackId() == null ? null : player(room.blackId()),
                room.activeColor().name(),
                room.inCheck(),
                room.result().map(Enum::name).orElse(null),
                room.endReason().map(Enum::name).orElse(null),
                FenSerializer.placement(room.board()),
                room.moves().stream().map(this::moveView).toList());
    }

    private MoveView moveView(Move move) {
        return new MoveView(move.ply(), move.color().name(), move.from().toString(), move.to().toString(),
                move.promotion() == null ? null : move.promotion().name(), move.playedAt().toString());
    }

    private PlayerView player(String userId) {
        return new PlayerView(userId, playerName(userId));
    }

    private String playerName(String userId) {
        return users.findById(userId).map(User::name).orElse("unknown");
    }
}
