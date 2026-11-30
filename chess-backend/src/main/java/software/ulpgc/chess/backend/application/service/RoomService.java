package software.ulpgc.chess.backend.application.service;

import software.ulpgc.chess.backend.application.dto.*;
import software.ulpgc.chess.backend.application.port.in.RoomUseCases;
import software.ulpgc.chess.backend.application.port.out.IdGenerator;
import software.ulpgc.chess.backend.application.port.out.RoomEventPublisher;
import software.ulpgc.chess.backend.application.port.out.RoomRepository;
import software.ulpgc.chess.backend.application.port.out.UserRepository;
import software.ulpgc.chess.backend.domain.*;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.notation.FenSerializer;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static software.ulpgc.chess.backend.domain.BackendException.Code.*;

/** The use cases. Depends only on the domain and on ports: no HTTP, WebSocket or SQL here. */
public class RoomService implements RoomUseCases {
    private static final int MAX_NAME = 30;
    private static final int MAX_MESSAGE = 200;
    private static final int ROOM_LIST_SIZE = 20;
    private static final Set<String> PROMOTIONS = Set.of("QUEEN", "ROOK", "BISHOP", "KNIGHT");

    private final UserRepository users;
    private final RoomRepository rooms;
    private final RoomEventPublisher events;
    private final IdGenerator ids;
    private final Clock clock;

    public RoomService(UserRepository users, RoomRepository rooms, RoomEventPublisher events,
                       IdGenerator ids, Clock clock) {
        this.users = users;
        this.rooms = rooms;
        this.events = events;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public RegisteredUser register(String name) {
        String clean = requireText(name, MAX_NAME, "Name");
        User user = new User(ids.newId(), clean);
        String token = ids.newToken();
        users.save(user, token);
        return new RegisteredUser(user.id(), user.name(), token);
    }

    @Override
    public PlayerView identify(String token) {
        User user = authenticate(token);
        return new PlayerView(user.id(), user.name());
    }

    @Override
    public RoomView createRoom(String token) {
        User host = authenticate(token);
        String code = ids.newRoomCode();
        while (rooms.findByCode(code).isPresent()) code = ids.newRoomCode();
        Room room = Room.create(ids.newId(), code, host.id(), clock.instant());
        rooms.save(room);
        return view(room);
    }

    @Override
    public RoomView joinRoom(String token, String code) {
        User guest = authenticate(token);
        String normalized = requireText(code, 6, "Room code").toUpperCase(Locale.ROOT);
        Room room = rooms.findByCode(normalized)
                .orElseThrow(() -> new BackendException(ROOM_NOT_FOUND, "No room with code " + normalized));
        room.join(guest.id());
        return saveAndPublish(room, "player_joined");
    }

    @Override
    public RoomView makeMove(String token, String roomId, String from, String to, String promotion) {
        User player = authenticate(token);
        Room room = findRoom(roomId);
        room.play(player.id(), square(from), square(to), promotion(promotion), clock.instant());
        return saveAndPublish(room, room.status() == GameStatus.FINISHED ? "game_over" : "move_played");
    }

    @Override
    public RoomView getRoom(String roomId) {
        return view(findRoom(roomId));
    }

    @Override
    public List<RoomSummary> listRooms() {
        return rooms.findRecent(ROOM_LIST_SIZE).stream()
                .map(room -> new RoomSummary(room.id(), room.code(), room.status().name(), player(room.whiteId()),
                        room.blackId() == null ? null : player(room.blackId()), room.moves().size()))
                .toList();
    }

    @Override
    public List<MoveView> history(String roomId) {
        return findRoom(roomId).moves().stream().map(RoomService::moveView).toList();
    }

    @Override
    public ChatMessage sendMessage(String token, String roomId, String text) {
        User author = authenticate(token);
        if (!findRoom(roomId).isPlayer(author.id()))
            throw new BackendException(NOT_PARTICIPANT, "Only the players of this room can write");
        ChatMessage message = new ChatMessage(author.name(), requireText(text, MAX_MESSAGE, "Message"),
                clock.instant().toString());
        events.publish(roomId, RoomEvent.chat(message));
        return message;
    }

    private RoomView saveAndPublish(Room room, String eventType) {
        rooms.save(room);
        RoomView view = view(room);
        events.publish(room.id(), RoomEvent.of(eventType, view));
        return view;
    }

    private User authenticate(String token) {
        return users.findByToken(token == null ? "" : token)
                .orElseThrow(() -> new BackendException(UNAUTHORIZED, "Missing or invalid token"));
    }

    private Room findRoom(String roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new BackendException(ROOM_NOT_FOUND, "No room with id " + roomId));
    }

    private static String requireText(String text, int maxLength, String field) {
        String clean = text == null ? "" : text.strip();
        if (clean.isEmpty() || clean.length() > maxLength)
            throw new BackendException(INVALID_REQUEST, field + " must have 1 to " + maxLength + " characters");
        return clean;
    }

    private static Position square(String notation) {
        if (notation == null || !notation.matches("[a-h][1-8]"))
            throw new BackendException(INVALID_REQUEST, "Squares must look like e2, got: " + notation);
        return Position.fromNotation(notation);
    }

    private static Piece.Type promotion(String piece) {
        if (piece == null || piece.isBlank()) return null;
        String upper = piece.strip().toUpperCase(Locale.ROOT);
        if (!PROMOTIONS.contains(upper))
            throw new BackendException(INVALID_REQUEST, "Promotion must be QUEEN, ROOK, BISHOP or KNIGHT");
        return Piece.Type.valueOf(upper);
    }

    private RoomView view(Room room) {
        return new RoomView(room.id(), room.code(), room.status().name(),
                player(room.whiteId()), room.blackId() == null ? null : player(room.blackId()),
                room.activeColor().name(), room.inCheck(),
                room.result().map(Enum::name).orElse(null), room.endReason().map(Enum::name).orElse(null),
                FenSerializer.placement(room.board()),
                room.moves().stream().map(RoomService::moveView).toList());
    }

    private static MoveView moveView(Move move) {
        return new MoveView(move.ply(), move.color().name(), move.from().toString(), move.to().toString(),
                move.promotion() == null ? null : move.promotion().name(), move.playedAt().toString());
    }

    private PlayerView player(String userId) {
        return new PlayerView(userId, users.findById(userId).map(User::name).orElse("unknown"));
    }
}
