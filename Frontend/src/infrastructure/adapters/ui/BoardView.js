import { FILES } from '../../../architecture/application/model/position.js';

const GLYPHS = { Pawn: '♟', Rook: '♜', Knight: '♞', Bishop: '♝', Queen: '♛', King: '♚' };
const NAMES = { Pawn: 'Peón', Rook: 'Torre', Knight: 'Caballo', Bishop: 'Alfil', Queen: 'Dama', King: 'Rey' };

export function pieceName(piece) {
  if (!piece) return 'Casilla vacía';
  return `${NAMES[piece.replace(/White|Black/, '')]} · ${piece.startsWith('White') ? 'blancas' : 'negras'}`;
}

export class BoardView {
  constructor(element, onSelect, onMove, onDragStart) {
    this.element = element;
    this.onSelect = onSelect;
    this.onMove = onMove;
    this.onDragStart = onDragStart;
    this.drag = null;
    this.suppressClick = false;
    element.addEventListener('pointerdown', event => this.startDrag(event));
    document.addEventListener('pointermove', event => this.moveDrag(event), { passive: false });
    document.addEventListener('pointerup', event => this.finishDrag(event));
    document.addEventListener('pointercancel', () => this.cancelDrag());
    element.addEventListener('lostpointercapture', () => this.cancelDrag());
    document.addEventListener('keydown', event => {
      if (event.key === 'Escape') this.cancelDrag();
    });
    element.addEventListener('dragstart', event => event.preventDefault());
    element.addEventListener('click', event => {
      if (this.suppressClick && event.detail !== 0) {
        this.suppressClick = false;
        event.preventDefault();
        event.stopPropagation();
        return;
      }
      const square = this.squareAt(event.target);
      if (square && !square.disabled) this.onSelect(square.dataset.square);
    });
  }

  squareAt(element) {
    const square = element?.closest('.square');
    return square && this.element.contains(square) ? square : null;
  }

  startDrag(event) {
    if (!event.isPrimary || event.button !== 0) return;
    this.suppressClick = false;
    const square = this.squareAt(event.target);
    if (!square?.classList.contains('can-drag') || square.disabled) return;
    this.drag = { pointerId: event.pointerId, source: square, x: event.clientX, y: event.clientY, active: false };
  }

  moveDrag(event) {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;
    if (drag.source.disabled) { this.cancelDrag(); return; }
    if (!drag.active) {
      if (Math.hypot(event.clientX - drag.x, event.clientY - drag.y) < 6) return;
      drag.active = true;
      this.suppressClick = true;
      this.element.setPointerCapture(event.pointerId);
      const symbol = drag.source.querySelector('.piece');
      const bounds = drag.source.getBoundingClientRect();
      drag.preview = symbol.cloneNode(true);
      drag.preview.classList.add('drag-preview');
      drag.preview.style.width = `${bounds.width}px`;
      drag.preview.style.height = `${bounds.height}px`;
      drag.preview.style.fontSize = getComputedStyle(symbol).fontSize;
      document.body.append(drag.preview);
      drag.source.classList.add('dragging');
      this.element.classList.add('is-dragging');
      this.onDragStart(drag.source.dataset.square);
    }
    event.preventDefault();
    drag.preview.style.left = `${event.clientX}px`;
    drag.preview.style.top = `${event.clientY}px`;
    drag.target?.classList.remove('drop-target');
    drag.target = this.squareAt(document.elementFromPoint(event.clientX, event.clientY));
    if (drag.target !== drag.source) drag.target?.classList.add('drop-target');
  }

  finishDrag(event) {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;
    const target = this.squareAt(document.elementFromPoint(event.clientX, event.clientY));
    const from = drag.source.dataset.square;
    const to = target?.dataset.square;
    const active = drag.active;
    this.cancelDrag();
    if (!active) return;
    event.preventDefault();
    if (to && to !== from && !target.disabled) this.onMove(from, to);
  }

  cancelDrag() {
    const drag = this.drag;
    if (!drag) return;
    this.drag = null;
    drag.preview?.remove();
    drag.source.classList.remove('dragging');
    this.element.classList.remove('is-dragging');
    drag.target?.classList.remove('drop-target');
    if (this.element.hasPointerCapture(drag.pointerId)) this.element.releasePointerCapture(drag.pointerId);
  }

  showSelection(selected) {
    this.element.querySelectorAll('.square').forEach(square => {
      const active = square.dataset.square === selected;
      square.classList.toggle('selected', active);
      square.setAttribute('aria-pressed', String(active));
    });
  }

  showDestinations(destinations) {
    const targets = new Set(destinations);
    this.element.querySelectorAll('.square').forEach(square => {
      const possible = targets.has(square.dataset.square);
      square.classList.toggle('possible-move', possible);
      square.classList.toggle('possible-capture', possible && !!square.querySelector('.piece'));
      if (possible) square.setAttribute('aria-description', 'Destino posible de la pieza seleccionada');
      else square.removeAttribute('aria-description');
    });
  }

  render(board, flipped, selected, draggableColor = null, destinations = [], checkedKing = null) {
    this.cancelDrag();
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
      button.setAttribute('aria-label', `${coordinate}: ${pieceName(piece)}${coordinate === checkedKing ? ' · En jaque' : ''}`);
      if (coordinate === checkedKing) button.classList.add('in-check');
      button.setAttribute('aria-pressed', String(selected === coordinate));
      if (draggableColor && piece?.startsWith(draggableColor)) button.classList.add('can-drag');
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
      this.element.append(button);
    }));
    this.showDestinations(destinations);
  }
}
