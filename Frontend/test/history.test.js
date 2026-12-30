import test from 'node:test';
import assert from 'node:assert/strict';
import { INITIAL_FEN, positionToFen, GameServiceError } from '../src/architecture/application/model/position.js';
import { positionFromFen } from '../src/architecture/application/model/fen.js';
import { GameReplay } from '../src/architecture/application/model/GameReplay.js';
import { GameUseCases } from '../src/architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from '../src/infrastructure/adapters/HttpGameService.js';
import { GameHistoryView } from '../src/infrastructure/adapters/ui/GameHistoryView.js';
import { GameInteraction } from '../src/infrastructure/adapters/ui/GameInteraction.js';
import { GameHints } from '../src/infrastructure/adapters/ui/GameHints.js';
import { GameView } from '../src/infrastructure/adapters/ui/GameView.js';

const WHITE_MOVE = 'rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1';
const BLACK_MOVE = 'rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2';
const history = { id: 'game', initialFen: INITIAL_FEN, events: [{ type: 'MOVE', fen: WHITE_MOVE }, { type: 'MOVE', fen: BLACK_MOVE }] };
const game = () => ({ id: 'game', position: positionFromFen(BLACK_MOVE) });

test('history FEN preserves pieces, castling rights, en passant and counters', () => {
  for (const fen of [INITIAL_FEN, WHITE_MOVE, BLACK_MOVE, '7k/8/8/3pP3/8/8/8/K7 w Kq d6 3 12', '1N5k/8/8/8/8/8/8/K7 b - - 0 1']) {
    assert.equal(positionToFen(positionFromFen(fen)), fen);
  }
  const position = positionFromFen(WHITE_MOVE);
  assert.equal(position.board.e2, undefined);
  assert.equal(position.board.e4, 'WhitePawn');
  assert.equal(position.state.turn, 'Black');
  assert.equal(position.state.enPassantSquare, 'e3');
});

test('unreadable history positions are rejected before reaching the board', () => {
  for (const fen of [null, '', '8/8 w - - 0 1', '9/8/8/8/8/8/8/8 w - - 0 1', 'Z7/8/8/8/8/8/8/8 w - - 0 1']) {
    assert.throws(() => positionFromFen(fen), error => error.code === 'INVALID_RESPONSE');
  }
});

test('previous and next stop at the ends and never change the live game', () => {
  const live = game();
  const original = JSON.stringify(live);
  const replay = new GameReplay();
  replay.reset(live, history);
  assert.equal(replay.index, 2);
  assert.equal(replay.canStep(1), false);
  assert.equal(replay.step(-1), true);
  assert.equal(positionToFen(replay.position), WHITE_MOVE);
  replay.step(-1);
  assert.equal(positionToFen(replay.position), INITIAL_FEN);
  assert.equal(replay.step(-1), false);
  replay.step(1);
  replay.step(1);
  assert.equal(replay.reviewing, false);
  assert.equal(replay.step(1), false);
  assert.equal(JSON.stringify(live), original);
});

test('a new game has no previous or next moves and old position edits remain reviewable', () => {
  const replay = new GameReplay();
  const initial = { id: 'game', position: positionFromFen(INITIAL_FEN) };
  replay.reset(initial, { id: 'game', initialFen: INITIAL_FEN, events: [] });
  assert.equal(replay.canStep(-1), false);
  assert.equal(replay.canStep(1), false);
  replay.reset(initial, { ...history, events: [...history.events, { type: 'POSITION_REPLACED', fen: INITIAL_FEN }] });
  replay.step(-1);
  assert.equal(positionToFen(replay.position), BLACK_MOVE);
  assert.equal(replay.lastIndex, 3);
});

