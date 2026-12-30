export class GameHistoryView {
  constructor(view) {
    this.view = view;
    this.error = null;
  }

  async load(game) {
    this.view.replay.reset(game);
    this.error = null;
    try {
      await this.read(game);
    } catch (error) {
      this.error = error.message;
    }
    return this.error;
  }

  async read(game) {
    const result = await this.view.useCases.history(game.id);
    if (game !== this.view.game) return;
    if (result.error) throw result.error;
    if (!result.history) throw new Error('El historial no está disponible.');
    this.view.replay.reset(game, result.history);
  }

  step(direction) {
    if (this.view.busy || this.view.choosingPromotion || !this.view.replay.canStep(direction)) return;
    this.view.clearHints();
    this.view.selected = null;
    this.view.replay.step(direction);
    this.view.render();
    this.view.feedback(this.view.reviewing ? 'Revisando una posición anterior de la partida.' : 'Has vuelto a la posición actual.', 'info');
  }

  render() {
    const { replay, reviewing } = this.view;
    document.querySelector('#history-position').textContent = `${replay.index} / ${replay.lastIndex}`;
    document.querySelector('#history-status').textContent = this.status(reviewing);
  }

  status(reviewing) {
    if (this.error) return 'No se pudo cargar el historial. Pulsa Recargar para reintentarlo.';
    if (!this.view.game.id) return 'Crea una partida para recorrer sus movimientos.';
    return reviewing ? 'Revisando la partida' : 'Posición actual';
  }
}
