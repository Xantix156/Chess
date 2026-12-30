import test from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { createFrontendServer } from '../server.mjs';

async function listen(server, context) {
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  context.after(() => new Promise(resolve => { server.closeAllConnections(); server.close(resolve); }));
  return `http://127.0.0.1:${server.address().port}`;
}

test('serves HTML and ES modules but not project files', async context => {
  const url = await listen(createFrontendServer(), context);
  assert.match(await (await fetch(url)).text(), /Tu siguiente partida/);
  const module = await fetch(url + '/src/main.js');
  assert.match(module.headers.get('content-type'), /javascript/);
  assert.equal(module.status, 200);
  assert.equal((await fetch(url + '/package.json')).status, 404);
  assert.equal((await fetch(url + '/%2e%2e%2fserver.mjs')).status, 404);
});

test('proxy forwards method, path, JSON, status and response', async context => {
  const backend = createServer(async (request, response) => {
    const chunks = [];
    for await (const chunk of request) chunks.push(chunk);
    response.writeHead(request.method === 'POST' ? 201 : 200, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify({ method: request.method, path: request.url,
      body: chunks.length ? JSON.parse(Buffer.concat(chunks)) : null }));
  });
  const backendUrl = await listen(backend, context);
  const url = await listen(createFrontendServer({ backendUrl }), context);
  for (const method of ['POST', 'PUT']) {
    const path = method === 'POST' ? '/games' : '/games/game-1';
    const response = await fetch(url + '/api' + path, { method,
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ fen: 'position' }) });
    assert.equal(response.status, method === 'POST' ? 201 : 200);
    assert.deepEqual(await response.json(), { method, path, body: { fen: 'position' } });
  }
  const unusualPath = await fetch(url + '/api//example.com/test');
  assert.deepEqual(await unusualPath.json(), { method: 'GET', path: '//example.com/test', body: null });
});

test('proxy returns a readable error if backend is offline', async context => {
  const url = await listen(createFrontendServer({ backendUrl: 'http://127.0.0.1:1' }), context);
  const response = await fetch(url + '/api/games/missing');
  assert.equal(response.status, 502);
  assert.equal((await response.json()).error, 'CONNECTION_ERROR');
});
