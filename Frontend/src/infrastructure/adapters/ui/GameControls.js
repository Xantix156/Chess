import { INITIAL_FEN } from '../../../architecture/application/model/position.js';

const element = selector => document.querySelector(selector);
const on = (selector, action) => element(selector).addEventListener('click', action);

export class GameControls {
  constructor(view) { this.view = view; }

  bind() {
    on('#create-game', () => this.view.run(() => this.view.useCases.create(INITIAL_FEN), 'Partida creada. Juegan las blancas.'));
    on('#flip-board', () => { this.view.flipped = !this.view.flipped; this.view.render(); });
    on('#refresh-game', () => this.view.load(this.view.game.id));
    on('#copy-link', () => this.copyLink());
    on('#previous-move', () => this.view.reviewHistory(-1));
    on('#next-move', () => this.view.reviewHistory(1));
  }

  async copyLink() {
    try {
      await navigator.clipboard.writeText(location.href);
      this.view.feedback('Enlace copiado.', 'success');
    } catch {
      this.view.feedback('Puedes copiar el enlace desde la barra de direcciones.', 'info');
    }
  }

  loadSharedGame() {
    const id = new URL(location.href).searchParams.get('game');
    if (id) this.view.load(id);
  }

  sync(game) {
    const url = new URL(location.href);
    url.searchParams.set('game', game.id);
    history.replaceState(null, '', url);
  }
}
