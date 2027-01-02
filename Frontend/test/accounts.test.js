import test from 'node:test';
import assert from 'node:assert/strict';
import { AccountUseCases } from '../src/architecture/application/usecases/AccountUseCases.js';
import { HttpAccountService, accountServiceUrl } from '../src/infrastructure/adapters/HttpAccountService.js';

test('accounts connect directly to Players Service while preserving the page host', () => {
  assert.equal(accountServiceUrl('http://127.0.0.1:7070/'), 'http://127.0.0.1:7071/api/accounts');
  assert.equal(accountServiceUrl('http://localhost:5173/?game=example'), 'http://localhost:7071/api/accounts');
  assert.equal(accountServiceUrl('http://localhost:7070/', 'https://players.example/api/accounts'), 'https://players.example/api/accounts');
});

test('registration sends the exact password without the confirmation field', async () => {
  const password = ' Una frase con espacios ♟ ';
  const cases = new AccountUseCases(new HttpAccountService('/api/accounts', async (url, options) => {
    assert.equal(url, '/api/accounts/register');
    assert.equal(options.method, 'POST');
    assert.equal(options.cache, 'no-store');
    assert.equal(options.credentials, 'omit');
    assert.deepEqual(JSON.parse(options.body), { username: ' Ana ', password });
    return new Response(JSON.stringify({ id: 'account-1', username: 'Ana' }), { status: 201 });
  }));
  const result = await cases.register({ username: ' Ana ', password, confirmation: password });
  assert.deepEqual(result, { account: { id: 'account-1', username: 'Ana' }, error: null });
});

test('invalid input and unequal passwords never call the service', async () => {
  const cases = new AccountUseCases({ register() { assert.fail('Must validate first'); }, login() { assert.fail('Must validate first'); } });
  for (const username of ['', ' ', 'a'.repeat(51), 'Ana\n']) {
    assert.equal((await cases.login({ username, password: 'legacy' })).error.field, 'username');
  }
  assert.equal((await cases.login({ username: 'Ana', password: '' })).error.field, 'password');
  for (const password of ['short', ' '.repeat(12), 'x'.repeat(11), '😀'.repeat(11), '😀'.repeat(129)]) {
    assert.equal((await cases.register({ username: 'Ana', password, confirmation: password })).error.field, 'password');
  }
  assert.equal((await cases.register({ username: 'Ana', password: 'Una frase larga y segura', confirmation: 'different' })).error.field, 'confirmation');
});

test('registration counts Unicode characters while login permits existing short passwords', async () => {
  const calls = [];
  const cases = new AccountUseCases({
    async register(credentials) { calls.push(credentials); return { id: 'id', username: 'Ana' }; },
    async login(credentials) { calls.push(credentials); return { id: 'id', username: 'Ana' }; },
  });
  assert.equal((await cases.register({ username: 'Ana', password: '😀'.repeat(12), confirmation: '😀'.repeat(12) })).error, null);
  assert.equal((await cases.login({ username: 'Ana', password: 'old' })).error, null);
  assert.equal(calls[1].password, 'old');
});

test('login uses its own endpoint and only exposes the identity', async () => {
  const cases = new AccountUseCases(new HttpAccountService('/api/accounts', async (url, options) => {
    assert.equal(url, '/api/accounts/login');
    assert.deepEqual(JSON.parse(options.body), { username: 'Ana', password: 'password' });
    return new Response(JSON.stringify({ id: 'id', username: 'Ana', ignored: 'unused' }));
  }));
  assert.deepEqual((await cases.login({ username: 'Ana', password: 'password' })).account, { id: 'id', username: 'Ana' });
});

test('the account profile provides the stored elo, including zero, without changing the login response', async () => {
  for (const elo of [0, 1050]) {
    const service = new HttpAccountService('/api/accounts', async (url, options) => {
      assert.equal(url, '/api/accounts/account-1/player');
      assert.equal(options.method, 'GET');
      return new Response(JSON.stringify({ id: 'player-1', name: 'Ana', elo, createdAt: '2027-01-02T00:00:00Z' }));
    });
    assert.deepEqual(await service.profile('account-1'), { id: 'player-1', name: 'Ana', elo });
  }
});

test('duplicate usernames, incorrect credentials and throttling have readable errors', async () => {
  for (const [status, code, pattern] of [[409, 'USERNAME_ALREADY_EXISTS', /ya está registrado/],
    [401, 'INVALID_CREDENTIALS', /no son correctos/], [429, 'TOO_MANY_REQUESTS', /Espera un minuto/]]) {
    const cases = new AccountUseCases(new HttpAccountService('/api/accounts', async () =>
      new Response(JSON.stringify({ error: code }), { status })));
    const result = await cases.login({ username: 'Ana', password: 'password' });
    assert.equal(result.error.code, code);
    assert.match(result.error.message, pattern);
    assert.equal(result.account, null);
  }
});

test('network failures and non-JSON server errors do not expose internal details', async () => {
  for (const fetcher of [async () => { throw new Error('private connection details'); },
    async () => new Response('private failure', { status: 500 })]) {
    const result = await new AccountUseCases(new HttpAccountService('/api/accounts', fetcher)).login({ username: 'Ana', password: 'password' });
    assert.ok(result.error);
    assert.doesNotMatch(result.error.message, /private/);
  }
});
