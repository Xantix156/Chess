import { isGameFinished } from '../../../architecture/application/model/position.js';
import { describeOutcome } from './GameOutcomeView.js';
import { pieceName } from './BoardView.js';
import { hasActiveMatch } from '../../../architecture/application/model/match.js';

const element = selector => document.querySelector(selector);
const text = (selector, value) => { element(selector).textContent = value; };

export class GamePanel {
  constructor(view) { this.view = view; }

  render() {
    const outcome = describeOutcome(this.view.displayGame);
    this.renderBoard(outcome);
    this.renderNotice(outcome);
    this.renderSelection(outcome);
    this.renderSession(outcome);
    this.renderPlayers(outcome);
    this.renderState(outcome);
    this.view.historyView.render();
    this.setControls();
  }

  renderBoard(outcome) {
    const { flipped, selected, destinations, board, reviewing } = this.view;
    const game = this.view.displayGame;
    const ownTurn = !this.view.playingColor || game.position.state.turn === this.view.playingColor;
    board.render(game.position.board, flipped, selected, game.id && !outcome.finished && !reviewing && ownTurn ? game.position.state.turn : null,
      destinations, game.outcome?.checkedKing);
    board.element.classList.toggle('finished', outcome.finished);
    board.element.classList.toggle('reviewing', reviewing);
  }

  renderNotice(outcome) {
    element('#game-notice').hidden = !outcome.visible;
    if (!outcome.visible) return;
    element('#game-notice').className = `game-notice ${outcome.tone}`;
    for (const field of ['icon', 'label', 'title', 'description']) text(`#notice-${field}`, outcome[field]);
  }

  renderSelection(outcome) {
    const { selected, displayGame: game, reviewing } = this.view;
    if (reviewing) {
      text('#selection-text', 'Posición anterior. Vuelve al último movimiento para seguir jugando.');
      return;
    }
    const selection = selected ? `${selected} · ${pieceName(game.position.board[selected])}`
      : 'Arrastra una pieza o selecciona origen y destino.';
    text('#selection-text', outcome.finished ? 'Partida terminada. Puedes recorrer sus movimientos con las flechas.' : selection);
  }

  renderSession(outcome) {
    const { id } = this.view.game;
    text('#board-title', this.view.reviewing ? 'Revisando partida' : id ? 'Partida en curso' : 'Posición inicial');
    text('#session-badge', this.view.reviewing ? 'REVISIÓN' : outcome.finished ? 'PARTIDA TERMINADA' : id ? 'PARTIDA ACTIVA' : 'VISTA PREVIA');
    element('#active-game').hidden = !id;
  }

  renderPlayers(outcome) {
    this.renderPlayer('top', this.view.flipped ? 'White' : 'Black', outcome);
    this.renderPlayer('bottom', this.view.flipped ? 'Black' : 'White', outcome);
  }

  renderPlayer(side, color, outcome) {
    const { board, state } = this.view.displayGame.position;
    const profile = this.view.participants?.[color];
    text(`#${side}-color`, profile?.name ?? (color === 'White' ? 'Blancas' : 'Negras'));
    element(`#${side}-color`).title = profile?.name ?? '';
    element(`#${side}-elo`).hidden = !profile;
    text(`#${side}-elo`, profile ? `${profile.elo} elo` : '');
    text(`#${side}-count`, `${Object.values(board).filter(piece => piece.startsWith(color)).length} piezas`);
    element(`#${side}-turn`).hidden = outcome.finished || state.turn !== color;
    const token = element(`#${side}-color`).closest('.player-strip').querySelector('.player-token');
    token.className = `player-token ${color === 'White' ? 'light-token' : 'dark-token'}`;
  }

  renderState(outcome) {
    const { board, state } = this.view.displayGame.position;
    text('#state-turn', state.turn === 'White' ? 'Blancas ○' : 'Negras ●');
    text('#state-turn-label', this.view.reviewing ? 'TURNO' : outcome.finished ? 'TURNO AL FINAL' : 'TURNO ACTUAL');
    text('#state-move', String(state.fullmoveNumber).padStart(2, '0'));
    text('#state-pieces', `${Object.keys(board).length} / 32`);
  }

  setControls() {
    const locked = this.view.busy || this.view.choosingPromotion;
    if (locked) this.view.board.cancelDrag();
    document.querySelectorAll('#workspace button').forEach(button => this.setButton(button, locked));
    document.querySelectorAll('#workspace input, #workspace textarea').forEach(input => { if (!input.closest('#match-archive')) input.disabled = locked; });
    element('#workspace').setAttribute('aria-busy', String(this.view.busy));
    this.view.matchActions?.render();
  }

  setButton(button, locked) {
    if (button.closest('#match-archive')) return;
    if (button.closest('#promotion-dialog') || button.closest('.account-card')) return;
    if (button.hasAttribute('data-matchmaking')) {
      button.disabled = locked || button.dataset.locked === 'true' || (button.id === 'find-match' && hasActiveMatch(this.view)); return;
    }
    if (button.hasAttribute('data-history-step')) {
      button.disabled = locked || !this.view.replay.canStep(Number(button.dataset.historyStep));
    } else {
      button.disabled = locked || ((this.view.reviewing || isGameFinished(this.view.game)) && button.classList.contains('square'))
        || (button.hasAttribute('data-needs-game') && !this.view.game.id);
    }
  }

  feedback(message, kind) {
    text('#feedback', message);
    element('#feedback').className = `feedback ${kind}`;
    element('#feedback').setAttribute('role', kind === 'error' ? 'alert' : 'status');
  }
}