test('a new move extends the timeline and loading another game resets its cursor', () => {
  const replay = new GameReplay();
  const live = game();
  replay.reset(live, { ...history, events: [history.events[0], history.events[1]] });
  replay.step(-1);
  const thirdFen = 'rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2';
  replay.reset({ id: 'game', position: positionFromFen(thirdFen) },
    { ...history, events: [...history.events, { type: 'MOVE', fen: thirdFen }] });
  assert.equal(replay.index, 3);
  assert.equal(replay.reviewing, false);
  replay.step(-1);
  assert.equal(positionToFen(replay.position), BLACK_MOVE);
  const other = { id: 'other', position: positionFromFen(INITIAL_FEN) };
  replay.reset(other, { id: 'other', initialFen: INITIAL_FEN, events: [] });
  assert.equal(replay.index, 0);
  assert.equal(replay.lastIndex, 0);
  assert.equal(replay.reviewing, false);
});

test('history uses the injected port and a GET request without sending moves or positions', async () => {
  const service = new HttpGameService('/api', async (url, options) => {
    assert.equal(url, '/api/games/game%2F1/history');
    assert.equal(options.method, 'GET');
    assert.equal(options.body, undefined);
    return new Response(JSON.stringify(history));
  });
  assert.deepEqual(await new GameUseCases(service).history(' game/1 '), { history, error: null });
  assert.equal((await new GameUseCases(service).history(null)).error.code, 'INVALID_INPUT');
});

test('unavailable or inconsistent history leaves the latest position visible and arrows disabled', async () => {
  const live = game();
  const view = { game: live, replay: new GameReplay(), useCases: { history: async () => ({ history: null, error: { message: 'Sin conexión' } }) } };
  const panel = new GameHistoryView(view);
  assert.equal(await panel.load(live), 'Sin conexión');
  assert.equal(view.replay.position, live.position);
  assert.equal(view.replay.canStep(-1), false);
  view.useCases.history = async () => ({ history: { ...history, events: [] }, error: null });
  assert.match(await panel.load(live), /no coincide/);
  assert.equal(view.replay.position, live.position);
  const failed = new GameUseCases({ history: async () => { throw new GameServiceError('CONNECTION_ERROR', 'Sin conexión'); } });
  assert.equal((await failed.history('game')).error.code, 'CONNECTION_ERROR');
});

test('reviewing a finished game hides the final outcome until returning to the live position', () => {
  const live = { ...game(), outcome: { status: 'CHECKMATE', winner: 'Black', checkedKing: 'e1' } };
  const view = Object.assign(Object.create(GameView.prototype), { game: live, replay: new GameReplay() });
  view.replay.reset(live, history);
  assert.equal(view.displayGame, live);
  view.replay.step(-1);
  assert.equal(view.displayGame.outcome, null);
  assert.equal(positionToFen(view.displayGame.position), WHITE_MOVE);
  view.replay.step(1);
  assert.equal(view.displayGame, live);
  assert.equal(live.outcome.status, 'CHECKMATE');
});

test('historical positions cannot request hints or submit click and drag moves', async () => {
  let requests = 0;
  const view = { game: game(), reviewing: true, selected: 'e2', busy: false,
    useCases: { legalMoves() { requests++; }, move() { requests++; } },
    select() { requests++; }, clearHints() { requests++; } };
  const interaction = new GameInteraction(view);
  await interaction.select('e4');
  await interaction.drop('e2', 'e4');
  interaction.beginDrag('e2');
  await new GameHints(view).load();
  assert.equal(requests, 0);
});

test('stepping through history clears selection and hints using local state only', () => {
  const replay = new GameReplay();
  replay.reset(game(), history);
  let clears = 0;
  let renders = 0;
  const view = { replay, game: game(), selected: 'e2', busy: false, choosingPromotion: false,
    get reviewing() { return replay.reviewing; },
    clearHints() { clears++; }, render() { renders++; }, feedback() {},
    useCases: { update() { assert.fail('Navigation must not save a position'); }, move() { assert.fail('Navigation must not play a move'); } } };
  const panel = new GameHistoryView(view);
  panel.step(-1);
  assert.equal(view.selected, null);
  assert.equal(replay.index, 1);
  assert.equal(clears, 1);
  assert.equal(renders, 1);
  view.busy = true;
  panel.step(-1);
  assert.equal(replay.index, 1);
});
