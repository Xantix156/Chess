import { GameService } from '../../architecture/application/ports/GameService.js';
import { GameServiceError } from '../../architecture/application/model/position.js';

export class HttpGameService extends GameService {
  constructor(baseUrl = '/api', fetcher = globalThis.fetch.bind(globalThis)) {
    super(); this.baseUrl = baseUrl.replace(/\/$/, ''); this.fetcher = fetcher;
  }

  create(fen) { return this.request('/games', 'POST', { fen }); }
  get(id) { return this.request(`/games/${encodeURIComponent(id)}`); }
  history(id) { return this.request(`/games/${encodeURIComponent(id)}/history`); }
  update(id, fen) { return this.request(`/games/${encodeURIComponent(id)}`, 'PUT', { fen }); }
  move(id, from, to, promotion) {
    return this.request(`/games/${encodeURIComponent(id)}/moves`, 'POST', { from, to, ...(promotion ? { promotion } : {}) });
  }
  async legalMoves(id, from) {
    const result = await this.request(`/games/${encodeURIComponent(id)}/moves?from=${encodeURIComponent(from)}`);
    return result.destinations;
  }

  async request(path, method = 'GET', body) {
    let response;
    try {
      response = await this.fetcher(this.baseUrl + path, { method,
        headers: { Accept: 'application/json', ...(body ? { 'Content-Type': 'application/json' } : {}) },
        ...(body ? { body: JSON.stringify(body) } : {}), signal: AbortSignal.timeout(8000) });
    } catch {
      throw new GameServiceError('CONNECTION_ERROR', 'No se pudo conectar. Comprueba que Game Service está en marcha.');
    }
    let data;
    try { data = await response.json(); }
    catch { throw new GameServiceError('INVALID_RESPONSE', 'El servidor devolvió una respuesta que no se puede leer.'); }
    if (!response.ok) throw new GameServiceError(data.error || 'HTTP_ERROR', data.message || 'No se pudo completar la operación.');
    return data;
  }
}
