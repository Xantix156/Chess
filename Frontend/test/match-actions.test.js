import test from 'node:test';
import assert from 'node:assert/strict';
import { MatchActions } from '../src/infrastructure/adapters/ui/MatchActions.js';
import { MatchedGameSync } from '../src/infrastructure/adapters/ui/MatchedGameSync.js';
import { describeOutcome } from '../src/infrastructure/adapters/ui/GameOutcomeView.js';
import { initialPosition, isGameFinished } from '../src/architecture/application/model/position.js';
import { HttpMatchmakingService } from '../src/infrastructure/adapters/HttpMatchmakingService.js';

const game = { id: 'g', position: initialPosition(), outcome: { status: 'IN_PROGRESS' }, drawOffer: null };
const participant = () => ({ game, match: { id: 'm', gameId: 'g' }, playerId: 'w', playingColor: 'White' });

test('resignations and agreed draws finish the game and have distinct notices', () => {
  for (const status of ['RESIGNED', 'DRAW_AGREED']) {
    const finished = { ...game, outcome: { status, winner: status === 'RESIGNED' ? 'Black' : null } };
    assert.equal(isGameFinished(finished), true);
    assert.equal(describeOutcome(finished).finished, true);
    assert.match(describeOutcome(finished).description, status === 'RESIGNED' ? /rendido/ : /aceptado/);
  }
});

test('a participant can respond only to the opponents offer and controls disappear after the game', t => {
  const nodes = new Map();
  const element = selector => { if (!nodes.has(selector)) nodes.set(selector, {}); return nodes.get(selector); };
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'document');
  Object.defineProperty(globalThis, 'document', { configurable: true, value: { querySelector: element } });
  t.after(() => previous ? Object.defineProperty(globalThis, 'document', previous) : delete globalThis.document);
  const view = participant(), actions = new MatchActions({}, view);
  view.game = { ...game, drawOffer: 'White' }; actions.render();
  assert.equal(element('#offer-draw').disabled, true);
  assert.equal(element('#draw-response').hidden, true);
  view.game = { ...game, drawOffer: 'Black' }; actions.render();
  assert.equal(element('#draw-response').hidden, false);
  assert.equal(element('#accept-draw').disabled, false);
  view.game = { ...game, outcome: { status: 'DRAW_AGREED' } }; actions.render();
  assert.equal(element('#match-actions').hidden, true);
});

test('commands use the participant identity and spectators or historical views cannot submit them', async () => {
  let requests = 0;
  const view = { ...participant(), async run(operation) { return operation(); }, useCases: { async load() { return { game }; } } };
  const actions = new MatchActions({ async action(id, playerId, action) {
    requests++; assert.deepEqual([id, playerId, action], ['m', 'w', 'OFFER_DRAW']); return {};
  } }, view);
  await actions.apply('OFFER_DRAW');
  assert.equal(requests, 1);
  view.reviewing = true; await actions.apply('OFFER_DRAW');
  view.reviewing = false; view.playingColor = 'Spectator'; await actions.apply('RESIGN');
  assert.equal(requests, 1);
});

test('opening another resignation dialog clears a previous confirmation so Escape cannot resign', t => {
  const dialog = { returnValue: 'resign', showModal() { assert.equal(this.returnValue, 'cancel'); } };
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'document');
  Object.defineProperty(globalThis, 'document', { configurable: true, value: { querySelector: () => dialog } });
  t.after(() => previous ? Object.defineProperty(globalThis, 'document', previous) : delete globalThis.document);
  new MatchActions({}, participant()).confirmResignation();
  assert.equal(dialog.returnValue, 'cancel');
});

test('polling receives an offer without clearing a selected piece and receives resignation while selected', async t => {
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'document');
  Object.defineProperty(globalThis, 'document', { configurable: true, value: { hidden: false } });
  t.after(() => previous ? Object.defineProperty(globalThis, 'document', previous) : delete globalThis.document);
  let incoming = { ...game, drawOffer: 'Black' };
  const view = { ...participant(), selected: 'e2', render() {}, setControls() {}, feedback() {},
    useCases: { async load() { return { game: incoming }; } }, async showGame(next) { this.game = next; this.selected = null; } };
  const sync = new MatchedGameSync(view);
  await sync.refresh();
  assert.equal(view.game.drawOffer, 'Black');
  assert.equal(view.selected, 'e2');
  incoming = { ...game, outcome: { status: 'RESIGNED', winner: 'White' } };
  await sync.refresh();
  assert.equal(view.game.outcome.status, 'RESIGNED');
  assert.equal(view.selected, null);
});

test('the HTTP adapter sends match actions and preserves meaningful conflict errors', async () => {
  const service = new HttpMatchmakingService('/api', async (url, options) => {
    assert.equal(url, '/api/matches/m/actions');
    assert.deepEqual(JSON.parse(options.body), { playerId: 'w', action: 'ACCEPT_DRAW' });
    return new Response(JSON.stringify({ error: 'OWN_DRAW_OFFER' }), { status: 409 });
  });
  await assert.rejects(() => service.action('m', 'w', 'ACCEPT_DRAW'), /Solo el rival/);
});
