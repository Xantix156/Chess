import test from 'node:test';
import assert from 'node:assert/strict';
import { GameUseCases } from '../src/architecture/application/usecases/GameUseCases.js';
import { initialPosition, GameServiceError } from '../src/architecture/application/model/position.js';
import { HttpGameService } from '../src/infrastructure/adapters/HttpGameService.js';
import { GameView } from '../src/infrastructure/adapters/ui/GameView.js';
import { GameHints } from '../src/infrastructure/adapters/ui/GameHints.js';

test('legal destinations use GET and do not change the game', async () => {
  const service = new HttpGameService('/api', async (url, options) => {
    assert.equal(url, '/api/games/game%2F1/moves?from=e2');
    assert.equal(options.method, 'GET');
    assert.equal(options.body, undefined);
    return new Response(JSON.stringify({ from: 'e2', destinations: ['e3', 'e4'] }));
  });
  assert.deepEqual(await new GameUseCases(service).legalMoves(' game/1 ', 'e2'),
    { destinations: ['e3', 'e4'], error: null });
});

test('invalid hint requests stay local and service failures return no destinations', async () => {
  let calls = 0;
  const cases = new GameUseCases({ async legalMoves() {
    calls++;
    throw new GameServiceError('WRONG_TURN', 'No tiene el turno');
  } });
  assert.equal((await cases.legalMoves(null, 'e2')).error.code, 'INVALID_INPUT');
  assert.equal((await cases.legalMoves('game', 'z9')).error.code, 'INVALID_INPUT');
  assert.equal(calls, 0);
  assert.deepEqual(await cases.legalMoves('game', 'e7'),
    { destinations: [], error: { code: 'WRONG_TURN', message: 'No tiene el turno' } });
});

test('late hint responses cannot overwrite a new selection or restore cancelled hints', async () => {
  const pending = [];
  const shown = [];
  const view = Object.assign(Object.create(GameView.prototype), {
    game: { id: 'game', position: initialPosition() }, selected: 'e2', busy: false,
    board: { showDestinations(destinations) { shown.push(destinations); } },
    useCases: { legalMoves() { return new Promise(resolve => pending.push(resolve)); } },
  });
  view.hints = new GameHints(view);
  const first = view.loadHints();
  view.clearHints();
  view.selected = 'b1';
  const second = view.loadHints();
  pending[1]({ destinations: ['a3', 'c3'], error: null });
  await second;
  pending[0]({ destinations: ['e3', 'e4'], error: null });
  await first;
  assert.deepEqual(shown.at(-1), ['a3', 'c3']);
  const third = view.loadHints();
  view.selected = null;
  view.clearHints();
  pending[2]({ destinations: ['a3', 'c3'], error: null });
  await third;
  assert.deepEqual(shown.at(-1), []);
});
