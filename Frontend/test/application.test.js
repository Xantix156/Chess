import test from 'node:test';
import assert from 'node:assert/strict';
import { initialPosition, positionToFen, INITIAL_FEN, GameServiceError } from '../src/architecture/application/model/position.js';
import { GameUseCases } from '../src/architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from '../src/infrastructure/adapters/HttpGameService.js';
import { selectSquare } from '../src/architecture/application/usecases/selectSquare.js';

test('serializes initial and sparse positions to FEN including state', () => {
  assert.equal(positionToFen(initialPosition()), INITIAL_FEN);
  const state = { ...initialPosition().state, turn: 'Black', whiteKingSideCastling: false,
    blackQueenSideCastling: false, enPassantSquare: 'e3', halfmoveClock: 7, fullmoveNumber: 12 };
  assert.equal(positionToFen({ board: { a1: 'WhiteKing', h8: 'BlackKing' }, state }), '7k/8/8/8/8/8/8/K7 b Qk e3 7 12');
});

test('uses an injected service to create, load and update without HTTP', async () => {
  const calls = [];
  const game = { id: 'demo', position: initialPosition() };
  const service = {
    async create(fen) { calls.push(['create', fen]); return { id: 'demo' }; },
    async get(id) { calls.push(['get', id]); return game; },
    async update(id, fen) { calls.push(['update', id, fen]); return game; },
  };
  const cases = new GameUseCases(service);
  assert.equal((await cases.create(' fen ')).game, game);
  assert.equal((await cases.load(' demo ')).game, game);
  assert.equal((await cases.update('demo', ' next ')).game, game);
  assert.deepEqual(calls, [['create', 'fen'], ['get', 'demo'], ['get', 'demo'], ['update', 'demo', 'next']]);
});

test('invalid input stays in the application and service errors become results', async () => {
  const cases = new GameUseCases({ get() { throw new GameServiceError('GAME_NOT_FOUND', 'No existe'); } });
  assert.equal((await cases.create('')).error.code, 'INVALID_INPUT');
  assert.equal((await cases.update(null, 'fen')).error.code, 'INVALID_INPUT');
  assert.equal((await cases.load('missing')).error.code, 'GAME_NOT_FOUND');
});

test('HTTP adapter sends PUT with JSON and preserves server errors', async () => {
  const calls = [];
  const adapter = new HttpGameService('/api', async (url, options) => {
    calls.push([url, options]);
    return new Response(JSON.stringify({ error: 'GAME_NOT_FOUND', message: 'No existe' }), { status: 404 });
  });
  await assert.rejects(adapter.update('a/b', 'fen'), error => error.code === 'GAME_NOT_FOUND');
  assert.equal(calls[0][0], '/api/games/a%2Fb');
  assert.equal(calls[0][1].method, 'PUT');
  assert.deepEqual(JSON.parse(calls[0][1].body), { fen: 'fen' });
});

test('HTTP adapter explains unavailable backend', async () => {
  const adapter = new HttpGameService('/api', async () => { throw new TypeError('offline'); });
  await assert.rejects(adapter.get('game'), error => error.code === 'CONNECTION_ERROR');
});

test('selection supports origin, target, cancellation and changing own piece', () => {
  const game = { id: 'game-1', position: initialPosition() };
  assert.equal(selectSquare(game, null, 'e7').selected, null);
  assert.equal(selectSquare(game, null, 'e2').selected, 'e2');
  assert.equal(selectSquare(game, 'e2', 'd2').selected, 'd2');
  assert.equal(selectSquare(game, 'e2', 'e2').selected, null);
  assert.deepEqual(selectSquare(game, 'e2', 'e4').move, { from: 'e2', to: 'e4' });
  assert.equal(selectSquare({ ...game, id: null }, 'e2', 'e4').move, undefined);
});

test('move use case delegates and errors never produce optimistic changes', async () => {
  const game = { id: 'game-1', position: initialPosition() };
  const before = structuredClone(game);
  const cases = new GameUseCases({ async move(id, from, to) {
    assert.deepEqual([id, from, to], ['game-1', 'e2', 'e5']);
    throw new GameServiceError('INVALID_MOVE', 'Movimiento inválido');
  } });
  assert.equal((await cases.move('game-1', 'e2', 'e5')).error.code, 'INVALID_MOVE');
  assert.deepEqual(game, before);
  assert.equal((await cases.move(null, 'e2', 'e4')).error.code, 'INVALID_INPUT');
  assert.equal((await cases.move('game-1', 'e2', 'e2')).error.code, 'INVALID_INPUT');
});

test('HTTP move adapter uses the movement endpoint and request fields', async () => {
  const adapter = new HttpGameService('/api', async (url, options) => {
    assert.equal(url, '/api/games/game-1/moves');
    assert.equal(options.method, 'POST');
    assert.deepEqual(JSON.parse(options.body), { from: 'e2', to: 'e4' });
    return new Response(JSON.stringify({ id: 'game-1' }), { status: 200 });
  });
  assert.equal((await adapter.move('game-1', 'e2', 'e4')).id, 'game-1');
});
