import { initialPosition, INITIAL_FEN, EXAMPLE_FEN, positionToFen, isGameFinished } from '../../../architecture/application/model/position.js';
import { BoardView, pieceName } from './BoardView.js';
import { PromotionMenu } from './PromotionMenu.js';
import { describeOutcome } from './GameOutcomeView.js';
import { selectSquare } from '../../../architecture/application/usecases/selectSquare.js';

export class GameView {
  constructor(useCases) {
    this.useCases = useCases;
    this.game = { id: null, position: initialPosition() };
    this.flipped = false;
    this.selected = null;
    this.busy = false;
    this.choosingPromotion = false;
    this.destinations = [];
    this.hintRequest = 0;
    this.promotionMenu = new PromotionMenu(document.querySelector('#promotion-dialog'));
    this.board = new BoardView(document.querySelector('#chessboard'),
      square => this.select(square), (from, to) => this.drop(from, to), from => this.beginDrag(from));
  }

  start() {
    document.querySelector('#fen-input').value = INITIAL_FEN;
    document.querySelector('#create-game').addEventListener('click', () =>
      this.run(() => this.useCases.create(this.fen()), 'Partida creada. Su ID ya está disponible.'));
    document.querySelector('#load-form').addEventListener('submit', event => {
      event.preventDefault();
      this.load(document.querySelector('#game-id').value);
    });
    document.querySelector('#update-form').addEventListener('submit', event => {
      event.preventDefault();
      this.run(() => this.useCases.update(this.game.id, this.fen()), 'Posición guardada en la partida.');
    });
    document.querySelector('#flip-board').addEventListener('click', () => { this.flipped = !this.flipped; this.render(); });
    document.querySelector('#initial-preset').addEventListener('click', () => this.preset(INITIAL_FEN));
    document.querySelector('#example-preset').addEventListener('click', () => this.preset(EXAMPLE_FEN));
    document.querySelector('#refresh-game').addEventListener('click', () => this.load(this.game.id));
    document.querySelector('#copy-link').addEventListener('click', async () => {
      try { await navigator.clipboard.writeText(location.href); this.feedback('Enlace copiado.', 'success'); }
      catch { this.feedback('Puedes copiar el enlace desde la barra de direcciones.', 'info'); }
    });
    this.render();
    const id = new URL(location.href).searchParams.get('game');
    if (id) { document.querySelector('#game-id').value = id; this.load(id); }
  }

  async select(square) {
    if (this.busy || this.choosingPromotion) return;
    const action = selectSquare(this.game, this.selected, square);
    this.clearHints();
    this.selected = action.selected;
    this.render();
    if (action.move) {
      const { from, to } = action.move;
      let promotion;
      const piece = this.game.position.board[from];
      if ((piece === 'WhitePawn' && to.endsWith('8')) || (piece === 'BlackPawn' && to.endsWith('1'))) {
        promotion = await this.choosePromotion(to, piece.startsWith('White') ? 'White' : 'Black');
        if (!promotion) {
          this.feedback('Promoción cancelada. Elige otro destino.', 'info');
          this.loadHints();
          return;
        }
      }
      await this.run(() => this.useCases.move(this.game.id, from, to, promotion), `Movimiento ${from} → ${to} guardado.`);
    } else {
      this.feedback(action.message, 'info');
      this.loadHints();
    }
    document.querySelector(`[data-square="${square}"]`)?.focus({ preventScroll: true });
  }

  fen() { return document.querySelector('#fen-input').value; }

  async choosePromotion(to, color) {
    this.choosingPromotion = true;
    this.setControls();
    try {
      return await this.promotionMenu.choose(document.querySelector(`[data-square="${to}"]`), color);
    } finally {
      this.choosingPromotion = false;
      this.setControls();
    }
  }

  clearHints() {
    this.hintRequest++;
    this.destinations = [];
    this.board.showDestinations([]);
  }

  async loadHints() {
    const game = this.game;
    const from = this.selected;
    const request = ++this.hintRequest;
    if (!game.id || isGameFinished(game) || !game.position.board[from]?.startsWith(game.position.state.turn)) return;
    const result = await this.useCases.legalMoves(game.id, from);
    if (request !== this.hintRequest || game !== this.game || from !== this.selected || this.busy) return;
    if (result.error) {
      this.feedback(`No se pudieron cargar los destinos: ${result.error.message}`, 'error');
      return;
    }
    this.destinations = result.destinations;
    this.board.showDestinations(this.destinations);
  }

  beginDrag(from) {
    if (this.busy || this.choosingPromotion || isGameFinished(this.game)) return;
    this.clearHints();
    this.selected = from;
    this.board.showSelection(from);
    document.querySelector('#selection-text').textContent = `${from} · ${pieceName(this.game.position.board[from])}`;
    this.loadHints();
  }

  async drop(from, to) {
    if (this.busy || isGameFinished(this.game) || !this.game.id || !this.game.position.board[from]?.startsWith(this.game.position.state.turn)) return;
    this.selected = from;
    await this.select(to);
  }

