import { isGameFinished } from '../../../architecture/application/model/position.js';

export class GameHints {
  constructor(view) {
    this.view = view;
    this.destinations = [];
    this.request = 0;
  }

  clear() {
    this.request++;
    this.destinations = [];
    this.view.board.showDestinations([]);
  }

  async load() {
    const { game, selected: from } = this.view;
    const request = ++this.request;
    if (!game.id || this.view.reviewing || isGameFinished(game) || !game.position.board[from]?.startsWith(game.position.state.turn)) return;
    const result = await this.view.useCases.legalMoves(game.id, from);
    if (!this.isCurrent(request, game, from)) return;
    if (result.error) this.view.feedback(`No se pudieron cargar los destinos: ${result.error.message}`, 'error');
    else this.show(result.destinations);
  }

  isCurrent(request, game, from) {
    return request === this.request && game === this.view.game && from === this.view.selected && !this.view.busy && !this.view.reviewing;
  }

  show(destinations) {
    this.destinations = destinations;
    this.view.board.showDestinations(destinations);
  }
}
