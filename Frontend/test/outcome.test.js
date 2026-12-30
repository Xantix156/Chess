import test from 'node:test';
import assert from 'node:assert/strict';
import { initialPosition, isGameFinished } from '../src/architecture/application/model/position.js';
import { selectSquare } from '../src/architecture/application/usecases/selectSquare.js';
import { describeOutcome } from '../src/infrastructure/adapters/ui/GameOutcomeView.js';
import { GameView } from '../src/infrastructure/adapters/ui/GameView.js';
import { GameHints } from '../src/infrastructure/adapters/ui/GameHints.js';
import { GameInteraction } from '../src/infrastructure/adapters/ui/GameInteraction.js';

const game = (status, winner = null) => ({ id: 'game', position: initialPosition(), outcome: { status, winner, checkedKing: null } });

test('check keeps play available while mate and stalemate prevent selection and moves', () => {
  assert.equal(isGameFinished(game('CHECK')), false);
  assert.equal(selectSquare(game('CHECK'), null, 'e2').selected, 'e2');
  for (const status of ['CHECKMATE', 'STALEMATE']) {
    const result = selectSquare(game(status), 'e2', 'e4');
    assert.equal(isGameFinished(game(status)), true);
    assert.equal(result.selected, null);
    assert.equal(result.move, undefined);
  }
});

test('outcome notice distinguishes winners, check and drawn stalemate', () => {
  assert.equal(describeOutcome(game('CHECKMATE', 'White')).title, 'Ganan las blancas');
  assert.equal(describeOutcome(game('CHECKMATE', 'Black')).title, 'Ganan las negras');
  const draw = describeOutcome(game('STALEMATE'));
  assert.equal(draw.label, 'Partida terminada');
  assert.equal(draw.title, 'Tablas por ahogado');
  assert.equal(draw.finished, true);
  assert.equal(describeOutcome(game('CHECK')).title, 'Jaque a las blancas');
  assert.equal(describeOutcome(game('IN_PROGRESS')).visible, false);
  assert.equal(describeOutcome(game('UNPLAYABLE')).finished, false);
});

test('finished games do not request hints or submit a dropped piece', async () => {
  let requests = 0;
  const view = Object.assign(Object.create(GameView.prototype), {
    game: game('CHECKMATE', 'Black'), selected: 'e2', hintRequest: 0, busy: false,
    useCases: { legalMoves() { requests++; } },
    select() { requests++; },
  });
  view.hints = new GameHints(view);
  view.interaction = new GameInteraction(view);
  await view.loadHints();
  await view.drop('e2', 'e4');
  assert.equal(requests, 0);
});
