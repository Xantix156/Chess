import { isGameFinished } from '../../../architecture/application/model/position.js';

const element = selector => document.querySelector(selector);
const messages = { RESIGN: 'Te has rendido.', OFFER_DRAW: 'Oferta de tablas enviada.', ACCEPT_DRAW: 'Tablas aceptadas.', DECLINE_DRAW: 'Oferta de tablas rechazada.' };

export class MatchActions {
  constructor(matches, view) { Object.assign(this, { matches, view }); }

  start() {
    element('#resign-game').addEventListener('click', () => this.confirmResignation());
    for (const [id, action] of [['offer-draw', 'OFFER_DRAW'], ['accept-draw', 'ACCEPT_DRAW'], ['decline-draw', 'DECLINE_DRAW']]) {
      element(`#${id}`).addEventListener('click', () => this.apply(action));
    }
    element('#resign-dialog').addEventListener('close', () => {
      if (element('#resign-dialog').returnValue === 'resign') this.apply('RESIGN');
    });
  }

  participant() {
    return this.view.playerId && ['White', 'Black'].includes(this.view.playingColor)
      && this.view.match?.gameId === this.view.game.id && !isGameFinished(this.view.game);
  }

  canAct() { return this.participant() && !this.view.busy && !this.view.choosingPromotion && !this.view.reviewing; }

  confirmResignation() {
    if (!this.canAct()) return;
    const dialog = element('#resign-dialog');
    dialog.returnValue = 'cancel'; dialog.showModal();
  }

  render() {
    const active = this.participant(), available = this.canAct(), offer = this.view.game.drawOffer;
    const own = offer === this.view.playingColor;
    element('#match-actions').hidden = !active;
    element('#resign-game').disabled = !available;
    element('#offer-draw').disabled = !available || Boolean(offer);
    element('#draw-offer').hidden = !active || !offer;
    element('#draw-offer-text').textContent = own ? 'Has ofrecido tablas. Esperando al rival…' : 'Tu rival ofrece tablas.';
    element('#draw-response').hidden = own || !offer;
    for (const id of ['accept-draw', 'decline-draw']) element(`#${id}`).disabled = !available || own || !offer;
    if (!active && element('#resign-dialog').open) element('#resign-dialog').close('cancel');
  }

  async apply(action) {
    if (!this.canAct()) return;
    await this.view.run(async () => {
      const result = await this.matches.action(this.view.match.id, this.view.playerId, action);
      const loaded = await this.view.useCases.load(this.view.game.id);
      if (result.error) {
        if (!loaded.error) await this.view.showGame(loaded.game);
        return { error: result.error };
      }
      return loaded;
    }, messages[action]);
  }
}
