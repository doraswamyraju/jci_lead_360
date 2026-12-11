import { renderPresidentOverview } from './presidentOverview.js';
import { renderFlyerGenerator } from './flyerGenerator.js';
import { renderCelebrationsModule } from './celebrationsModule.js';
import { renderFrameMaker } from './frameMaker.js';
import { renderCalendarModule } from './calendarModule.js';
import { renderJciResourcesModule } from './jciResourcesModule.js';
import { renderProfileModule } from './profileModule.js';

export function renderPSTDashboard(container, user, activeSubmodule = 'dashboard', callbacks = {}) {
  const { onNavigate, onOpenQrExchange, onUserUpdated } = callbacks;

  switch (activeSubmodule) {
    case 'notices':
    case 'flyers':
      renderFlyerGenerator(container, user);
      break;
    case 'celebrations':
      renderCelebrationsModule(container, user);
      break;
    case 'greetings':
    case 'frames':
      renderFrameMaker(container, user);
      break;
    case 'calendar':
      renderCalendarModule(container, user, (dest) => {
        if (onNavigate) onNavigate(dest);
      });
      break;
    case 'resources':
      renderJciResourcesModule(container, user);
      break;
    case 'profile':
      renderProfileModule(container, user, { onUserUpdated });
      break;
    case 'dashboard':
    default:
      renderPresidentOverview(container, user, { onNavigate, onOpenQrExchange });
      break;
  }
}
