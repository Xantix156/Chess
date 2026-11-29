/** Interaccion de seleccion. La legalidad de la jugada la decide el backend. */
export function selectSquare(game, selected, square) {
  if (!game.id) return { selected: square, message: 'Crea o abre una partida para mover las piezas.' };
  if (selected === square) return { selected: null, message: 'Selecciona una pieza del turno actual.' };
  const piece = game.position.board[square];
  if (piece?.startsWith(game.position.state.turn)) {
    return { selected: square, message: `Origen ${square}. Selecciona ahora la casilla de destino.` };
  }
  if (selected) return { selected, move: { from: selected, to: square } };
  return { selected: null, message: 'Selecciona una pieza del turno actual.' };
}
