import { positionFromFen } from './fen.js';
import { positionToFen, GameServiceError } from './position.js';

/** Local history cursor. Navigation never submits moves or changes the live game. */
export class GameReplay {
  constructor() {
    this.positions = [];
    this.index = 0;
  }

  get lastIndex() { return Math.max(0, this.positions.length - 1); }
  get reviewing() { return this.index < this.lastIndex; }
  get position() { return this.positions[this.index]; }

  reset(game, history = null) {
    const positions = history ? this.read(history, game) : [game.position];
    this.positions = positions;
    this.index = this.lastIndex;
  }

  canStep(direction) {
    const next = this.index + direction;
    return [-1, 1].includes(direction) && next >= 0 && next < this.positions.length;
  }

  step(direction) {
    if (!this.canStep(direction)) return false;
    this.index += direction;
    return true;
  }

  seek(index) {
    if (!Number.isInteger(index) || index < 0 || index >= this.positions.length) return false;
    this.index = index;
    return true;
  }

  read(history, game) {
    if (history.id !== game.id || !Array.isArray(history.events)) return this.invalid();
    const positions = [positionFromFen(history.initialFen), ...history.events.map(event => positionFromFen(event.fen))];
    if (positionToFen(positions.at(-1)) !== positionToFen(game.position)) return this.invalid();
    return positions;
  }

  invalid() {
    throw new GameServiceError('INVALID_RESPONSE', 'El historial no coincide con la partida. Pulsa Recargar.');
  }
}
