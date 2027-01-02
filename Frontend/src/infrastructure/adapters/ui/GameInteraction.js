import { isGameFinished } from '../../../architecture/application/model/position.js';
import { selectSquare } from '../../../architecture/application/usecases/selectSquare.js';
import { pieceName } from './BoardView.js';

export class GameInteraction {
  constructor(view) { this.view = view; }

  async select(square) {
    const view = this.view;
    if (view.busy || view.choosingPromotion || view.reviewing) return;
    if (!this.ownTurn()) { view.feedback('Es el turno de tu rival.', 'info'); return; }
    const action = this.selection(square);
    if (action.move) await this.play(action.move);
    else {
      view.feedback(action.message, 'info');
      view.loadHints();
    }
    document.querySelector(`[data-square="${square}"]`)?.focus({ preventScroll: true });
  }

  selection(square) {
    const action = selectSquare(this.view.game, this.view.selected, square);
    this.view.clearHints();
    this.view.selected = action.selected;
    this.view.render();
    return action;
  }

  async play({ from, to }) {
    const piece = this.view.game.position.board[from];
    let promotion;
    if (this.promotes(piece, to)) {
      promotion = await this.choosePromotion(to, piece.startsWith('White') ? 'White' : 'Black');
      if (!promotion) {
        this.view.feedback('Promoción cancelada. Elige otro destino.', 'info');
        this.view.loadHints();
        return;
      }
    }
    await this.view.run(() => this.view.useCases.move(this.view.game.id, from, to, promotion),
      `Movimiento ${from} → ${to}.`);
  }

  promotes(piece, to) {
    return (piece === 'WhitePawn' && to.endsWith('8')) || (piece === 'BlackPawn' && to.endsWith('1'));
  }

  async choosePromotion(to, color) {
    this.view.choosingPromotion = true;
    this.view.setControls();
    try {
      return await this.view.promotionMenu.choose(document.querySelector(`[data-square="${to}"]`), color);
    } finally {
      this.view.choosingPromotion = false;
      this.view.setControls();
    }
  }

  beginDrag(from) {
    if (!this.ownTurn()) return;
    if (this.view.busy || this.view.choosingPromotion || this.view.reviewing || isGameFinished(this.view.game)) return;
    this.view.clearHints();
    this.view.selected = from;
    this.view.board.showSelection(from);
    document.querySelector('#selection-text').textContent = `${from} · ${pieceName(this.view.game.position.board[from])}`;
    this.view.loadHints();
  }

  async drop(from, to) {
    if (!this.ownTurn()) return;
    const { game, busy } = this.view;
    if (busy || this.view.reviewing || isGameFinished(game) || !game.id || !game.position.board[from]?.startsWith(game.position.state.turn)) return;
    this.view.selected = from;
    await this.view.select(to);
  }

  ownTurn() { return !this.view.playingColor || this.view.game.position.state.turn === this.view.playingColor; }
}
