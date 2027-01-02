import test from 'node:test';
import assert from 'node:assert/strict';
import { MatchArchiveUseCases } from '../src/architecture/application/usecases/MatchArchiveUseCases.js';
import { HttpMatchArchiveService } from '../src/infrastructure/adapters/HttpMatchArchiveService.js';
import { ArchivedGameDialog } from '../src/infrastructure/adapters/ui/ArchivedGameDialog.js';
import { MatchArchivePanel } from '../src/infrastructure/adapters/ui/MatchArchivePanel.js';
import { GameReplay } from '../src/architecture/application/model/GameReplay.js';
import { GamePanel } from '../src/infrastructure/adapters/ui/GamePanel.js';
import { initialPosition, positionToFen } from '../src/architecture/application/model/position.js';

const entry = { id: 'm', gameId: 'g', white: { name: 'Ana' }, black: { name: 'Luis' }, result: '1-0' };
const emptyPage = { matches: [], total: 0, page: 1, pageSize: 10, incomplete: false };

function documentFixture(t) {
  const nodes = new Map();
  const get = selector => {
    if (!nodes.has(selector)) nodes.set(selector, { value: '', setAttribute() {}, replaceChildren() {} });
    return nodes.get(selector);
  };
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'document');
  Object.defineProperty(globalThis, 'document', { configurable: true, value: { querySelector: get } });
  t.after(() => previous ? Object.defineProperty(globalThis, 'document', previous) : delete globalThis.document);
  return get;
}

test('archive filters can be combined or omitted and invalid inputs do not reach the service', async () => {
  const calls = [];
  const useCases = new MatchArchiveUseCases({ async search(filters, page) { calls.push([filters, page]); return emptyPage; } });
  await useCases.search({ name: '  Ana  ', date: '2027-01-02' }, 2);
  await useCases.search();
  assert.deepEqual(calls, [[{ name: 'Ana', date: '2027-01-02' }, 2], [{ name: '', date: '' }, 1]]);
  assert.ok((await useCases.search({ date: 'yesterday' })).error);
  assert.ok((await useCases.search({ name: 'x'.repeat(51) })).error);
  assert.equal(calls.length, 2);
});

test('the archive adapter encodes names and dates and uses the existing Matches service', async () => {
  const service = new HttpMatchArchiveService({ async request(path) {
    const url = new URL(path, 'http://matches.test');
    assert.equal(url.pathname, '/matches/finished');
    assert.equal(url.searchParams.get('name'), 'José & 100%');
    assert.equal(url.searchParams.get('date'), '2027-01-02');
    assert.equal(url.searchParams.get('page'), '2');
    return { ...emptyPage, page: 2 };
  } });
  assert.equal((await service.search({ name: 'José & 100%', date: '2027-01-02' }, 2)).page, 2);
});

test('the independent viewer starts at the initial position and visits every move without submitting any', async t => {
  documentFixture(t);
  const initial = initialPosition();
  const next = structuredClone(initial); next.board.e4 = next.board.e2; delete next.board.e2; next.state.turn = 'Black';
  const history = { id: 'g', initialFen: positionToFen(initial), events: [{ move: { from: 'e2', to: 'e4' }, fen: positionToFen(next) }] };
  const game = { id: 'g', position: next, outcome: { status: 'RESIGNED', winner: 'White' } };
  const viewer = Object.create(ArchivedGameDialog.prototype);
  const calls = [];
  Object.assign(viewer, { version: 0, replay: new GameReplay(), setLoading() {}, options() {}, render() {},
    dialog: { open: false, showModal() { this.open = true; } }, games: {
      async load(id) { calls.push(['load', id]); return { game }; },
      async history(id) { calls.push(['history', id]); return { history }; },
      move() { assert.fail('Read-only replay must not submit moves'); },
    } });
  await viewer.open(entry);
  assert.equal(viewer.replay.index, 0);
  assert.equal(viewer.replay.position.board.e2, 'WhitePawn');
  viewer.seek(1); assert.equal(viewer.replay.position.board.e4, 'WhitePawn');
  viewer.seek(0); assert.equal(viewer.replay.position.board.e2, 'WhitePawn');
  viewer.seek(2); assert.equal(viewer.replay.index, 0);
  assert.deepEqual(calls, [['load', 'g'], ['history', 'g']]);
});

test('an unfinished game cannot be opened through a stale archive response', async t => {
  documentFixture(t);
  let message;
  const viewer = Object.create(ArchivedGameDialog.prototype);
  Object.assign(viewer, { version: 0, setLoading() {}, failed(value) { message = value; }, dialog: { open: true, showModal() {} }, games: {
    async load() { return { game: { outcome: { status: 'IN_PROGRESS' } } }; }, async history() { return { history: {} }; },
  } });
  await viewer.open(entry);
  assert.equal(message, 'La partida todavía está en curso.');
});

test('late search responses cannot replace newer filters and pagination preserves submitted filters', async t => {
  const get = documentFixture(t), pending = [], rendered = [], calls = [];
  const panel = new MatchArchivePanel({ search(filters, page) {
    calls.push([filters.name, page]); return new Promise(resolve => pending.push(resolve));
  } }, {});
  panel.busy = () => {}; panel.render = value => rendered.push(value.total);
  get('#archive-name').value = 'Ana'; const first = panel.search(1, true);
  get('#archive-name').value = 'Luis'; const second = panel.search(1, true);
  pending[1]({ result: { ...emptyPage, total: 2 } }); await second;
  pending[0]({ result: { ...emptyPage, total: 1 } }); await first;
  assert.deepEqual(rendered, [2]);
  get('#archive-name').value = 'Unsubmitted'; const next = panel.search(2);
  pending[2]({ result: { ...emptyPage, page: 2 } }); await next;
  assert.deepEqual(calls, [['Ana', 1], ['Luis', 1], ['Luis', 2]]);
});

test('live game control updates leave the independent archive pagination untouched', () => {
  const button = { disabled: true, closest(selector) { return selector === '#match-archive' ? {} : null; } };
  new GamePanel({}).setButton(button, false);
  assert.equal(button.disabled, true);
});
