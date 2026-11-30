// Ports of the frontend application. JavaScript has no interfaces, so they are documented here;
// adapter/http-game-service.js and adapter/room-events.js implement them, and the tests use doubles.
//
// GameService (talks to the backend REST API). Every method returns a Promise and rejects with
// an Error that has `code` and `message` when the backend refuses the request.
//   register(name)                                -> { id, name, token }
//   createRoom(token)                             -> RoomView
//   joinRoom(token, code)                         -> RoomView
//   listRooms()                                   -> [{ id, code, status, white, black, moves }]
//   getRoom(roomId)                               -> RoomView
//   makeMove(token, roomId, from, to, promotion)  -> RoomView
//   sendMessage(token, roomId, text)              -> { author, text, sentAt }
//
// RoomEvents (live updates of one room; the token identifies the user for presence):
//   connect(roomId, token, onEvent, onClose) -> close()   // onEvent receives { type, room, message, online }
export {};
