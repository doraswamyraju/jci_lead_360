import { NotificationCenter } from './notificationCenter.js';
import { renderVendorDashboard } from './vendorDashboard.js';
import { renderSidebar } from './sidebar.js';
import { renderTopbar } from './topbar.js';
import { renderFloatingActions } from './floatingActions.js';
import { renderSuperAdminDashboard } from './adminDashboard.js';
import { renderPresidentDashboard } from './presidentDashboard.js';
import { renderPSTDashboard } from './pstDashboard.js';
import { clearSession, updateSessionUser } from './authService.js';
import { openExchangeQrModal } from './exchangeQrModal.js';

export function routeDashboard(initialUser) {
  const root = document.getElementById('app-root');
  let user = { ...initialUser };
  let preselectedCelebrationMember = null;

  let currentModule =
    user.role === 'VENDOR'
      ? 'overview'
      : (user.role === 'SUPER_ADMIN' || user.role === 'EMPLOYEE')
      ? 'templates'
      : 'dashboard';

  const notifCenter = new NotificationCenter(user, (navDest) => {
    currentModule = navDest;
    buildShell();
  });
  notifCenter.start();

  // Sync live leader portrait & chapter logo on launch (matches iOS JCI2027App.swift)
  (async function syncProfileAssets() {
    try {
      const token = localStorage.getItem('lead360_token');
      if (!token) return;
      const [leaderRes, chapRes] = await Promise.all([
        fetch(`/api/card/profile/${encodeURIComponent(user.id || 'usr_pres_01')}`).then(r => r.json()).catch(() => null),
        fetch('/api/users/chapter-details', { headers: { Authorization: `Bearer ${token}` } }).then(r => r.json()).catch(() => null)
      ]);
      const patch = {};
      if (leaderRes?.success && leaderRes.leader?.photoUrl && leaderRes.leader.photoUrl !== user.photoUrl) {
        patch.photoUrl = leaderRes.leader.photoUrl;
      }
      if (chapRes?.success && chapRes.chapter) {
        if (chapRes.chapter.logoUrl && chapRes.chapter.logoUrl !== user.chapterLogoUrl) {
          patch.chapterLogoUrl = chapRes.chapter.logoUrl;
        }
        if (chapRes.chapter.zone && chapRes.chapter.zone !== user.zone) {
          patch.zone = chapRes.chapter.zone;
        }
      }
      if (Object.keys(patch).length > 0) {
        user = updateSessionUser(patch) || { ...user, ...patch };
        buildShell();
      }
    } catch (_) {}
  })();

  function navigateTo(mod, options = {}) {
    if (options.celebrationMember) {
      preselectedCelebrationMember = options.celebrationMember;
    }
    currentModule = mod;
    buildShell();
  }

  function openQr() {
    openExchangeQrModal(user, {
      onOpenScanner: () => navigateTo('scancard')
    });
  }

  function buildShell() {
    const sidebarObj = renderSidebar(user, currentModule, (newMod) => {
      navigateTo(newMod);
    });

    const topbarObj = renderTopbar(
      user,
      () => {
        notifCenter.stop();
        clearSession();
        window.location.reload();
      },
      () => {
        const sb = document.getElementById('app-sidebar');
        if (sb) sb.classList.toggle('mobile-open');
      },
      notifCenter,
      {
        onOpenQrExchange: openQr,
        onOpenProfile: () => {
          if (user.role === 'VENDOR') navigateTo('profile');
          else if (user.role !== 'SUPER_ADMIN' && user.role !== 'EMPLOYEE') navigateTo('profile');
        }
      }
    );

    const floatingObj = renderFloatingActions(user, currentModule, (action) => {
      if (action === 'exchange-qr') {
        openQr();
      } else if (action === 'new-template') {
        navigateTo('templates');
      } else if (action === 'new-frame') {
        navigateTo('frames');
      } else if (action === 'new-user') {
        navigateTo('users');
      } else if (action === 'generate-flyer') {
        navigateTo('flyers');
      } else if (action === 'make-frame') {
        navigateTo('frames');
      } else {
        navigateTo(action);
      }
    });

    const isCollapsed = localStorage.getItem('lead360_sidebar_collapsed') === 'true';

    root.innerHTML = `
      <div class="app-shell">
        ${sidebarObj.html}
        <div class="main-wrapper ${isCollapsed ? 'sidebar-collapsed' : ''}">
          ${topbarObj.html}
          <main class="page-container" id="dashboard-content"></main>
        </div>
        ${floatingObj.html}
      </div>
    `;

    sidebarObj.attachEvents(root);
    topbarObj.attachEvents(root);
    floatingObj.attachEvents(root);

    const content = document.getElementById('dashboard-content');
    const sharedCallbacks = {
      onNavigate: navigateTo,
      onOpenQrExchange: openQr,
      onUserUpdated: (updatedFields) => {
        user = updateSessionUser(updatedFields) || { ...user, ...updatedFields };
        buildShell();
      },
      preselectedCelebrationMember,
      clearPreselectedCelebrationMember: () => {
        preselectedCelebrationMember = null;
      }
    };

    switch (user.role) {
      case 'VENDOR':
        renderVendorDashboard(content, user, currentModule);
        break;
      case 'SUPER_ADMIN':
      case 'EMPLOYEE':
        renderSuperAdminDashboard(content, user, currentModule);
        break;
      case 'PRESIDENT':
        renderPresidentDashboard(content, user, currentModule, sharedCallbacks);
        break;
      case 'SECRETARY':
      case 'TREASURER':
        renderPSTDashboard(content, user, currentModule, sharedCallbacks);
        break;
      default:
        content.innerHTML = `<div class="card-premium">Unknown role: ${user.role}</div>`;
    }
  }

  buildShell();
}
