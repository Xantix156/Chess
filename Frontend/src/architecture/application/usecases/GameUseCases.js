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

  async move(id, from, to, promotion) {
    if (!id?.trim()) return this.failure('Primero crea o abre una partida.');
    if (!/^[a-h][1-8]$/.test(from || '') || !/^[a-h][1-8]$/.test(to || '') || from === to) {
      return this.failure('Selecciona una casilla de origen y otra de destino.');
    }
    if (promotion !== undefined && !['Queen', 'Rook', 'Bishop', 'Knight'].includes(promotion)) {
      return this.failure('Elige dama, torre, alfil o caballo para promocionar.');
    }
    return this.execute(() => this.service.move(id.trim(), from, to, promotion));
  }

  async execute(operation) {
    try { return { game: await operation(), error: null }; }
    catch (error) { return { game: null, error: { code: error.code || 'UNKNOWN_ERROR', message: error.message } }; }
  }

  async history(id) {
    if (!id?.trim()) return { history: null, error: { code: 'INVALID_INPUT', message: 'Primero crea una partida.' } };
    try { return { history: await this.service.history(id.trim()), error: null }; }
    catch (error) { return { history: null, error: { code: error.code || 'UNKNOWN_ERROR', message: error.message } }; }
  }

  async legalMoves(id, from) {
    if (!id?.trim() || !/^[a-h][1-8]$/.test(from || '')) {
      return { destinations: [], error: { code: 'INVALID_INPUT', message: 'Selecciona una pieza de una partida.' } };
    }
    try { return { destinations: await this.service.legalMoves(id.trim(), from), error: null }; }
    catch (error) {
      return { destinations: [], error: { code: error.code || 'UNKNOWN_ERROR', message: error.message } };
    }
  }

  failure(message) { return { game: null, error: { code: 'INVALID_INPUT', message } }; }
}
