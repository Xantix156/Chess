/** Puerto sustituible por un adaptador HTTP o un doble de prueba. */
export class GameService {
  async create(fen) { throw new Error('Implement create(fen)'); }
  async get(id) { throw new Error('Implement get(id)'); }
  async update(id, fen) { throw new Error('Implement update(id, fen)'); }
  async move(id, from, to, promotion) { throw new Error('Implement move(id, from, to, promotion)'); }
  async legalMoves(id, from) { throw new Error('Implement legalMoves(id, from)'); }
  async history(id) { throw new Error('Implement history(id)'); }
}
