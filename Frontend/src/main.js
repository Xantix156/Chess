import { GameUseCases } from './architecture/application/usecases/GameUseCases.js';
import { HttpGameService } from './infrastructure/adapters/HttpGameService.js';
import { GameView } from './infrastructure/adapters/ui/GameView.js';
import { AccountUseCases } from './architecture/application/usecases/AccountUseCases.js';
import { HttpAccountService } from './infrastructure/adapters/HttpAccountService.js';
import { AccountDialog } from './infrastructure/adapters/ui/AccountDialog.js';

new GameView(new GameUseCases(new HttpGameService())).start();
new AccountDialog(new AccountUseCases(new HttpAccountService())).start();
