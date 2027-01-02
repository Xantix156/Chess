export class AccountForm {
  constructor(dialog) {
    this.dialog = dialog;
    this.form = dialog.querySelector('#account-form');
    this.mode = 'login';
  }

  get(name) { return this.dialog.querySelector(`#account-${name}`); }
  credentials() { return Object.fromEntries(['username', 'password', 'confirmation'].map(name => [name, this.get(name).value])); }
  clearPasswords() { for (const name of ['password', 'confirmation']) { this.get(name).value = ''; this.get(name).type = 'password'; } }

  setMode(mode) {
    this.mode = mode;
    const registering = mode === 'register';
    this.form.hidden = false;
    this.get('success').hidden = true;
    this.get('tabs').hidden = false;
    this.get('title').textContent = registering ? 'Tu primera gran jugada.' : 'Qué bueno verte.';
    this.get('description').textContent = registering ? 'Crea tu cuenta y empieza con tu propio nombre.' : 'Introduce tus credenciales para comprobar tu acceso.';
    this.get('submit-label').textContent = registering ? 'Crear mi cuenta' : 'Iniciar sesión';
    this.get('password').autocomplete = registering ? 'new-password' : 'current-password';
    this.get('password-help').hidden = this.get('confirmation-field').hidden = !registering;
    this.get('confirmation').disabled = !registering;
    this.get('panel').setAttribute('aria-labelledby', `account-${mode}-tab`);
    for (const tab of this.dialog.querySelectorAll('[data-account-mode]')) {
      const active = tab.dataset.accountMode === mode;
      tab.setAttribute('aria-selected', String(active)); tab.tabIndex = active ? 0 : -1;
    }
    this.clearPasswords();
    this.get('show-password').textContent = 'Mostrar';
    this.get('show-password').setAttribute('aria-pressed', 'false');
    this.get('show-password').setAttribute('aria-label', 'Mostrar contraseña');
    this.message('');
  }

  busy(active) {
    this.form.setAttribute('aria-busy', String(active));
    for (const element of this.dialog.querySelectorAll('input, button')) element.disabled = active;
    if (!active) this.get('confirmation').disabled = this.mode !== 'register';
    this.get('submit-label').textContent = active ? 'Un momento…' : this.mode === 'register' ? 'Crear mi cuenta' : 'Iniciar sesión';
  }

  message(text, kind = 'info', field = null) {
    this.get('feedback').textContent = text;
    this.get('feedback').className = `account-feedback ${kind}`;
    for (const input of this.form.querySelectorAll('input')) input.removeAttribute('aria-invalid');
    if (field) { this.get(field).setAttribute('aria-invalid', 'true'); this.get(field).focus(); }
  }

  togglePassword() {
    const visible = this.get('password').type === 'password';
    for (const name of ['password', 'confirmation']) this.get(name).type = visible ? 'text' : 'password';
    this.get('show-password').textContent = visible ? 'Ocultar' : 'Mostrar';
    this.get('show-password').setAttribute('aria-label', visible ? 'Ocultar contraseña' : 'Mostrar contraseña');
    this.get('show-password').setAttribute('aria-pressed', String(visible));
  }
}
