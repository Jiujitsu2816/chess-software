package software.ulpgc.chess.backend.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.ulpgc.chess.backend.application.dto.ChatMessage;
import software.ulpgc.chess.backend.application.dto.RegisteredUser;
import software.ulpgc.chess.backend.application.dto.RoomSummary;
import software.ulpgc.chess.backend.application.dto.RoomView;
import software.ulpgc.chess.backend.application.service.RoomService;
import software.ulpgc.chess.backend.domain.BackendException;
import software.ulpgc.chess.backend.fake.InMemoryRoomRepository;
import software.ulpgc.chess.backend.fake.InMemoryUserRepository;
import software.ulpgc.chess.backend.fake.RecordingEventPublisher;
import software.ulpgc.chess.backend.fake.SequentialIdGenerator;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Use-case tests with doubles of every output port: no HTTP, no database. */
class RoomServiceTest {
    private RoomService service;
    private RecordingEventPublisher events;
    private RegisteredUser alice;
    private RegisteredUser bob;

    @BeforeEach
    void setUp() {
        events = new RecordingEventPublisher();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
        service = new RoomService(new InMemoryUserRepository(), new InMemoryRoomRepository(), events,
                new SequentialIdGenerator(), clock);
        alice = service.register("Alice");
        bob = service.register("Bob");
    }

    @Test
    void createJoinPlayAndReadHistory() {
        RoomView room = service.createRoom(alice.token());
        assertEquals("WAITING_FOR_OPPONENT", room.status());
        assertEquals("ROOM01", room.code());

        RoomView joined = service.joinRoom(bob.token(), "room01");
        assertEquals("IN_PROGRESS", joined.status());
        assertEquals("Bob", joined.black().name());

        service.makeMove(alice.token(), room.id(), "e2", "e4", null);
        RoomView after = service.makeMove(bob.token(), room.id(), "e7", "e5", null);
        assertEquals("WHITE", after.activeColor());
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR", after.placement());
        assertEquals(2, service.history(room.id()).size());
        assertEquals(List.of("player_joined", "move_played", "move_played"), events.types);
    }

    @Test
    void listsRecentRoomsNewestFirstWithTheirStatus() {
        RoomView older = service.createRoom(alice.token());
        RoomView newer = service.createRoom(alice.token());
        service.joinRoom(bob.token(), older.code());
        List<RoomSummary> list = service.listRooms();
        assertEquals(List.of(newer.id(), older.id()), list.stream().map(RoomSummary::id).toList());
        assertEquals("WAITING_FOR_OPPONENT", list.get(0).status());
        assertEquals("IN_PROGRESS", list.get(1).status());
        assertEquals("Bob", list.get(1).black().name());
    }

    @Test
    void identifiesTheUserBehindAToken() {
        assertEquals("Alice", service.identify(alice.token()).name());
        assertThrows(BackendException.class, () -> service.identify("nope"));
    }

    @Test
    void rejectsUnknownTokenAndUnknownRoom() {
        BackendException badToken = assertThrows(BackendException.class, () -> service.createRoom("nope"));
        assertEquals(BackendException.Code.UNAUTHORIZED, badToken.code());
        BackendException badRoom = assertThrows(BackendException.class, () -> service.getRoom("missing"));
        assertEquals(BackendException.Code.ROOM_NOT_FOUND, badRoom.code());
        BackendException badCode = assertThrows(BackendException.class, () -> service.joinRoom(bob.token(), "ZZZZZZ"));
        assertEquals(BackendException.Code.ROOM_NOT_FOUND, badCode.code());
    }

    @Test
    void rejectsMalformedSquaresAndNames() {
        RoomView room = service.createRoom(alice.token());
        service.joinRoom(bob.token(), room.code());
        BackendException square = assertThrows(BackendException.class,
                () -> service.makeMove(alice.token(), room.id(), "e9", "e4", null));
        assertEquals(BackendException.Code.INVALID_REQUEST, square.code());
        BackendException name = assertThrows(BackendException.class, () -> service.register("   "));
        assertEquals(BackendException.Code.INVALID_REQUEST, name.code());
    }

    @Test
    void failedMoveDoesNotPublishEvent() {
        RoomView room = service.createRoom(alice.token());
        service.joinRoom(bob.token(), room.code());
        int before = events.types.size();
        assertThrows(BackendException.class, () -> service.makeMove(alice.token(), room.id(), "e2", "e5", null));
        assertEquals(before, events.types.size());
    }

    @Test
    void checkmateIsReportedInTheViewAndAsGameOverEvent() {
        RoomView room = service.createRoom(alice.token());
        service.joinRoom(bob.token(), room.code());
        service.makeMove(alice.token(), room.id(), "f2", "f3", null);
        service.makeMove(bob.token(), room.id(), "e7", "e5", null);
        service.makeMove(alice.token(), room.id(), "g2", "g4", null);
        RoomView mate = service.makeMove(bob.token(), room.id(), "d8", "h4", null);
        assertEquals("FINISHED", mate.status());
        assertEquals("BLACK_WINS", mate.result());
        assertEquals("CHECKMATE", mate.endReason());
        assertTrue(mate.check());
        assertEquals("game_over", events.types.get(events.types.size() - 1));
        BackendException over = assertThrows(BackendException.class,
                () -> service.makeMove(alice.token(), room.id(), "a2", "a3", null));
        assertEquals(BackendException.Code.GAME_OVER, over.code());
    }

    @Test
    void rejectsUnknownPromotionPiece() {
        RoomView room = service.createRoom(alice.token());
        service.joinRoom(bob.token(), room.code());
        BackendException exception = assertThrows(BackendException.class,
                () -> service.makeMove(alice.token(), room.id(), "e2", "e4", "KING"));
        assertEquals(BackendException.Code.INVALID_REQUEST, exception.code());
    }

    @Test
    void chatIsBroadcastToTheRoomOnlyForItsPlayers() {
        RoomView room = service.createRoom(alice.token());
        ChatMessage message = service.sendMessage(alice.token(), room.id(), "  good luck  ");
        assertEquals("Alice", message.author());
        assertEquals("good luck", message.text());
        assertEquals("chat", events.types.get(events.types.size() - 1));

        RegisteredUser eve = service.register("Eve");
        BackendException outsider = assertThrows(BackendException.class,
                () -> service.sendMessage(eve.token(), room.id(), "hello"));
        assertEquals(BackendException.Code.NOT_PARTICIPANT, outsider.code());
        BackendException empty = assertThrows(BackendException.class,
                () -> service.sendMessage(alice.token(), room.id(), "   "));
        assertEquals(BackendException.Code.INVALID_REQUEST, empty.code());
    }
}
