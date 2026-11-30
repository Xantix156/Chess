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
    const dialog = this.dialog;
    target.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    dialog.returnValue = '';
    dialog.dataset.color = color;
    dialog.querySelectorAll('.promotion-piece').forEach(piece => {
      piece.classList.toggle('white-piece', color === 'White');
      piece.classList.toggle('black-piece', color === 'Black');
    });
    const position = () => {
      const bounds = target.getBoundingClientRect();
      const cellSize = Math.max(44, Math.min(80, bounds.width));
      dialog.style.setProperty('--promotion-size', `${cellSize}px`);
      const placement = promotionMenuPosition(bounds, target.closest('.chessboard').getBoundingClientRect(),
        { width: dialog.offsetWidth, height: dialog.offsetHeight, cellSize },
        { width: document.documentElement.clientWidth, height: window.innerHeight });
      dialog.dataset.direction = placement.direction;
      dialog.style.left = `${placement.left}px`;
      dialog.style.top = `${placement.top}px`;
    };
    const outside = event => {
      if (event.target !== dialog) return;
      const bounds = dialog.getBoundingClientRect();
      if (event.clientX < bounds.left || event.clientX > bounds.right
          || event.clientY < bounds.top || event.clientY > bounds.bottom) dialog.close('cancel');
    };
    return new Promise(resolve => {
      dialog.addEventListener('close', () => {
        window.removeEventListener('resize', position);
        window.removeEventListener('scroll', position, true);
        dialog.removeEventListener('click', outside);
        target.focus({ preventScroll: true });
        resolve(CHOICES.includes(dialog.returnValue) ? dialog.returnValue : null);
      }, { once: true });
      dialog.addEventListener('click', outside);
      dialog.style.visibility = 'hidden';
      dialog.showModal();
      position();
      dialog.style.visibility = '';
      window.addEventListener('resize', position);
      window.addEventListener('scroll', position, true);
      dialog.querySelector('[value="Queen"]').focus({ preventScroll: true });
    });
  }
}
