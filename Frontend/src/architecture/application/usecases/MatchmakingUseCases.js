export class MatchmakingUseCases {
  constructor(service) { this.service = service; }

  search(playerId, requestId) {
    if (!playerId || !requestId) return Promise.resolve({ search: null, error: { message: 'Inicia sesión para buscar partida.' } });
    return this.execute(() => this.service.search(playerId, requestId));
  }

  cancel(requestId) { return this.execute(() => this.service.cancel(requestId)); }
  load(matchId) { return this.execute(async () => ({ status: 'MATCHED', match: await this.service.get(matchId) })); }
  participants(matchId) { return this.execute(() => this.service.participants(matchId), 'players'); }
  complete(matchId) { return this.execute(() => this.service.complete(matchId), 'completion'); }
  action(matchId, playerId, action) { return this.execute(() => this.service.action(matchId, playerId, action), 'action'); }

  async execute(operation, field = 'search') {
    try { return { [field]: await operation(), error: null }; }
    catch (error) { return { [field]: null, error: { message: error.message, code: error.code } }; }
  }
}
