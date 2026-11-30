package software.ulpgc.chess.backend.fake;

import software.ulpgc.chess.backend.application.port.out.RoomRepository;
import software.ulpgc.chess.backend.domain.Room;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Test double of the RoomRepository port. Stores the same instances it receives. */
public class InMemoryRoomRepository implements RoomRepository {
    private final Map<String, Room> rooms = new LinkedHashMap<>();

    @Override public void save(Room room) { rooms.put(room.id(), room); }
    @Override public Optional<Room> findById(String id) { return Optional.ofNullable(rooms.get(id)); }
    @Override public Optional<Room> findByCode(String code) {
        return rooms.values().stream().filter(room -> room.code().equals(code)).findFirst();
    }
    @Override public List<Room> findRecent(int limit) {
        List<Room> newestFirst = new ArrayList<>(rooms.values());
        Collections.reverse(newestFirst);
        return newestFirst.stream().limit(limit).toList();
    }
}
