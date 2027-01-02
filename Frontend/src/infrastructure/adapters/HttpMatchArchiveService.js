import { MatchArchiveService } from '../../architecture/application/ports/MatchArchiveService.js';
import { HttpMatchmakingService } from './HttpMatchmakingService.js';

export class HttpMatchArchiveService extends MatchArchiveService {
  constructor(client = new HttpMatchmakingService()) { super(); this.client = client; }

  async search({ name, date }, page) {
    const query = new URLSearchParams({ page: String(page) });
    if (name) query.set('name', name);
    if (date) query.set('date', date);
    const result = await this.client.request(`/matches/finished?${query}`);
    if (!Array.isArray(result.matches) || !Number.isInteger(result.total) || !Number.isInteger(result.pageSize) || result.pageSize < 1) {
      throw new Error('No se pudo leer el listado de partidas.');
    }
    return result;
  }
}
