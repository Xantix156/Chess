import { GameUseCases } from './architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from './infrastructure/adapters/HttpGameService.js';
import { GameView } from './infrastructure/adapters/ui/GameView.js';

new GameView(new GameUseCases(new HttpGameService())).start();
