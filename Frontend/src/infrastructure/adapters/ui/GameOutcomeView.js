import { isGameFinished } from '../../../architecture/application/model/position.js';

export function describeOutcome(game) {
  const status = game.outcome?.status;
  const turn = game.position.state.turn === 'White' ? 'blancas' : 'negras';
  const finished = isGameFinished(game);
  switch (status) {
    case 'RESIGNED': return { finished, visible: true, tone: 'mate', icon: '⚑', label: 'Partida terminada',
      title: `Ganan las ${game.outcome.winner === 'White' ? 'blancas' : 'negras'}`,
      description: `Las ${game.outcome.winner === 'White' ? 'negras' : 'blancas'} se han rendido.` };
    case 'DRAW_AGREED': return { finished, visible: true, tone: 'draw', icon: '½', label: 'Partida terminada',
      title: 'Tablas por acuerdo', description: 'Ambos jugadores han aceptado terminar la partida en tablas.' };
    case 'CHECKMATE': return { finished, visible: true, tone: 'mate', icon: '♚', label: 'Partida terminada',
      title: `Ganan las ${game.outcome.winner === 'White' ? 'blancas' : 'negras'}`,
      description: `Jaque mate. Las ${turn} no pueden proteger a su rey.` };
    case 'STALEMATE': return { finished, visible: true, tone: 'draw', icon: '½', label: 'Partida terminada',
      title: 'Tablas por ahogado', description: `Las ${turn} no tienen movimientos legales y su rey no está en jaque.` };
    case 'CHECK': return { finished, visible: true, tone: 'check', icon: '!', label: 'Rey en peligro',
      title: `Jaque a las ${turn}`, description: 'Protege a tu rey para continuar la partida.' };
    case 'UNPLAYABLE': return { finished, visible: true, tone: 'check', icon: '!', label: 'Editor de posición',
      title: 'Posición no jugable', description: 'Para jugar debe haber exactamente un rey de cada color.' };
    default: return { finished, visible: false };
  }
}
