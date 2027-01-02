import { GameReplay } from '../../../architecture/application/model/GameReplay.js';
import { isGameFinished } from '../../../architecture/application/model/position.js';
import { BoardView } from './BoardView.js';

const element = selector => document.querySelector(selector);

export class ArchivedGameDialog {
  constructor(games) {
    this.games = games; this.replay = new GameReplay(); this.version = 0;
    this.dialog = element('#archive-dialog');
    this.board = new BoardView(element('#archive-board'), () => {}, () => {}, () => {});
  }

  start() {
    element('#archive-close').addEventListener('click', () => this.dialog.close());
    this.dialog.addEventListener('close', () => { this.version++; });
    for (const [id, index] of [['archive-first', () => 0], ['archive-prev', () => this.replay.index - 1],
      ['archive-next', () => this.replay.index + 1], ['archive-last', () => this.replay.lastIndex]]) {
      element(`#${id}`).addEventListener('click', () => this.seek(index()));
    }
    element('#archive-move').addEventListener('change', event => this.seek(Number(event.target.value)));
  }

  async open(entry) {
    const version = ++this.version;
    this.entry = entry; this.setLoading(true); this.dialog.showModal();
    element('#archive-game-title').textContent = `${entry.white.name} · ${entry.black.name}`;
    element('#archive-game-result').textContent = entry.result;
    element('#archive-game-status').textContent = 'Cargando movimientos…';
    const [game, history] = await Promise.all([this.games.load(entry.gameId), this.games.history(entry.gameId)]);
    if (version !== this.version || !this.dialog.open) return;
    if (game.error || history.error) { this.failed(game.error?.message || history.error.message); return; }
    if (!isGameFinished(game.game)) { this.failed('La partida todavía está en curso.'); return; }
    try {
      this.replay.reset(game.game, history.history); this.replay.seek(0);
      this.events = history.history.events; this.options(); this.setLoading(false); this.render();
    } catch { this.failed('No se pudo reconstruir el historial de esta partida.'); }
  }

  options() {
    const select = element('#archive-move'); select.replaceChildren();
    ['Posición inicial', ...this.events.map((event, index) => this.moveLabel(event, index))].forEach((label, index) => {
      const option = document.createElement('option'); option.value = String(index); option.textContent = label; select.append(option);
    });
  }

  moveLabel(event, index) {
    const move = event.move;
    return `${index + 1}. ${move.from} → ${move.to}${move.promotion ? ` · ${move.promotion}` : ''}`;
  }

  seek(index) { if (this.replay.seek(index)) this.render(); }

  render() {
    this.board.render(this.replay.position.board, false, null);
    this.board.element.querySelectorAll('button').forEach(button => { button.disabled = true; });
    element('#archive-move').value = String(this.replay.index);
    element('#archive-step').textContent = `${this.replay.index} / ${this.replay.lastIndex}`;
    element('#archive-game-status').textContent = this.replay.index ? this.moveLabel(this.events[this.replay.index - 1], this.replay.index - 1) : 'Posición inicial';
    for (const id of ['archive-first', 'archive-prev']) element(`#${id}`).disabled = this.replay.index === 0;
    for (const id of ['archive-next', 'archive-last']) element(`#${id}`).disabled = this.replay.index === this.replay.lastIndex;
  }

  setLoading(value) { element('#archive-replay').hidden = value; this.dialog.setAttribute('aria-busy', String(value)); }
  failed(message) { this.dialog.setAttribute('aria-busy', 'false'); element('#archive-game-status').textContent = message; }
}
