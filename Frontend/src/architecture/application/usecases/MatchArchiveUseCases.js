export class MatchArchiveUseCases {
  constructor(service) { this.service = service; }

  async search(filters = {}, page = 1) {
    const name = (filters.name || '').trim(), date = filters.date || '';
    if ([...name].length > 50 || (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) || !Number.isInteger(page) || page < 1) {
      return { result: null, error: { message: 'Revisa el nombre y la fecha de búsqueda.' } };
    }
    try { return { result: await this.service.search({ name, date }, page), error: null }; }
    catch (error) { return { result: null, error: { message: error.message } }; }
  }
}
