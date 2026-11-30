/** Outbound adapter: implements the GameService port with fetch against the backend's REST API. */
export class GameServiceError extends Error {
  constructor(code, message, status) {
    super(message);
    this.code = code;
    this.status = status;
  }
}

export class HttpGameService {
  #baseUrl;
  #fetch;

  constructor(baseUrl, fetchImpl = (...args) => globalThis.fetch(...args)) {
    this.#baseUrl = baseUrl.replace(/\/+$/, "");
    this.#fetch = fetchImpl;
  }

  register(name) {
    return this.#request("POST", "/api/users", { body: { name } });
  }

  createRoom(token) {
    return this.#request("POST", "/api/rooms", { token });
  }

  joinRoom(token, code) {
    return this.#request("POST", "/api/rooms/join", { token, body: { code } });
  }

  listRooms() {
    return this.#request("GET", "/api/rooms");
  }

  getRoom(roomId) {
    return this.#request("GET", `/api/rooms/${encodeURIComponent(roomId)}`);
  }

  makeMove(token, roomId, from, to, promotion) {
    const body = promotion ? { from, to, promotion } : { from, to };
    return this.#request("POST", `/api/rooms/${encodeURIComponent(roomId)}/moves`, { token, body });
  }

  history(roomId) {
    return this.#request("GET", `/api/rooms/${encodeURIComponent(roomId)}/moves`);
  }

  async #request(method, path, { token, body } = {}) {
    const headers = {};
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (token) headers.Authorization = `Bearer ${token}`;
    let response;
    try {
      response = await this.#fetch(this.#baseUrl + path, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch (cause) {
      throw new GameServiceError("unreachable", "Cannot reach the backend. Is it running?", 0);
    }
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new GameServiceError(data.error || "error", data.message || `HTTP ${response.status}`, response.status);
    return data;
  }
}
