const element = selector => document.querySelector(selector);
const dateLabel = value => new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium', timeZone: 'UTC' }).format(new Date(value));

export class MatchArchivePanel {
  constructor(useCases, replay) { this.useCases = useCases; this.replay = replay; this.page = 1; this.version = 0; }

  start() {
    element('#archive-search-form').addEventListener('submit', event => { event.preventDefault(); this.search(1, true); });
    element('#archive-clear').addEventListener('click', () => { element('#archive-search-form').reset(); this.search(1, true); });
    element('#archive-page-prev').addEventListener('click', () => this.search(this.page - 1));
    element('#archive-page-next').addEventListener('click', () => this.search(this.page + 1));
    this.search(1);
  }

  async search(page, fresh = false) {
    const version = ++this.version;
    this.busy(true); element('#archive-search-status').textContent = 'Buscando partidas finalizadas…';
    if (fresh || !this.filters) this.filters = { name: element('#archive-name').value, date: element('#archive-date').value };
    const result = await this.useCases.search(this.filters, page);
    if (version !== this.version) return;
    this.busy(false);
    if (result.error) { this.error(result.error.message); return; }
    this.page = result.result.page; this.render(result.result);
  }

  busy(value) {
    element('#archive-search-form').setAttribute('aria-busy', String(value));
    for (const id of ['archive-search-submit', 'archive-clear', 'archive-page-prev', 'archive-page-next']) element(`#${id}`).disabled = value;
  }

  error(message) {
    element('#archive-results').replaceChildren(); element('#archive-pagination').hidden = true;
    element('#archive-search-status').textContent = message;
  }

  render(result) {
    const results = element('#archive-results'); results.replaceChildren();
    result.matches.forEach(entry => results.append(this.card(entry)));
    const count = `${result.total} ${result.total === 1 ? 'partida encontrada' : 'partidas encontradas'}.`;
    element('#archive-search-status').textContent = result.incomplete ? `${count} Algunas partidas recientes no pudieron comprobarse. Inténtalo de nuevo.`
      : result.total ? count : 'No hay partidas finalizadas con estos filtros.';
    element('#archive-pagination').hidden = result.total <= result.pageSize;
    element('#archive-page-label').textContent = `${result.page} / ${Math.max(1, Math.ceil(result.total / result.pageSize))}`;
    element('#archive-page-prev').disabled = result.page <= 1;
    element('#archive-page-next').disabled = result.page * result.pageSize >= result.total;
  }

  card(entry) {
    const button = document.createElement('button'); button.type = 'button'; button.className = 'archive-result';
    const players = document.createElement('strong'); players.textContent = `${entry.white.name} · ${entry.black.name}`;
    const details = document.createElement('span'); details.textContent = `${dateLabel(entry.createdAt)} · ${entry.result}`;
    const action = document.createElement('small'); action.textContent = 'Ver movimientos ↗';
    button.append(players, details, action); button.addEventListener('click', () => this.replay.open(entry));
    return button;
  }
}
