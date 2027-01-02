import { isGameFinished } from '../../../architecture/application/model/position.js';

export class MatchedGameSync {
  constructor(view) { this.view = view; }
  start() { this.stop(); this.timer = setInterval(() => { this.task = this.refresh(); }, 1500); }
  stop() { clearInterval(this.timer); this.version = (this.version || 0) + 1; return this.task; }

  async refresh() {
    const view = this.view, current = view.game;
    if (isGameFinished(current)) {
      await view.onGameChanged?.(current);
      if (!view.ratingPending) this.stop();
      return;
    }
    if (this.pending || view.busy || view.choosingPromotion || view.reviewing || document.hidden || !current.id) return;
    this.pending = true;
    const version = this.version;
    try {
      const result = await view.useCases.load(current.id);
      if (version !== this.version || result.error || view.game !== current || view.busy || view.choosingPromotion || view.reviewing) return;
      if (JSON.stringify([result.game.position, result.game.outcome, result.game.drawOffer]) === JSON.stringify([current.position, current.outcome, current.drawOffer])) return;
      const samePosition = JSON.stringify(result.game.position) === JSON.stringify(current.position);
      if (view.selected && !isGameFinished(result.game)) {
        if (samePosition) { view.game = result.game; view.render(); }
        return;
      }
      view.busy = true; view.setControls();
      try {
        await view.showGame(result.game);
        view.feedback(isGameFinished(result.game) ? 'La partida ha terminado.'
          : result.game.position.state.turn === view.playingColor ? 'Tu rival ha movido. Es tu turno.' : 'Posición actualizada.', 'info');
      } finally { view.busy = false; view.setControls(); }
    } finally { this.pending = false; }
  }
}
