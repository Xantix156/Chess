import { MatchSearchLoop } from '../../../architecture/application/usecases/MatchSearchLoop.js';
import { MatchmakingPanel } from './MatchmakingPanel.js';
import { MatchedGameSync } from './MatchedGameSync.js';
import { MatchSession } from './MatchSession.js';
import { MatchActions } from './MatchActions.js';
import { hasActiveMatch } from '../../../architecture/application/model/match.js';
import { isGameFinished } from '../../../architecture/application/model/position.js';

export class MatchmakingController {
  constructor(matches, accounts, dialog, view) {
    Object.assign(this, { matches, accounts, dialog, view });
    this.panel = new MatchmakingPanel(view); this.sync = new MatchedGameSync(view); this.identityVersion = 0;
    this.session = new MatchSession(matches, view, this.panel, players => this.updateAccount(players));
    view.matchActions = new MatchActions(matches, view);
    this.loop = new MatchSearchLoop(matches, {
      waiting: () => this.panel.show('Buscando un jugador disponible…', true),
      found: search => this.join(search.match),
      cancelled: () => this.panel.show('Búsqueda cancelada.'),
      error: message => this.panel.show(message, this.loop.active, true),
    });
  }

  start() {
    this.view.matchActions.start();
    this.panel.button.addEventListener('click', () => this.find());
    this.panel.cancel.addEventListener('click', () => this.loop.cancel());
    this.dialog.onLogin = account => this.connected(account);
    this.view.onGameChanged = game => this.session.changed(game);
    window.addEventListener('pagehide', () => { if (this.loop.active) this.matches.cancel(this.loop.requestId); this.sync.stop(); });
    const id = new URL(location.href).searchParams.get('match');
    if (id) this.restore(id);
  }

  async find() {
    if (hasActiveMatch(this.view) || this.loop.active || this.view.busy || this.view.choosingPromotion) return;
    if (!this.dialog.account) { this.pendingSearch = true; this.dialog.open('login'); return; }
    if (!this.playerId) {
      this.pendingSearch = true;
      if (!this.profileTask) this.connected(this.dialog.account);
      return;
    }
    if (this.dialog.dialog.open) this.dialog.dialog.close();
    await this.loop.start(this.playerId);
  }

  async connected(account) {
    const version = ++this.identityVersion;
    this.playerId = null;
    this.view.playerId = null;
    if (this.match) this.view.playingColor = 'Spectator';
    await this.loop.cancel();
    this.profileTask = this.accounts.profile(account.id);
    const result = await this.profileTask;
    if (version !== this.identityVersion) return;
    this.profileTask = null;
    if (result.error) { this.pendingSearch = false; this.panel.show(result.error.message, false, true); return; }
    this.playerId = result.player.id;
    this.dialog.showPlayer(result.player);
    if (this.match) { this.role(); this.view.render(); this.describeMatch(); }
    if (this.pendingSearch) { this.pendingSearch = false; await this.find(); }
  }

  async restore(id) {
    this.view.playingColor = 'Spectator';
    this.view.match = { id, gameId: null }; this.view.setControls();
    const result = await this.matches.load(id);
    if (result.error) { this.view.match = null; this.panel.show(result.error.message, false, true); return; }
    await this.join(result.search.match);
  }

  async join(match) {
    await this.sync.stop();
    this.match = match; this.role();
    this.view.match = match; this.view.setControls();
    await this.view.ready;
    await this.session.open(match);
    await this.view.run(() => this.view.useCases.load(match.gameId), 'Partida encontrada.');
    const url = new URL(location.href); url.searchParams.set('match', match.id); url.searchParams.set('game', match.gameId); history.replaceState(null, '', url);
    if (this.view.game.id !== match.gameId) { this.panel.show('Encuentro encontrado. Recarga la página para volver a abrir la partida.', false, true); return; }
    this.describeMatch();
    this.sync.start();
  }

  describeMatch() {
    if (this.view.game && isGameFinished(this.view.game)) return;
    const color = this.view.playingColor;
    this.panel.show(color === 'Spectator' ? 'Inicia sesión con un participante para jugar esta partida.'
      : `Rival encontrado. Juegas con ${color === 'White' ? 'blancas' : 'negras'}.`);
  }

  role() {
    this.view.playerId = this.playerId;
    this.view.playingColor = this.match.players.whitePlayerId === this.playerId ? 'White'
      : this.match.players.blackPlayerId === this.playerId ? 'Black' : 'Spectator';
    this.view.flipped = this.view.playingColor === 'Black';
  }

  updateAccount(players) {
    const player = [players.white, players.black].find(player => player.id === this.playerId);
    if (player) this.dialog.showPlayer(player);
  }
}
