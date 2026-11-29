import { initialPosition, INITIAL_FEN, EXAMPLE_FEN, positionToFen } from '../../../architecture/application/model/position.js';
import { BoardView, pieceName } from './BoardView.js';

export class GameView {
  constructor(useCases) {
    this.useCases = useCases;
    this.game = { id: null, position: initialPosition() };
    this.flipped = false;
    this.selected = null;
    this.busy = false;
    this.board = new BoardView(document.querySelector('#chessboard'), square => {
      this.selected = square;
      this.render();
      document.querySelector(`[data-square="${square}"]`)?.focus({ preventScroll: true });
    });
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

  fen() { return document.querySelector('#fen-input').value; }
  load(id) { return this.run(() => this.useCases.load(id), 'Partida cargada desde el servidor.'); }

  preset(fen) {
    document.querySelector('#fen-input').value = fen;
    this.feedback('Posición preparada en el editor. Crea una partida o guarda los cambios para aplicarla.', 'info');
  }

  async run(operation, successMessage) {
    if (this.busy) return;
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
      this.feedback(successMessage, 'success');
    } catch {
      this.feedback('No se pudo mostrar la partida. Inténtalo de nuevo.', 'error');
    } finally { this.busy = false; this.setControls(); }
  }

  feedback(message, kind) {
    const element = document.querySelector('#feedback');
    element.textContent = message;
    element.className = `feedback ${kind}`;
    element.setAttribute('role', kind === 'error' ? 'alert' : 'status');
  }

  setControls() {
    document.querySelectorAll('button').forEach(button => {
      button.disabled = this.busy || (button.hasAttribute('data-needs-game') && !this.game.id);
    });
    document.querySelectorAll('input, textarea').forEach(input => { input.disabled = this.busy; });
    document.querySelector('#workspace').setAttribute('aria-busy', String(this.busy));
  }

  render() {
    const { board, state } = this.game.position;
    this.board.render(board, this.flipped, this.selected);
    document.querySelector('#selection-text').textContent = this.selected
      ? `${this.selected} · ${pieceName(board[this.selected])}` : 'Selecciona una casilla para inspeccionarla.';
    document.querySelector('#board-title').textContent = this.game.id ? 'Partida cargada' : 'Posición inicial';
    document.querySelector('#session-badge').textContent = this.game.id ? 'GUARDADA EN MEMORIA' : 'VISTA PREVIA';
    document.querySelector('#active-game').hidden = !this.game.id;
    document.querySelector('#current-id').textContent = this.game.id || '';
    for (const [side, color] of [['top', this.flipped ? 'White' : 'Black'], ['bottom', this.flipped ? 'Black' : 'White']]) {
      document.querySelector(`#${side}-color`).textContent = color === 'White' ? 'Blancas' : 'Negras';
      document.querySelector(`#${side}-count`).textContent = `${Object.values(board).filter(piece => piece.startsWith(color)).length} piezas`;
      document.querySelector(`#${side}-turn`).hidden = state.turn !== color;
      const token = document.querySelector(`#${side}-color`).closest('.player-strip').querySelector('.player-token');
      token.className = `player-token ${color === 'White' ? 'light-token' : 'dark-token'}`;
    }
    document.querySelector('#state-turn').textContent = state.turn === 'White' ? 'Blancas ○' : 'Negras ●';
    document.querySelector('#state-move').textContent = String(state.fullmoveNumber).padStart(2, '0');
    document.querySelector('#state-pieces').textContent = `${Object.keys(board).length} / 32`;
    this.setControls();
  }
}
