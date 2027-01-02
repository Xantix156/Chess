import { initialPosition, isGameFinished } from '../../../architecture/application/model/position.js';
import { GameReplay } from '../../../architecture/application/model/GameReplay.js';
import { GameHistoryView } from './GameHistoryView.js';
import { BoardView } from './BoardView.js';
import { PromotionMenu } from './PromotionMenu.js';
import { GameControls } from './GameControls.js';
import { GameHints } from './GameHints.js';
import { GameInteraction } from './GameInteraction.js';
import { GamePanel } from './GamePanel.js';

export class GameView {
  constructor(useCases) {
    this.useCases = useCases;
    this.game = { id: null, position: initialPosition() };
    this.flipped = false;
    this.selected = null;
    this.busy = false;
    this.choosingPromotion = false;
    this.replay = new GameReplay();
    this.connectViews();
  }

  connectViews() {
    this.panel = new GamePanel(this);
    this.controls = new GameControls(this);
    this.hints = new GameHints(this);
    this.interaction = new GameInteraction(this);
    this.historyView = new GameHistoryView(this);
    this.promotionMenu = new PromotionMenu(document.querySelector('#promotion-dialog'));
    this.board = new BoardView(document.querySelector('#chessboard'),
      square => this.select(square), (from, to) => this.drop(from, to), from => this.beginDrag(from));
  }

  start() {
    this.controls.bind();
    this.render();
    this.ready = this.controls.loadSharedGame() || Promise.resolve();
  }

  get destinations() { return this.hints.destinations; }
  get reviewing() { return this.replay?.reviewing ?? false; }
  get displayGame() { return this.reviewing ? { ...this.game, position: this.replay.position, outcome: null } : this.game; }
  reviewHistory(direction) { this.historyView.step(direction); }
  select(square) { return this.interaction.select(square); }
  drop(from, to) { return this.interaction.drop(from, to); }
  beginDrag(from) { this.interaction.beginDrag(from); }
  clearHints() { this.hints.clear(); }
  loadHints() { return this.hints.load(); }
  render() { this.panel.render(); }
  setControls() { this.panel.setControls(); }
  feedback(message, kind) { this.panel.feedback(message, kind); }

  load(id) {
    return this.run(() => this.useCases.load(id), 'Partida cargada desde el servidor.');
  }

  async run(operation, successMessage) {
    if (this.busy || this.choosingPromotion) return;
    this.beginOperation();
    try {
      await this.acceptResult(await operation(), successMessage);
    } catch {
      this.feedback('No se pudo mostrar la partida. Inténtalo de nuevo.', 'error');
    } finally {
      this.endOperation();
    }
  }

  beginOperation() {
    this.clearHints();
    this.busy = true;
    this.setControls();
    this.feedback('Conectando con tu partida…', 'info');
  }

  endOperation() {
    this.busy = false;
    this.setControls();
    if (this.selected) this.loadHints();
  }

  async acceptResult(result, successMessage) {
    if (result.error) this.feedback(result.error.message, 'error');
    else {
      const historyError = await this.showGame(result.game);
      this.feedback(historyError ? `${successMessage} No se pudo cargar el historial. Pulsa Recargar.` : successMessage,
        historyError ? 'error' : 'success');
    }
  }

  async showGame(game) {
    this.game = game;
    this.selected = null;
    this.controls.sync(game);
    const historyError = await this.historyView.load(game);
    this.render();
    if (isGameFinished(game)) document.querySelector('#game-notice').scrollIntoView({ block: 'nearest', behavior: 'instant' });
    await this.onGameChanged?.(game);
    return historyError;
  }
}
