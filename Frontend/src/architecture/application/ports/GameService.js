/** Puerto sustituible por un adaptador HTTP o un doble de prueba. */
export class GameService {
  async create(fen) { throw new Error('Implement create(fen)'); }
  async get(id) { throw new Error('Implement get(id)'); }
  async update(id, fen) { throw new Error('Implement update(id, fen)'); }
}
