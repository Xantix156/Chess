import { GameUseCases } from './architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from './infrastructure/adapters/HttpGameService.js';
import { GameView } from './infrastructure/adapters/ui/GameView.js';
import { AccountUseCases } from './architecture/application/usecases/AccountUseCases.js';
import { HttpAccountService } from './infrastructure/adapters/HttpAccountService.js';
import { AccountDialog } from './infrastructure/adapters/ui/AccountDialog.js';
import { HttpMatchmakingService } from './infrastructure/adapters/HttpMatchmakingService.js';
import { MatchmakingUseCases } from './architecture/application/usecases/MatchmakingUseCases.js';
import { MatchmakingController } from './infrastructure/adapters/ui/MatchmakingController.js';

const game = new GameView(new GameUseCases(new HttpGameService()));
const accounts = new AccountUseCases(new HttpAccountService());
const dialog = new AccountDialog(accounts);
game.start(); dialog.start();
new MatchmakingController(new MatchmakingUseCases(new HttpMatchmakingService()), accounts, dialog, game).start();
