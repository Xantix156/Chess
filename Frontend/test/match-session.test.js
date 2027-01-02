import test from 'node:test';
import assert from 'node:assert/strict';
import { MatchSession } from '../src/infrastructure/adapters/ui/MatchSession.js';
import { MatchmakingController } from '../src/infrastructure/adapters/ui/MatchmakingController.js';
import { GamePanel } from '../src/infrastructure/adapters/ui/GamePanel.js';
import { hasActiveMatch } from '../src/architecture/application/model/match.js';
import { initialPosition } from '../src/architecture/application/model/position.js';
import { HttpMatchmakingService } from '../src/infrastructure/adapters/HttpMatchmakingService.js';
import { MatchmakingUseCases } from '../src/architecture/application/usecases/MatchmakingUseCases.js';

const match = { id: 'm', gameId: 'g', players: { whitePlayerId: 'w', blackPlayerId: 'b' } };
const game = { id: 'g', position: initialPosition(), outcome: { status: 'IN_PROGRESS' } };
const profiles = { white: { id: 'w', name: 'Ana', elo: 1000 }, black: { id: 'b', name: 'Luis', elo: 1000 } };
const finished = { ...game, outcome: { status: 'CHECKMATE', winner: 'White' } };

test('active matches block searches through the controller and control rendering, including history review', async () => {
  const view = { match, game, reviewing: true, replay: { canStep() { return true; } } };
  assert.equal(hasActiveMatch(view), true);
  const button = { id: 'find-match', dataset: {}, hasAttribute: name => name === 'data-matchmaking', closest: () => null };
  new GamePanel(view).setButton(button, false);
  assert.equal(button.disabled, true);
  const controller = Object.create(MatchmakingController.prototype);
  Object.assign(controller, { view, loop: { start() { assert.fail('Must not search'); } } });
  await controller.find();
  view.game = finished;
  new GamePanel(view).setButton(button, false);
  assert.equal(button.disabled, false);
  view.ratingPending = true;
  assert.equal(hasActiveMatch(view), true);
});

test('both player strips show the correct names and elo when the board is flipped', t => {
  const elements = new Map();
  const get = selector => {
    if (!elements.has(selector)) elements.set(selector, { closest: () => ({ querySelector: () => ({}) }) });
    return elements.get(selector);
  };
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'document');
  Object.defineProperty(globalThis, 'document', { configurable: true, value: { querySelector: get } });
  t.after(() => previous ? Object.defineProperty(globalThis, 'document', previous) : delete globalThis.document);
  const view = { flipped: false, displayGame: game, participants: { White: profiles.white, Black: profiles.black } };
  const panel = new GamePanel(view);
  panel.renderPlayers({ finished: false });
  assert.equal(get('#top-color').textContent, 'Luis');
  assert.equal(get('#bottom-color').textContent, 'Ana');
  assert.equal(get('#bottom-elo').textContent, '1000 elo');
  assert.equal(get('#bottom-elo').hidden, false);
  view.flipped = true;
  panel.renderPlayers({ finished: false });
  assert.equal(get('#top-color').textContent, 'Ana');
  assert.equal(get('#bottom-color').textContent, 'Luis');
});

test('a session loads profiles, settles the result once and refreshes the displayed elo', async () => {
  let awards = 0;
  const view = { game, render() {}, setControls() {} };
  const messages = [];
  const accountScores = [];
  const session = new MatchSession({
    async participants() { return { players: { white: { ...profiles.white, elo: awards ? 1050 : 1000 }, black: profiles.black } }; },
    async complete() { awards++; return { completion: { finished: true, rating: { points: 50 } } }; },
  }, view, { show: message => messages.push(message) }, players => accountScores.push(players.white.elo));
  await session.open(match);
  assert.equal(view.participants.White.name, 'Ana');
  assert.equal(view.participants.White.elo, 1000);
  assert.equal(awards, 0);
  view.game = finished;
  await Promise.all([session.changed(finished), session.changed(finished)]);
  await session.changed(finished);
  assert.equal(awards, 1);
  assert.equal(view.participants.White.elo, 1050);
  assert.equal(view.ratingPending, false);
  assert.deepEqual(accountScores, [1000, 1050]);
  assert.equal(hasActiveMatch(view), false);
  assert.equal(messages.at(-1), 'Partida terminada. Elo actualizado.');
});

test('failed result updates remain retryable and draws keep the ratings unchanged', async () => {
  let attempts = 0;
  const view = { game: finished, render() {}, setControls() {} };
  const session = new MatchSession({
    async participants() { return { players: profiles }; },
    async complete() { return ++attempts === 1 ? { error: { message: 'Unavailable' } } : { completion: { finished: true } }; },
  }, view, { show() {} });
  await session.open(match);
  await session.changed(finished);
  assert.equal(view.ratingPending, true);
  await session.changed(finished);
  assert.equal(view.ratingPending, false);
  assert.equal(view.participants.White.elo, 1000);
});

test('refreshing an ongoing match retries an unavailable profile lookup without rating it', async () => {
  let requests = 0;
  const view = { game, render() {}, setControls() {} };
  const session = new MatchSession({
    async participants() { return ++requests === 1 ? { error: { message: 'Unavailable' } } : { players: profiles }; },
    complete() { assert.fail('An ongoing game cannot award points'); },
  }, view, { show() {} });
  await session.open(match);
  assert.equal(view.participants, null);
  await session.changed(game);
  assert.equal(view.participants.White.name, 'Ana');
});

test('the adapter reads participants and asks the backend to determine the result without sending a winner', async () => {
  const service = new HttpMatchmakingService('/api', async (url, options) => {
    if (url.endsWith('/players')) return new Response(JSON.stringify(profiles));
    assert.equal(url, '/api/matches/m/result');
    assert.equal(options.method, 'POST');
    assert.equal(options.body, undefined);
    return new Response(JSON.stringify({ finished: true, rating: { points: 50 } }));
  });
  const useCases = new MatchmakingUseCases(service);
  assert.deepEqual((await useCases.participants('m')).players, profiles);
  assert.equal((await useCases.complete('m')).completion.finished, true);
});
