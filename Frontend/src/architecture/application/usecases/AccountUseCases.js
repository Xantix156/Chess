export class AccountUseCases {
  constructor(service) { this.service = service; }

  async register({ username, password, confirmation }) {
    const invalid = this.validate(username, password);
    if (invalid) return invalid;
    if (!password.trim() || [...password].length < 12 || [...password].length > 128) {
      return this.failure('Usa una contraseña de entre 12 y 128 caracteres.', 'password');
    }
    if (password !== confirmation) return this.failure('Las contraseñas no coinciden.', 'confirmation');
    return this.execute(() => this.service.register({ username, password }));
  }

  async login({ username, password }) {
    return this.validate(username, password) || this.execute(() => this.service.login({ username, password }));
  }

  async profile(accountId) {
    try { return { player: await this.service.profile(accountId), error: null }; }
    catch { return { player: null, error: { message: 'No se pudo cargar tu perfil de jugador. Vuelve a iniciar sesión.' } }; }
  }

  validate(username, password) {
    if (!username?.trim() || [...username.trim()].length > 50 || /[\u0000-\u001f\u007f-\u009f]/u.test(username)) {
      return this.failure('Introduce un nombre de entre 1 y 50 caracteres, sin saltos de línea.', 'username');
    }
    if (!password) return this.failure('Introduce tu contraseña.', 'password');
    return null;
  }

  async execute(operation) {
    try { return { account: await operation(), error: null }; }
    catch (error) {
      return { account: null, error: { code: error.code || 'CONNECTION_ERROR', message: error.message,
        field: error.code === 'USERNAME_ALREADY_EXISTS' ? 'username' : null } };
    }
  }

  failure(message, field) { return { account: null, error: { code: 'INVALID_INPUT', message, field } }; }
}
