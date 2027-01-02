import { isGameFinished } from './position.js';

export function hasActiveMatch(view) {
  return Boolean(view.match && (view.ratingPending || view.game.id !== view.match.gameId || !isGameFinished(view.game)));
}
