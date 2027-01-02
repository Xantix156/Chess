import test from 'node:test';
import assert from 'node:assert/strict';
import { HttpMatchmakingService, matchmakingUrl } from '../src/infrastructure/adapters/HttpMatchmakingService.js';
import { MatchmakingUseCases } from '../src/architecture/application/usecases/MatchmakingUseCases.js';
import { MatchSearchLoop } from '../src/architecture/application/usecases/MatchSearchLoop.js';
import { GameInteraction } from '../src/infrastructure/adapters/ui/GameInteraction.js';
import { MatchmakingController } from '../src/infrastructure/adapters/ui/MatchmakingController.js';
import { initialPosition } from '../src/architecture/application/model/position.js';

const match = { id: 'match-1', gameId: 'game-1', players: { whitePlayerId: 'white', blackPlayerId: 'black' } };
const waiting = { requestId: 'search-1', playerId: 'white', status: 'WAITING' };
const matched = { ...waiting, status: 'MATCHED', match };
const success = search => ({ search, error: null });
const deferred = () => { let resolve; const promise = new Promise(done => { resolve = done; }); return { promise, resolve }; };

test('logging into a restored match updates the participant role and spectator message', async () => {
  const controller = Object.create(MatchmakingController.prototype);
  const messages = [];
  const scores = [];
  Object.assign(controller, {
    identityVersion: 0, match, loop: { async cancel() {} },
    accounts: { async profile() { return { player: { id: 'black', elo: 1050 }, error: null }; } },
    dialog: { showPlayer(player) { scores.push(player.elo); } },
    view: { playingColor: 'Spectator', render() {} }, panel: { show: message => messages.push(message) },
  });
  await controller.connected({ id: 'account-black' });
  assert.equal(controller.view.playingColor, 'Black');
  assert.equal(controller.view.flipped, true);
  assert.deepEqual(messages, ['Rival encontrado. Juegas con negras.']);
  assert.deepEqual(scores, [1050]);
});

function fixture(useCases) {
  const events = [], timers = [];
  const loop = new MatchSearchLoop(useCases, {
    waiting: () => events.push('waiting'), found: result => events.push(result.match),
    error: message => events.push(message), cancelled: () => events.push('cancelled'),
  }, { schedule: callback => { timers.push(callback); return callback; }, clear: () => {}, makeId: () => 'search-1' });
  return { loop, events, timers };
}

test('matchmaking uses its own service URL and API without creating a local game', async () => {
  assert.equal(matchmakingUrl('http://localhost:5173/'), 'http://localhost:7072/api');
  assert.equal(matchmakingUrl('http://localhost:7070/', 'https://matches.example/api'), 'https://matches.example/api');
  const service = new HttpMatchmakingService('/api', async (url, options) => {
    assert.equal(url, '/api/matchmaking/search');
    assert.equal(options.method, 'POST');
    assert.deepEqual(JSON.parse(options.body), { playerId: 'white', requestId: 'search-1' });
    assert.equal(options.credentials, 'omit');
    assert.equal(options.cache, 'no-store');
    return new Response(JSON.stringify(waiting), { status: 202 });
  });
  assert.deepEqual(await service.search('white', 'search-1'), waiting);
});

test('cancellation distinguishes a removed search from an already assigned match', async () => {
  for (const assigned of [false, true]) {
    const service = new HttpMatchmakingService('/api', async (url, options) => {
      assert.equal(url, '/api/matchmaking/search%2F1');
      assert.equal(options.method, 'DELETE');
      assert.equal(options.keepalive, true);
      return assigned ? new Response(JSON.stringify(match)) : new Response(null, { status: 204 });
    });
    assert.deepEqual(await service.cancel('search/1'), assigned ? { status: 'MATCHED', match } : null);
  }
});

test('invalid inputs never call matchmaking and remote failures become readable results', async () => {
  const unused = new MatchmakingUseCases({ search() { assert.fail('Must require a player'); } });
  assert.ok((await unused.search(null, 'search-1')).error);
  const service = new HttpMatchmakingService('/api', async () =>
    new Response(JSON.stringify({ error: 'SERVICE_UNAVAILABLE' }), { status: 502 }));
  const result = await new MatchmakingUseCases(service).search('white', 'search-1');
  assert.match(result.error.message, /Game Service y Players Service/);
});

test('waiting searches poll with the same request ID and deliver a shared match once', async () => {
  const requests = [];
  const { loop, events, timers } = fixture({
    async search(playerId, id) { requests.push([playerId, id]); return success(requests.length === 1 ? waiting : matched); },
  });
  await loop.start('white');
  await loop.start('white');
  assert.equal(requests.length, 1);
  assert.equal(loop.active, true);
  await timers[0]();
  assert.equal(loop.active, false);
  assert.deepEqual(requests, [['white', 'search-1'], ['white', 'search-1']]);
  assert.deepEqual(events, ['waiting', match]);
  await timers[0]();
  assert.equal(requests.length, 2);
});

test('cancellation waits for a pending search before deleting it', async () => {
  const pending = deferred();
  let cancellations = 0;
  const { loop, events, timers } = fixture({
    search: () => pending.promise,
    async cancel(id) { cancellations++; assert.equal(id, 'search-1'); return success(null); },
  });
  const start = loop.start('white');
  const cancel = loop.cancel();
  assert.equal(cancellations, 0);
  pending.resolve(success(waiting));
  await Promise.all([start, cancel]);
  assert.equal(cancellations, 1);
  assert.equal(loop.active, false);
  assert.equal(timers.length, 0);
  assert.deepEqual(events, ['waiting', 'cancelled']);
});

test('a match assigned while cancelling is opened instead of discarded', async () => {
  const { loop, events } = fixture({ search: async () => success(waiting), cancel: async () => success(matched) });
  await loop.start('white'); await loop.cancel();
  assert.deepEqual(events, ['waiting', match]);
  assert.equal(loop.active, false);
});

test('a lost search response can recover an already created match during cleanup', async () => {
  const { loop, events } = fixture({
    search: async () => ({ search: null, error: { message: 'Network failed' } }),
    cancel: async () => success(matched),
  });
  await loop.start('white');
  assert.deepEqual(events, ['waiting', match]);
});

test('a cancellation failure keeps polling instead of falsely reporting cancellation', async () => {
  const { loop, events, timers } = fixture({
    search: async () => success(waiting), cancel: async () => ({ search: null, error: { message: 'Try again' } }),
  });
  await loop.start('white'); await loop.cancel();
  assert.equal(loop.active, true);
  assert.equal(events.includes('cancelled'), false);
  assert.equal(events.at(-1), 'Try again');
  assert.equal(timers.length, 2);
  loop.stop();
});

test('participants cannot select or drag pieces during the other color turn', async () => {
  for (const playingColor of ['Black', 'Spectator']) {
    let changes = 0;
    const view = { game: { id: 'game-1', position: initialPosition() }, playingColor, feedback() {},
      clearHints() { changes++; }, select() { changes++; } };
    const interaction = new GameInteraction(view);
    await interaction.select('e2'); interaction.beginDrag('e2'); await interaction.drop('e2', 'e4');
    assert.equal(changes, 0);
  }
});
