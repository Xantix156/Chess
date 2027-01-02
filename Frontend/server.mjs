import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { dirname, resolve, relative, extname } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = dirname(fileURLToPath(import.meta.url));
const types = { '.html': 'text/html', '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml' };

export function createFrontendServer({ backendUrl = 'http://127.0.0.1:7070' } = {}) {
  return createServer(async (request, response) => {
    try {
      const url = new URL(request.url, 'http://localhost');
      if (url.pathname.startsWith('/api/')) {
        const chunks = [];
        let length = 0;
        for await (const chunk of request) {
          length += chunk.length;
          if (length > 65536) { response.writeHead(413).end(); return; }
          chunks.push(chunk);
        }
        try {
          const target = new URL(backendUrl);
          target.pathname = url.pathname.slice(4);
          target.search = url.search;
          const upstream = await fetch(target, {
            method: request.method,
            headers: { Accept: 'application/json', 'Content-Type': request.headers['content-type'] || 'application/json' },
            ...(request.method === 'POST' ? { body: Buffer.concat(chunks) } : {}),
            signal: AbortSignal.timeout(6000), redirect: 'manual',
          });
          const headers = { 'Content-Type': upstream.headers.get('content-type') || 'application/json' };
          for (const header of ['cache-control', 'retry-after']) {
            if (upstream.headers.has(header)) headers[header] = upstream.headers.get(header);
          }
          if (upstream.headers.has('location')) headers.Location = '/api' + upstream.headers.get('location');
          response.writeHead(upstream.status, headers).end(Buffer.from(await upstream.arrayBuffer()));
        } catch {
          response.writeHead(502, { 'Content-Type': 'application/json' }).end(JSON.stringify({ error: 'CONNECTION_ERROR',
            message: 'No se pudo conectar. Comprueba que Game Service está en marcha.' }));
        }
        return;
      }
      if (!['GET', 'HEAD'].includes(request.method)) { response.writeHead(405).end(); return; }
      const pathname = decodeURIComponent(url.pathname === '/' ? '/index.html' : url.pathname);
      const file = resolve(root, '.' + pathname);
      if (relative(root, file).startsWith('..') || !types[extname(file)]
          || !(pathname === '/index.html' || pathname === '/styles.css' || pathname.startsWith('/src/'))) {
        response.writeHead(404).end('Not found'); return;
      }
      const content = await readFile(file);
      response.writeHead(200, { 'Content-Type': types[extname(file)] + '; charset=utf-8', 'Cache-Control': 'no-store' })
        .end(request.method === 'HEAD' ? undefined : content);
    } catch (error) {
      response.writeHead(error.code === 'ENOENT' ? 404 : 400).end('Not found');
    }
  });
}

if (process.argv[1] && pathToFileURL(resolve(process.argv[1])).href === import.meta.url) {
  const server = createFrontendServer({ backendUrl: process.env.GAME_API_URL || 'http://127.0.0.1:7070' });
  const host = process.env.FRONTEND_HOST || '127.0.0.1';
  server.on('error', error => { console.error(error.message); process.exitCode = 1; });
  server.listen(Number(process.env.FRONTEND_PORT || 5173), host,
    () => console.log(`Frontend: http://${host}:${server.address().port}`));
  for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => server.close());
}
