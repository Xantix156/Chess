import { AccountForm } from './AccountForm.js';

export class AccountDialog {
  constructor(useCases, dialog = document.querySelector('#account-dialog')) {
    this.useCases = useCases; this.dialog = dialog; this.form = new AccountForm(dialog); this.busy = false;
    this.account = null; this.onLogin = () => {};
  }

  start() {
    for (const button of document.querySelectorAll('[data-account-open]')) button.addEventListener('click', () => this.open(button.dataset.accountOpen));
    for (const tab of this.dialog.querySelectorAll('[data-account-mode]')) {
      tab.addEventListener('click', () => this.form.setMode(tab.dataset.accountMode));
      tab.addEventListener('keydown', event => this.navigateTabs(event, tab));
    }
    this.form.form.addEventListener('submit', event => { event.preventDefault(); this.submit(); });
    this.form.get('show-password').addEventListener('click', () => this.form.togglePassword());
    for (const name of ['close', 'return']) this.form.get(name).addEventListener('click', () => this.dialog.close());
    this.dialog.addEventListener('cancel', event => { if (this.busy) event.preventDefault(); });
    this.dialog.addEventListener('close', () => this.form.clearPasswords());
  }

  open(mode) {
    this.form.setMode(mode);
    this.dialog.showModal();
    this.form.get('username').focus();
  }

  navigateTabs(event, tab) {
    if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
    event.preventDefault();
    const mode = event.key === 'Home' ? 'login' : event.key === 'End' ? 'register' : tab.dataset.accountMode === 'login' ? 'register' : 'login';
    this.form.setMode(mode); this.form.get(`${mode}-tab`).focus();
  }

  async submit() {
    if (this.busy) return;
    this.busy = true;
    const mode = this.form.mode;
    const credentials = this.form.credentials();
    this.form.busy(true);
    this.form.message(mode === 'register' ? 'Creando tu cuenta…' : 'Comprobando tus credenciales…');
    try {
      const result = await this.useCases[mode](credentials);
      this.form.busy(false);
      this.accept(result, mode);
    }
    finally { this.busy = false; this.form.busy(false); }
  }

  accept(result, mode) {
    if (result.error) {
      this.form.message(result.error.message, 'error', result.error.field);
      return;
    }
    this.form.clearPasswords();
    this.form.get('username').value = result.account.username;
    if (mode === 'register') {
      this.form.setMode('login');
      this.form.message('Cuenta creada. Ahora introduce tu contraseña para iniciar sesión.', 'success');
      this.form.get('password').focus();
    } else this.verified(result.account);
  }

  verified(account) {
    this.account = account;
    this.showPlayer(null);
    this.form.form.hidden = this.form.get('tabs').hidden = true;
    this.form.get('success').hidden = false;
    this.form.get('title').textContent = 'Tu acceso, comprobado.';
    this.form.get('description').textContent = 'Todo listo para tu siguiente movimiento.';
    this.form.get('success-name').textContent = account.username;
    document.querySelector('#account-card-title').textContent = account.username;
    document.querySelector('#account-card-description').textContent = 'Credenciales comprobadas. Puedes seguir explorando el tablero.';
    document.querySelector('#account-verified').hidden = false;
    document.querySelector('#account-trigger-label').textContent = account.username;
    this.form.get('return').focus();
    this.onLogin(account);
  }

  showPlayer(player) {
    const elo = document.querySelector('#account-card-elo');
    elo.hidden = !player;
    elo.textContent = player ? `${player.elo} elo` : '';
  }
}
