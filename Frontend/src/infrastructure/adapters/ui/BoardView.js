import { FILES } from '../../../architecture/application/model/position.js';
import { BoardDrag } from './BoardDrag.js';
import { SquareView, squareAt } from './SquareView.js';
export { pieceName } from './SquareView.js';

export class BoardView {
  constructor(element, onSelect, onMove, onDragStart) {
    this.element = element;
    this.onSelect = onSelect;
    this.drag = new BoardDrag(element, onMove, onDragStart);
    element.addEventListener('click', event => this.click(event));
  }

  click(event) {
    if (this.drag.consumeClick(event)) return;
    const square = squareAt(this.element, event.target);
    if (square && !square.disabled) this.onSelect(square.dataset.square);
  }

  cancelDrag() { this.drag.cancel(); }

  showSelection(selected) {
    this.element.querySelectorAll('.square').forEach(square => {
      const active = square.dataset.square === selected;
      square.classList.toggle('selected', active);
      square.setAttribute('aria-pressed', String(active));
    });
  }

  showDestinations(destinations) {
    const targets = new Set(destinations);
    this.element.querySelectorAll('.square').forEach(square => this.showDestination(square, targets));
  }

  showDestination(square, targets) {
    const possible = targets.has(square.dataset.square);
    square.classList.toggle('possible-move', possible);
    square.classList.toggle('possible-capture', possible && !!square.querySelector('.piece'));
    if (possible) square.setAttribute('aria-description', 'Destino posible de la pieza seleccionada');
    else square.removeAttribute('aria-description');
  }

  render(board, flipped, selected, draggableColor = null, destinations = [], checkedKing = null) {
    this.cancelDrag();
    const files = flipped ? [...FILES].reverse() : [...FILES];
    const ranks = flipped ? [1, 2, 3, 4, 5, 6, 7, 8] : [8, 7, 6, 5, 4, 3, 2, 1];
    const squares = new SquareView({ selected, draggableColor, checkedKing });
    this.element.replaceChildren();
    this.element.setAttribute('aria-label', `Tablero de ajedrez, ${flipped ? 'negras' : 'blancas'} abajo`);
    ranks.forEach((rank, row) => this.renderRow(board, rank, row, files, squares));
    this.showDestinations(destinations);
  }

  renderRow(board, rank, row, files, squares) {
    files.forEach((file, column) => {
      const button = squares.render(file, rank, board[file + rank]);
      if (column === 0) squares.label(button, rank, 'rank-label');
      if (row === 7) squares.label(button, file, 'file-label');
      this.element.append(button);
    });
  }
}
