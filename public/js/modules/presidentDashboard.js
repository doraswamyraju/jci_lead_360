import { renderPresidentOverview } from './presidentOverview.js';
import { renderProjectsModule } from './projectsModule.js';
import { renderMembersModule } from './membersModule.js';
import { renderScanCardModule } from './scanCardModule.js';
import { renderFlyerGenerator } from './flyerGenerator.js';
import { renderCelebrationsModule } from './celebrationsModule.js';
import { renderPresidentStore } from './presidentStore.js';
import { renderWebsiteBuilderModule } from './websiteBuilderModule.js';
import { renderJciResourcesModule } from './jciResourcesModule.js';
import { renderCalendarModule } from './calendarModule.js';
import { renderLgbManagementModule } from './lgbManagementModule.js';
import { renderFrameMaker } from './frameMaker.js';
import { renderProfileModule } from './profileModule.js';

export function renderPresidentDashboard(container, user, activeSubmodule = 'dashboard', callbacks = {}) {
  const {
    onNavigate,
    onOpenQrExchange,
    onUserUpdated,
    preselectedCelebrationMember,
    clearPreselectedCelebrationMember
  } = callbacks;

  switch (activeSubmodule) {
    case 'projects':
      renderProjectsModule(container, user);
      break;
    case 'members':
      renderMembersModule(container, user, {
        onNavigate,
        onOpenCelebrationFlyer: (member) => {
          if (onNavigate) onNavigate('celebrations', { celebrationMember: member });
        }
      });
      break;
    case 'scancard':
      renderScanCardModule(container, user, { onOpenQrExchange });
      break;
    case 'flyers':
      renderFlyerGenerator(container, user);
      break;
    case 'celebrations':
      renderCelebrationsModule(container, user, {
        preselectedMember: preselectedCelebrationMember,
        onClearPreselected: clearPreselectedCelebrationMember
      });
      break;
    case 'store':
      renderPresidentStore(container, user);
      break;
    case 'website_portal':
      renderWebsiteBuilderModule(container, user);
      break;
    case 'resources':
      renderJciResourcesModule(container, user);
      break;
    case 'calendar':
      renderCalendarModule(container, user, (dest) => {
        if (onNavigate) onNavigate(dest);
        else renderPresidentDashboard(container, user, dest, callbacks);
      });
      break;
    case 'lgb':
    case 'team':
      renderLgbManagementModule(container, user);
      break;
    case 'frames':
      renderFrameMaker(container, user);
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
