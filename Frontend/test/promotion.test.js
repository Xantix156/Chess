import test from 'node:test';
import assert from 'node:assert/strict';
import { GameUseCases } from '../src/architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from '../src/infrastructure/adapters/HttpGameService.js';
import { promotionMenuPosition } from '../src/infrastructure/adapters/ui/PromotionMenu.js';

test('promotion choice reaches the movement endpoint', async () => {
  const adapter = new HttpGameService('/api', async (url, options) => {
    assert.equal(url, '/api/games/game/moves');
    assert.deepEqual(JSON.parse(options.body), { from: 'b7', to: 'b8', promotion: 'Knight' });
    return new Response(JSON.stringify({ id: 'game' }));
  });
  const result = await new GameUseCases(adapter).move('game', 'b7', 'b8', 'Knight');
  assert.equal(result.error, null);
  assert.equal(result.game.id, 'game');
});

test('promotion allows the four pieces and rejects invalid choices without a request', async () => {
  const choices = [];
  const cases = new GameUseCases({ async move(id, from, to, promotion) {
    choices.push(promotion);
    return { id };
  } });
  for (const piece of ['Queen', 'Rook', 'Bishop', 'Knight']) {
    assert.equal((await cases.move('game', 'b7', 'b8', piece)).error, null);
  }
  assert.equal((await cases.move('game', 'b7', 'b8', 'King')).error.code, 'INVALID_INPUT');
  assert.deepEqual(choices, ['Queen', 'Rook', 'Bishop', 'Knight']);
});

test('promotion menu opens into the board at either end, including a rotated board', () => {
  const board = { top: 100, height: 640 };
  const menu = { width: 90, height: 363, cellSize: 80 };
  const viewport = { width: 1280, height: 900 };
  assert.equal(promotionMenuPosition({ left: 200, top: 100, width: 80, height: 80 }, board, menu, viewport).direction, 'down');
  const bottom = promotionMenuPosition({ left: 200, top: 660, width: 80, height: 80 }, board, menu, viewport);
  assert.equal(bottom.direction, 'up');
  assert.ok(bottom.top >= board.top);
  assert.ok(bottom.top + menu.height <= viewport.height - 8);
});

test('promotion menu fits the viewport at mobile edges and in landscape', () => {
  const board = { top: 20, height: 320 };
  const menu = { width: 54, height: 219, cellSize: 44 };
  for (const target of [{ left: 0, top: 20, width: 40, height: 40 }, { left: 280, top: 300, width: 40, height: 40 }]) {
    const placement = promotionMenuPosition(target, board, menu, { width: 320, height: 360 });
    assert.ok(placement.left >= 8);
    assert.ok(placement.left + menu.width <= 312);
    assert.ok(placement.top >= 8);
    assert.ok(placement.top + menu.height <= 352);
  }
});