  load(id) { return this.run(() => this.useCases.load(id), 'Partida cargada desde el servidor.'); }

  preset(fen) {
    document.querySelector('#fen-input').value = fen;
    this.feedback('Posición preparada en el editor. Crea una partida o guarda los cambios para aplicarla.', 'info');
  }

  async run(operation, successMessage) {
    if (this.busy || this.choosingPromotion) return;
    this.clearHints();
    this.busy = true;
    this.setControls();
    this.feedback('Conectando con tu partida…', 'info');
    try {
      const result = await operation();
      if (result.error) { this.feedback(result.error.message, 'error'); return; }
      this.game = result.game;
      this.selected = null;
      document.querySelector('#fen-input').value = positionToFen(this.game.position);
      document.querySelector('#game-id').value = this.game.id;
      const url = new URL(location.href);
      url.searchParams.set('game', this.game.id);
      history.replaceState(null, '', url);
      this.render();
      if (isGameFinished(this.game)) document.querySelector('#game-notice').scrollIntoView({ block: 'nearest', behavior: 'instant' });
      this.feedback(successMessage, 'success');
    } catch {
      this.feedback('No se pudo mostrar la partida. Inténtalo de nuevo.', 'error');
    } finally {
      this.busy = false;
      this.setControls();
      if (this.selected) this.loadHints();
    }
  }

  feedback(message, kind) {
    const element = document.querySelector('#feedback');
    element.textContent = message;
    element.className = `feedback ${kind}`;
    element.setAttribute('role', kind === 'error' ? 'alert' : 'status');
  }

  setControls() {
    const locked = this.busy || this.choosingPromotion;
    const finished = isGameFinished(this.game);
    if (locked) this.board.cancelDrag();
    document.querySelectorAll('button').forEach(button => {
      if (button.closest('#promotion-dialog')) return;
      button.disabled = locked || (finished && button.classList.contains('square'))
        || (button.hasAttribute('data-needs-game') && !this.game.id);
    });
    document.querySelectorAll('input, textarea').forEach(input => { input.disabled = locked; });
    document.querySelector('#workspace').setAttribute('aria-busy', String(this.busy));
  }

  render() {
    const { board, state } = this.game.position;
    const outcome = describeOutcome(this.game);
    this.board.render(board, this.flipped, this.selected, this.game.id && !outcome.finished ? state.turn : null,
      this.destinations, this.game.outcome?.checkedKing);
    this.board.element.classList.toggle('finished', outcome.finished);
    const notice = document.querySelector('#game-notice');
    notice.hidden = !outcome.visible;
    if (outcome.visible) {
      notice.className = `game-notice ${outcome.tone}`;
      document.querySelector('#notice-icon').textContent = outcome.icon;
      document.querySelector('#notice-label').textContent = outcome.label;
      document.querySelector('#notice-title').textContent = outcome.title;
      document.querySelector('#notice-description').textContent = outcome.description;
    }
    document.querySelector('#selection-text').textContent = outcome.finished ? 'Partida terminada. Puedes consultar el tablero o cargar otra posición.' : this.selected
      ? `${this.selected} · ${pieceName(board[this.selected])}` : 'Arrastra una pieza o selecciona origen y destino.';
    document.querySelector('#board-title').textContent = this.game.id ? 'Partida cargada' : 'Posición inicial';
    document.querySelector('#session-badge').textContent = outcome.finished ? 'PARTIDA TERMINADA' : this.game.id ? 'GUARDADA EN MEMORIA' : 'VISTA PREVIA';
    document.querySelector('#active-game').hidden = !this.game.id;
    document.querySelector('#current-id').textContent = this.game.id || '';
    for (const [side, color] of [['top', this.flipped ? 'White' : 'Black'], ['bottom', this.flipped ? 'Black' : 'White']]) {
      document.querySelector(`#${side}-color`).textContent = color === 'White' ? 'Blancas' : 'Negras';
      document.querySelector(`#${side}-count`).textContent = `${Object.values(board).filter(piece => piece.startsWith(color)).length} piezas`;
      document.querySelector(`#${side}-turn`).hidden = outcome.finished || state.turn !== color;
      const token = document.querySelector(`#${side}-color`).closest('.player-strip').querySelector('.player-token');
      token.className = `player-token ${color === 'White' ? 'light-token' : 'dark-token'}`;
    }
    document.querySelector('#state-turn').textContent = state.turn === 'White' ? 'Blancas ○' : 'Negras ●';
    document.querySelector('#state-turn-label').textContent = outcome.finished ? 'TURNO AL FINAL' : 'TURNO ACTUAL';
    document.querySelector('#state-move').textContent = String(state.fullmoveNumber).padStart(2, '0');
    document.querySelector('#state-pieces').textContent = `${Object.keys(board).length} / 32`;
    this.setControls();
  }
}
