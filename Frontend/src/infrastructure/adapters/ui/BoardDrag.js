import { squareAt } from './SquareView.js';

export class BoardDrag {
  constructor(element, onMove, onDragStart) {
    this.element = element;
    this.onMove = onMove;
    this.onDragStart = onDragStart;
    this.drag = null;
    this.suppressClick = false;
    this.listen();
  }

  listen() {
    this.element.addEventListener('pointerdown', event => this.start(event));
    this.element.addEventListener('lostpointercapture', () => this.cancel());
    this.element.addEventListener('dragstart', event => event.preventDefault());
    document.addEventListener('pointermove', event => this.move(event), { passive: false });
    document.addEventListener('pointerup', event => this.finish(event));
    document.addEventListener('pointercancel', () => this.cancel());
    document.addEventListener('keydown', event => { if (event.key === 'Escape') this.cancel(); });
  }

  consumeClick(event) {
    if (!this.suppressClick || event.detail === 0) return false;
    this.suppressClick = false;
    event.preventDefault();
    event.stopPropagation();
    return true;
  }

  start(event) {
    if (!event.isPrimary || event.button !== 0) return;
    this.suppressClick = false;
    const source = squareAt(this.element, event.target);
    if (!source?.classList.contains('can-drag') || source.disabled) return;
    this.drag = { pointerId: event.pointerId, source, x: event.clientX, y: event.clientY, active: false };
  }

  move(event) {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;
    if (drag.source.disabled) { this.cancel(); return; }
    if (!drag.active && !this.activate(event)) return;
    event.preventDefault();
    drag.preview.style.left = `${event.clientX}px`;
    drag.preview.style.top = `${event.clientY}px`;
    this.showTarget(event);
  }

  activate(event) {
    const drag = this.drag;
    if (Math.hypot(event.clientX - drag.x, event.clientY - drag.y) < 6) return false;
    drag.active = true;
    this.suppressClick = true;
    this.element.setPointerCapture(event.pointerId);
    drag.preview = this.preview(drag.source);
    drag.source.classList.add('dragging');
    this.element.classList.add('is-dragging');
    this.onDragStart(drag.source.dataset.square);
    return true;
  }

  preview(source) {
    const symbol = source.querySelector('.piece');
    const bounds = source.getBoundingClientRect();
    const preview = symbol.cloneNode(true);
    preview.classList.add('drag-preview');
    preview.style.width = `${bounds.width}px`;
    preview.style.height = `${bounds.height}px`;
    preview.style.fontSize = getComputedStyle(symbol).fontSize;
    document.body.append(preview);
    return preview;
  }

  showTarget(event) {
    this.drag.target?.classList.remove('drop-target');
    this.drag.target = squareAt(this.element, document.elementFromPoint(event.clientX, event.clientY));
    if (this.drag.target !== this.drag.source) this.drag.target?.classList.add('drop-target');
  }

  finish(event) {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;
    const target = squareAt(this.element, document.elementFromPoint(event.clientX, event.clientY));
    const from = drag.source.dataset.square;
    const to = target?.dataset.square;
    this.cancel();
    if (!drag.active) return;
    event.preventDefault();
    if (to && to !== from && !target.disabled) this.onMove(from, to);
  }

  cancel() {
    const drag = this.drag;
    if (!drag) return;
    this.drag = null;
    drag.preview?.remove();
    drag.source.classList.remove('dragging');
    this.element.classList.remove('is-dragging');
    drag.target?.classList.remove('drop-target');
    if (this.element.hasPointerCapture(drag.pointerId)) this.element.releasePointerCapture(drag.pointerId);
  }
}
