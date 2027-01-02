export const INITIAL_FEN = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
export const EXAMPLE_FEN = 'r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3';
export const FILES = 'abcdefgh';

export function isGameFinished(game) {
  return ['CHECKMATE', 'STALEMATE', 'RESIGNED', 'DRAW_AGREED'].includes(game.outcome?.status);
}

export const SYMBOLS = {
  WhitePawn: 'P', WhiteRook: 'R', WhiteKnight: 'N', WhiteBishop: 'B', WhiteQueen: 'Q', WhiteKing: 'K',
  BlackPawn: 'p', BlackRook: 'r', BlackKnight: 'n', BlackBishop: 'b', BlackQueen: 'q', BlackKing: 'k',
};

export function initialPosition() {
  const board = {};
  const backRank = ['Rook', 'Knight', 'Bishop', 'Queen', 'King', 'Bishop', 'Knight', 'Rook'];
  [...FILES].forEach((file, index) => {
    board[file + '1'] = 'White' + backRank[index];
    board[file + '2'] = 'WhitePawn';
    board[file + '7'] = 'BlackPawn';
    board[file + '8'] = 'Black' + backRank[index];
  });
  return { board, state: { turn: 'White', whiteKingSideCastling: true, whiteQueenSideCastling: true,
    blackKingSideCastling: true, blackQueenSideCastling: true, enPassantSquare: null,
    halfmoveClock: 0, fullmoveNumber: 1 } };
}

export function positionToFen({ board, state }) {
  const rows = [];
  for (let rank = 8; rank >= 1; rank--) {
    let empty = 0;
    let row = '';
    for (const file of FILES) {
      const piece = board[file + rank];
      if (!piece) { empty++; continue; }
      if (empty) { row += empty; empty = 0; }
      row += SYMBOLS[piece];
    }
    if (empty) row += empty;
    rows.push(row);
  }
  const castling = [state.whiteKingSideCastling ? 'K' : '', state.whiteQueenSideCastling ? 'Q' : '',
    state.blackKingSideCastling ? 'k' : '', state.blackQueenSideCastling ? 'q' : ''].join('') || '-';
  return `${rows.join('/')} ${state.turn === 'White' ? 'w' : 'b'} ${castling} ${state.enPassantSquare || '-'} ${state.halfmoveClock} ${state.fullmoveNumber}`;
}

export class GameServiceError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
