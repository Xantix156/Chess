import { FILES, SYMBOLS, GameServiceError } from './position.js';

const PIECES = Object.fromEntries(Object.entries(SYMBOLS).map(([piece, symbol]) => [symbol, piece]));
const invalid = () => { throw new GameServiceError('INVALID_RESPONSE', 'El historial contiene una posición que no se puede leer.'); };

export function positionFromFen(fen) {
  if (typeof fen !== 'string') return invalid();
  const fields = fen.trim().split(/\s+/);
  if (fields.length !== 6) return invalid();
  return { board: boardFromFen(fields[0]), state: stateFromFen(fields) };
}

function boardFromFen(value) {
  const ranks = value.split('/');
  if (ranks.length !== 8) return invalid();
  return Object.assign({}, ...ranks.map((rank, index) => rankFromFen(rank, 8 - index)));
}

function rankFromFen(value, rank) {
  const board = {};
  let file = 0;
  for (const symbol of value) {
    if (/^[1-8]$/.test(symbol)) file += Number(symbol);
    else {
      if (!PIECES[symbol] || file >= 8) return invalid();
      board[FILES[file++]+rank] = PIECES[symbol];
    }
  }
  if (file !== 8) return invalid();
  return board;
}

function stateFromFen([, turn, castling, enPassant, halfmove, fullmove]) {
  if (!/^[wb]$/.test(turn) || !/^(?:-|K?Q?k?q?)$/.test(castling)
      || !/^(?:-|[a-h][1-8])$/.test(enPassant) || !/^\d+$/.test(halfmove) || !/^\d+$/.test(fullmove)) return invalid();
  return { turn: turn === 'w' ? 'White' : 'Black',
    whiteKingSideCastling: castling.includes('K'), whiteQueenSideCastling: castling.includes('Q'),
    blackKingSideCastling: castling.includes('k'), blackQueenSideCastling: castling.includes('q'),
    enPassantSquare: enPassant === '-' ? null : enPassant,
    halfmoveClock: Number(halfmove), fullmoveNumber: Number(fullmove) };
}
