import { FILES } from '../../../architecture/application/model/position.js';

const GLYPHS = { Pawn: '♟', Rook: '♜', Knight: '♞', Bishop: '♝', Queen: '♛', King: '♚' };
const NAMES = { Pawn: 'Peón', Rook: 'Torre', Knight: 'Caballo', Bishop: 'Alfil', Queen: 'Dama', King: 'Rey' };

export function pieceName(piece) {
  if (!piece) return 'Casilla vacía';
  return `${NAMES[piece.replace(/White|Black/, '')]} · ${piece.startsWith('White') ? 'blancas' : 'negras'}`;
}

export function squareAt(board, element) {
  const square = element?.closest('.square');
  return square && board.contains(square) ? square : null;
}

export class SquareView {
  constructor(options) { this.options = options; }

  render(file, rank, piece) {
    const coordinate = file + rank;
    const { selected, checkedKing, draggableColor } = this.options;
    const button = document.createElement('button');
    button.type = 'button';
    button.className = `square ${(FILES.indexOf(file) + rank) % 2 ? 'dark' : 'light'}`;
    button.dataset.square = coordinate;
    button.classList.toggle('selected', selected === coordinate);
    button.classList.toggle('in-check', checkedKing === coordinate);
    button.classList.toggle('can-drag', !!draggableColor && !!piece?.startsWith(draggableColor));
    button.setAttribute('aria-label', `${coordinate}: ${pieceName(piece)}${coordinate === checkedKing ? ' · En jaque' : ''}`);
    button.setAttribute('aria-pressed', String(selected === coordinate));
    if (piece) button.append(this.piece(piece));
    return button;
  }

  piece(piece) {
    const symbol = document.createElement('span');
    symbol.className = `piece ${piece.startsWith('White') ? 'white-piece' : 'black-piece'}`;
    symbol.textContent = GLYPHS[piece.replace(/White|Black/, '')];
    symbol.setAttribute('aria-hidden', 'true');
    return symbol;
  }

  label(button, value, className) {
    const label = document.createElement('span');
    label.className = `coordinate ${className}`;
    label.textContent = value;
    label.setAttribute('aria-hidden', 'true');
    button.append(label);
  }
}
