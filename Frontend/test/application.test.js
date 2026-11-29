import test from 'node:test';
import assert from 'node:assert/strict';
import { initialPosition, positionToFen, INITIAL_FEN, GameServiceError } from '../src/architecture/application/model/position.js';
import { GameUseCases } from '../src/architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from '../src/infrastructure/adapters/HttpGameService.js';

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
