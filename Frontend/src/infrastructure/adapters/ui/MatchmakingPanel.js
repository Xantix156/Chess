import { hasActiveMatch } from '../../../architecture/application/model/match.js';

export class MatchmakingPanel {
  constructor(view) {
    this.view = view;
    this.button = document.querySelector('#find-match');
    this.cancel = document.querySelector('#cancel-match-search');
    this.status = document.querySelector('#matchmaking-status');
  }

  show(message, searching = false, error = false) {
    this.status.hidden = false; this.status.textContent = message;
    this.status.className = `feedback ${error ? 'error' : 'info'}`;
    this.button.dataset.locked = String(searching);
    this.button.disabled = searching || hasActiveMatch(this.view) || this.view.busy || this.view.choosingPromotion;
    this.button.classList.toggle('searching', searching);
    document.querySelector('#find-match-label').textContent = searching ? 'Buscando rival…' : 'Buscar partida';
    this.cancel.hidden = !searching;
  }
}
