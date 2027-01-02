export class MatchmakingService {
  async search(playerId, requestId) { throw new Error('Implement search(playerId, requestId)'); }
  async cancel(requestId) { throw new Error('Implement cancel(requestId)'); }
  async get(matchId) { throw new Error('Implement get(matchId)'); }
  async participants(matchId) { throw new Error('Implement participants(matchId)'); }
  async complete(matchId) { throw new Error('Implement complete(matchId)'); }
  async action(matchId, playerId, action) { throw new Error('Implement action(matchId, playerId, action)'); }
}
