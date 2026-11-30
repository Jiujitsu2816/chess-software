// Service port: the contract the application needs from the backend.
// JavaScript has no interfaces, so the contract is documented here and checked by the tests.
//
// interface GameService {
//   register(name)                      -> Promise<{ id, name, token }>
//   createRoom(token)                   -> Promise<RoomView>
//   joinRoom(token, code)               -> Promise<RoomView>
//   listRooms()                         -> Promise<RoomSummary[]>
//   getRoom(roomId)                     -> Promise<RoomView>
//   makeMove(token, roomId, from, to, promotion?) -> Promise<RoomView>  // promotion: QUEEN|ROOK|BISHOP|KNIGHT
//   history(roomId)                     -> Promise<MoveView[]>
// }
//
// interface RoomEvents {
//   connect(roomId, onEvent) -> close()  // onEvent receives { type, room }
// }
//
// Errors: the GameService implementation rejects with an object that has `code` and `message`.

export const REQUIRED_SERVICE_METHODS = [
  "register", "createRoom", "joinRoom", "listRooms", "getRoom", "makeMove", "history",
];
