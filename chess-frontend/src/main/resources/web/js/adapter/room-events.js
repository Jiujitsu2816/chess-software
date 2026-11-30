/** Outbound adapter: implements the RoomEvents port with a WebSocket connection to the backend. */
export class RoomEventsAdapter {
  #wsUrl;
  #WebSocketImpl;

  constructor(baseUrl, WebSocketImpl = globalThis.WebSocket) {
    this.#wsUrl = baseUrl.replace(/\/+$/, "").replace(/^http/, "ws") + "/ws";
    this.#WebSocketImpl = WebSocketImpl;
  }

  connect(roomId, onEvent) {
    const socket = new this.#WebSocketImpl(`${this.#wsUrl}?roomId=${encodeURIComponent(roomId)}`);
    socket.onmessage = (message) => {
      try {
        onEvent(JSON.parse(message.data));
      } catch {
        // Ignore malformed frames; the next REST call or event resynchronises the board.
      }
    };
    return () => socket.close();
  }
}
