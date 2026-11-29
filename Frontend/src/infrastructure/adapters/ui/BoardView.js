import { FILES } from '../../../architecture/application/model/position.js';

const GLYPHS = { Pawn: '♟', Rook: '♜', Knight: '♞', Bishop: '♝', Queen: '♛', King: '♚' };
const NAMES = { Pawn: 'Peón', Rook: 'Torre', Knight: 'Caballo', Bishop: 'Alfil', Queen: 'Dama', King: 'Rey' };

export function pieceName(piece) {
  if (!piece) return 'Casilla vacía';
  return `${NAMES[piece.replace(/White|Black/, '')]} · ${piece.startsWith('White') ? 'blancas' : 'negras'}`;
}

export class BoardView {
  constructor(element, onSelect) { this.element = element; this.onSelect = onSelect; }

  render(board, flipped, selected) {
    const files = [...FILES];
    const ranks = [8, 7, 6, 5, 4, 3, 2, 1];
    if (flipped) { files.reverse(); ranks.reverse(); }
    this.element.replaceChildren();
    this.element.setAttribute('aria-label', `Tablero de ajedrez, ${flipped ? 'negras' : 'blancas'} abajo`);
    ranks.forEach((rank, row) => files.forEach((file, column) => {
      const coordinate = file + rank;
      const piece = board[coordinate];
      const button = document.createElement('button');
      button.type = 'button';
      button.className = `square ${(FILES.indexOf(file) + rank) % 2 ? 'dark' : 'light'}${selected === coordinate ? ' selected' : ''}`;
      button.dataset.square = coordinate;
      button.setAttribute('aria-label', `${coordinate}: ${pieceName(piece)}`);
      button.setAttribute('aria-pressed', String(selected === coordinate));
      if (piece) {
        const symbol = document.createElement('span');
        symbol.className = `piece ${piece.startsWith('White') ? 'white-piece' : 'black-piece'}`;
        symbol.textContent = GLYPHS[piece.replace(/White|Black/, '')];
        symbol.setAttribute('aria-hidden', 'true');
        button.append(symbol);
      }
      for (const [show, label, className] of [[column === 0, rank, 'rank-label'], [row === 7, file, 'file-label']]) {
        if (!show) continue;
        const span = document.createElement('span');
        span.className = `coordinate ${className}`;
        span.textContent = label;
        span.setAttribute('aria-hidden', 'true');
        button.append(span);
      }
      button.addEventListener('click', () => this.onSelect(coordinate));
      this.element.append(button);
    }));
  }
}
