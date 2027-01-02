import { isGameFinished } from '../../../architecture/application/model/position.js';

export class MatchSession {
  constructor(matches, view, panel, onPlayers = () => {}) { Object.assign(this, { matches, view, panel, onPlayers }); }

  async open(match) {
    this.matchId = match.id;
    this.view.match = match; this.view.participants = null; this.view.ratingPending = false; this.completed = false;
    await this.loadPlayers(match.id);
  }

  async loadPlayers(id) {
    const result = await this.matches.participants(id);
    if (this.view.match?.id !== id) return false;
    if (result.error) { this.panel.show('No se pudieron cargar los jugadores. Pulsa Recargar para reintentarlo.', false, true); return false; }
    this.view.participants = { White: result.players.white, Black: result.players.black };
    this.onPlayers(result.players);
    this.view.render();
    return true;
  }

  async changed(game) {
    if (this.matchId !== this.view.match?.id || game.id !== this.view.match?.gameId) return;
    if (!this.view.participants) await this.loadPlayers(this.matchId);
    if (!isGameFinished(game) || this.completed) return;
    if (this.finishing) return this.finishing;
    this.view.ratingPending = true; this.view.setControls();
    this.finishing = this.finish(this.view.match.id);
    try { await this.finishing; } finally { this.finishing = null; this.view.setControls(); }
  }

  async finish(id) {
    const result = await this.matches.complete(id);
    if (this.view.match?.id !== id) return;
    if (result.error || !result.completion.finished) {
      this.panel.show('Partida terminada. No se pudo actualizar el elo; se reintentará automáticamente.', false, true); return;
    }
    if (!await this.loadPlayers(id)) return;
    this.completed = true; this.view.ratingPending = false;
    this.panel.show(result.completion.rating ? 'Partida terminada. Elo actualizado.' : 'Tablas. El elo no cambia.');
    this.view.render();
  }
}
