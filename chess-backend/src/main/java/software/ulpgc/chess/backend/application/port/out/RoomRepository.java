package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.domain.Room;

import java.util.List;
import java.util.Optional;

public interface RoomRepository {
    void save(Room room);
    Optional<Room> findById(String id);
    Optional<Room> findByCode(String code);
    /** Rooms still waiting for a second player. */
    List<Room> findWaiting();
}
