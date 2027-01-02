import { MatchmakingService } from '../../architecture/application/ports/MatchmakingService.js';

const messages = {
  PLAYER_NOT_FOUND: 'No se encontró tu perfil. Vuelve a iniciar sesión.',
  SERVICE_UNAVAILABLE: 'Comprueba que Game Service y Players Service estén en marcha.',
  SEARCH_CONFLICT: 'Esta búsqueda pertenece a otro jugador. Inicia una nueva búsqueda.',
  GAME_FINISHED: 'La partida ya ha terminado. Se actualizará el resultado.',
  NOT_PARTICIPANT: 'Solo los participantes pueden realizar esta acción.',
  DRAW_OFFER_PENDING: 'Ya hay una oferta de tablas pendiente.',
  NO_DRAW_OFFER: 'La oferta de tablas ya no está disponible.',
  OWN_DRAW_OFFER: 'Solo el rival puede responder a tu oferta de tablas.',
  INVALID_FILTER: 'Revisa el nombre y la fecha de búsqueda.',
};

export class HttpMatchmakingService extends MatchmakingService {
  constructor(baseUrl = matchmakingUrl(), fetcher = globalThis.fetch.bind(globalThis)) {
    super(); this.baseUrl = baseUrl.replace(/\/$/, ''); this.fetcher = fetcher;
  }

  async search(playerId, requestId) {
    const data = await this.request('/matchmaking/search', 'POST', { playerId, requestId });
    if (!['WAITING', 'MATCHED'].includes(data?.status) || typeof data.requestId !== 'string') throw this.error('INVALID_RESPONSE');
    if (data.status === 'MATCHED') this.match(data.match);
    return data;
  }

  async cancel(requestId) {
    const match = await this.request(`/matchmaking/${encodeURIComponent(requestId)}`, 'DELETE', undefined, true);
    return match ? { status: 'MATCHED', match: this.match(match) } : null;
  }

  async get(id) { return this.match(await this.request(`/matches/${encodeURIComponent(id)}`)); }
  action(id, playerId, action) { return this.request(`/matches/${encodeURIComponent(id)}/actions`, 'POST', { playerId, action }); }

  async participants(id) {
    const data = await this.request(`/matches/${encodeURIComponent(id)}/players`);
    for (const player of [data.white, data.black]) {
      if (!player?.id || typeof player.name !== 'string' || !Number.isInteger(player.elo) || player.elo < 0) throw this.error('INVALID_RESPONSE');
    }
    return data;
  }

  async complete(id) {
    const data = await this.request(`/matches/${encodeURIComponent(id)}/result`, 'POST');
    if (typeof data.finished !== 'boolean') throw this.error('INVALID_RESPONSE');
    return data;
  }

  match(data) {
    if (!data?.id || !data.gameId || !data.players?.whitePlayerId || !data.players?.blackPlayerId) throw this.error('INVALID_RESPONSE');
    return data;
  }

  async request(path, method = 'GET', body, keepalive = false) {
    let response;
    try {
      response = await this.fetcher(this.baseUrl + path, { method, cache: 'no-store', credentials: 'omit', keepalive,
        headers: { Accept: 'application/json', ...(body ? { 'Content-Type': 'application/json' } : {}) },
        ...(body ? { body: JSON.stringify(body) } : {}), signal: AbortSignal.timeout(10000) });
    } catch { throw this.error('CONNECTION_ERROR'); }
    if (response.status === 204) return null;
    const data = await response.json().catch(() => null);
    if (!response.ok) throw this.error(data?.error || 'HTTP_ERROR');
    if (!data) throw this.error('INVALID_RESPONSE');
    return data;
  }

  error(code) { return Object.assign(new Error(messages[code] || 'No se pudo conectar con Matches Service. Inténtalo de nuevo.'), { code }); }
}

export function matchmakingUrl(pageUrl = globalThis.location?.href || 'http://127.0.0.1:7070/',
  configured = globalThis.document?.querySelector('meta[name="matches-service-url"]')?.content) {
  if (configured?.trim()) return new URL(configured, pageUrl).toString();
  const url = new URL('/api', pageUrl); url.port = '7072'; return url.toString();
}
