import { AccountService } from '../../architecture/application/ports/AccountService.js';

const messages = {
  USERNAME_ALREADY_EXISTS: 'Ese nombre ya está registrado. Elige otro o inicia sesión.',
  INVALID_CREDENTIALS: 'El nombre o la contraseña no son correctos.',
  INVALID_INPUT: 'Revisa tu nombre y contraseña e inténtalo de nuevo.',
  TOO_MANY_REQUESTS: 'Demasiados intentos. Espera un minuto antes de volver a probar.',
  CONNECTION_ERROR: 'No se pudo conectar con el servicio de cuentas. Inténtalo de nuevo.',
};

export class HttpAccountService extends AccountService {
  constructor(baseUrl = accountServiceUrl(), fetcher = globalThis.fetch.bind(globalThis)) {
    super(); this.baseUrl = baseUrl; this.fetcher = fetcher;
  }

  register(credentials) { return this.request('/register', credentials); }
  login(credentials) { return this.request('/login', credentials); }

  async request(path, credentials) {
    let response;
    try {
      response = await this.fetcher(this.baseUrl + path, { method: 'POST', cache: 'no-store', credentials: 'omit',
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: JSON.stringify(credentials), signal: AbortSignal.timeout(9000) });
    } catch { throw this.error('CONNECTION_ERROR'); }
    const data = await response.json().catch(() => null);
    if (!response.ok) throw this.error(data?.error || (response.status === 429 ? 'TOO_MANY_REQUESTS' : 'HTTP_ERROR'));
    if (!data?.id || typeof data.username !== 'string') throw this.error('INVALID_RESPONSE');
    return { id: data.id, username: data.username };
  }

  error(code) {
    return Object.assign(new Error(messages[code] || 'No se pudo completar la operación. Inténtalo de nuevo.'), { code });
  }
}

export function accountServiceUrl(pageUrl = globalThis.location?.href || 'http://127.0.0.1:7070/',
  configuredUrl = globalThis.document?.querySelector('meta[name="players-service-url"]')?.content) {
  if (configuredUrl?.trim()) return new URL(configuredUrl, pageUrl).toString();
  const service = new URL('/api/accounts', pageUrl);
  service.port = '7071';
  return service.toString();
}
