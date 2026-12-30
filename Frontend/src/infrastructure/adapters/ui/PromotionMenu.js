const CHOICES = ['Queen', 'Rook', 'Bishop', 'Knight'];

export function promotionMenuPosition(target, board, menu, viewport) {
  const direction = target.top + target.height / 2 > board.top + board.height / 2 ? 'up' : 'down';
  const left = target.left + target.width / 2 - menu.width / 2;
  const queenEdge = target.top + target.height / 2 + (direction === 'up' ? 1 : -1) * menu.cellSize / 2;
  const top = direction === 'up' ? queenEdge + 4 - menu.height : queenEdge - 4;
  const fit = (value, limit, size) => Math.max(8, Math.min(value, limit - size - 8));
  return { direction, left: fit(left, viewport.width, menu.width), top: fit(top, viewport.height, menu.height) };
}

export class PromotionMenu {
  constructor(dialog) { this.dialog = dialog; }

  choose(target, color) {
    this.prepare(target, color);
    const position = () => this.position(target);
    const outside = event => this.cancelOutside(event);
    return new Promise(resolve => {
      this.listen(target, position, outside, resolve);
      this.show(position);
    });
  }

  prepare(target, color) {
    target.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    this.dialog.returnValue = '';
    this.dialog.dataset.color = color;
    this.dialog.querySelectorAll('.promotion-piece').forEach(piece => {
      piece.classList.toggle('white-piece', color === 'White');
      piece.classList.toggle('black-piece', color === 'Black');
    });
  }

  position(target) {
    const bounds = target.getBoundingClientRect();
    const cellSize = Math.max(44, Math.min(80, bounds.width));
    this.dialog.style.setProperty('--promotion-size', `${cellSize}px`);
    const placement = promotionMenuPosition(bounds, target.closest('.chessboard').getBoundingClientRect(),
      { width: this.dialog.offsetWidth, height: this.dialog.offsetHeight, cellSize },
      { width: document.documentElement.clientWidth, height: window.innerHeight });
    this.dialog.dataset.direction = placement.direction;
    this.dialog.style.left = `${placement.left}px`;
    this.dialog.style.top = `${placement.top}px`;
  }

  cancelOutside(event) {
    if (event.target !== this.dialog) return;
    const bounds = this.dialog.getBoundingClientRect();
    if (event.clientX < bounds.left || event.clientX > bounds.right
        || event.clientY < bounds.top || event.clientY > bounds.bottom) this.dialog.close('cancel');
  }

  listen(target, position, outside, resolve) {
    this.dialog.addEventListener('close', () => {
      this.cleanup(position, outside);
      target.focus({ preventScroll: true });
      resolve(CHOICES.includes(this.dialog.returnValue) ? this.dialog.returnValue : null);
    }, { once: true });
    this.dialog.addEventListener('click', outside);
  }

  cleanup(position, outside) {
    window.removeEventListener('resize', position);
    window.removeEventListener('scroll', position, true);
    this.dialog.removeEventListener('click', outside);
  }

  show(position) {
    this.dialog.style.visibility = 'hidden';
    this.dialog.showModal();
    position();
    this.dialog.style.visibility = '';
    window.addEventListener('resize', position);
    window.addEventListener('scroll', position, true);
    this.dialog.querySelector('[value="Queen"]').focus({ preventScroll: true });
  }
}
