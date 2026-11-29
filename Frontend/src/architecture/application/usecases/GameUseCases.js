export class GameUseCases {
  constructor(service) { this.service = service; }

  async create(fen) {
    if (!fen?.trim()) return this.failure('Introduce una posición FEN.');
    return this.execute(async () => {
      const created = await this.service.create(fen.trim());
      return this.service.get(created.id);
    });
  }

  async load(id) {
    if (!id?.trim()) return this.failure('Introduce el ID de la partida.');
    return this.execute(() => this.service.get(id.trim()));
  }

  async update(id, fen) {
    if (!id?.trim()) return this.failure('Primero crea o abre una partida.');
    if (!fen?.trim()) return this.failure('Introduce una posición FEN.');
    return this.execute(() => this.service.update(id.trim(), fen.trim()));
  }

  async execute(operation) {
    try { return { game: await operation(), error: null }; }
    catch (error) { return { game: null, error: { code: error.code || 'UNKNOWN_ERROR', message: error.message } }; }
  }

  failure(message) { return { game: null, error: { code: 'INVALID_INPUT', message } }; }
}
