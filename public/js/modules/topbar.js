import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * Standalone Topbar Component
 * Displays chapter header, Exchange QR trigger, live notification bell, user avatar/profile, and logout
 */

export function renderTopbar(
  user,
  onLogout,
  onToggleMobileMenu,
  notificationCenter = null,
  { onOpenQrExchange, onOpenProfile } = {}
) {
  const isLeader = user.role === 'PRESIDENT' || user.role === 'SECRETARY' || user.role === 'TREASURER';
  const avatarUrl = resolveAssetUrl(user.photoUrl || user.profilePhotoUrl);

  const html = `
    <header class="topbar" style="position: relative;">
      <!-- Left: Mobile Toggle & Context Breadcrumb -->
      <div style="display: flex; align-items: center; gap: 12px; min-width: 0;">
        <button id="btn-mobile-menu" style="background: #f8fafc; border: 1px solid var(--border); padding: 8px 12px; border-radius: 8px; cursor: pointer; display: none; font-size: 16px;">
          ☰
        </button>
        <div style="min-width: 0;">
          <div style="font-size: 16px; font-weight: 800; color: var(--dark); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
            ${escapeHtml(user.businessName || user.chapterName || 'Lead 360 Command Portal')}
          </div>
          <div style="font-size: 12px; color: var(--text-muted); display: flex; align-items: center; gap: 6px;">
            <span style="display: inline-block; width: 7px; height: 7px; border-radius: 50%; background: #36BBA6;"></span>
            <span>Lead 360 Command Center</span>
            <span class="hide-sm">•</span>
            <span class="hide-sm" style="color: var(--primary); font-weight: 600;">${escapeHtml(user.zone || 'Chapter Suite')}</span>
          </div>
        </div>
      </div>

      <!-- Right: Exchange QR, Notification Bell, User Profile & Logout -->
      <div style="display: flex; align-items: center; gap: 10px;">
        ${isLeader ? `
          <button id="btn-topbar-qr" style="
            background: linear-gradient(90deg, #005BAA 0%, #0097D8 100%);
            border: none;
            color: #ffffff;
            padding: 9px 14px;
            border-radius: 10px;
            font-size: 12.5px;
            font-weight: 700;
            cursor: pointer;
            display: flex;
            align-items: center;
            gap: 6px;
            box-shadow: 0 4px 12px rgba(0, 91, 170, 0.25);
          " title="Instant Reciprocal QR Exchange">
            <span>📱</span>
            <span>Exchange QR</span>
          </button>
        ` : ''}

        <!-- Notification Center Bell Icon -->
        <div style="position: relative;">
          <button id="btn-topbar-bell" style="
            background: #f8fafc;
            border: 1px solid var(--border);
            width: 40px;
            height: 40px;
            border-radius: 10px;
            display: flex;
            align-items: center;
            justify-content: center;
            font-size: 18px;
            cursor: pointer;
            position: relative;
            transition: all 0.2s;
          " title="Notification Center">
            🔔
            <span id="notif-badge-pill" style="
              position: absolute;
              top: -4px;
              right: -4px;
              background: #ef4444;
              color: #ffffff;
              font-size: 10px;
              font-weight: 800;
              width: 18px;
              height: 18px;
              border-radius: 50%;
              display: none;
              align-items: center;
              justify-content: center;
              border: 2px solid #ffffff;
            ">0</span>
          </button>

          <!-- Notification Dropdown Panel -->
          <div id="notif-dropdown-wrapper" style="
            position: absolute;
            right: 0;
            top: 48px;
            width: 340px;
            max-width: 90vw;
            background: #ffffff;
            border: 1px solid var(--border);
            border-radius: 14px;
            box-shadow: 0 12px 32px rgba(0,0,0,0.16);
            display: none;
            flex-direction: column;
            z-index: 10000;
            overflow: hidden;
          ">
            <div style="padding: 12px 16px; background: #f8fafc; border-bottom: 1px solid #e2e8f0; display: flex; justify-content: space-between; align-items: center;">
              <span style="font-size: 13px; font-weight: 800; color: #0f172a;">Notifications</span>
              <button id="btn-mark-all-read" style="background: none; border: none; font-size: 11px; font-weight: 700; color: #0097D8; cursor: pointer;">Mark all as read</button>
            </div>
            <div id="notif-dropdown-list" style="max-height: 360px; overflow-y: auto;"></div>
          </div>
        </div>

        <button id="btn-topbar-profile" style="background:none; border:none; display:flex; align-items:center; gap:9px; cursor:pointer; text-align:right; padding:4px 6px; border-radius:10px;" title="Profile & Digital Card">
          <div>
            <div style="font-size: 13px; font-weight: 700; color: var(--dark);">${escapeHtml(user.name)}</div>
            <span class="badge ${user.role === 'SUPER_ADMIN' ? 'badge-admin' : user.role === 'PRESIDENT' ? 'badge-president' : user.role === 'VENDOR' ? 'badge-president' : 'badge-sec-treas'}" style="padding:2px 8px; font-size:9.5px;">
              ${escapeHtml(user.role)}
            </span>
          </div>
          ${avatarUrl ? `
            <img src="${escapeHtml(avatarUrl)}" alt="${escapeHtml(user.name)}" onerror="this.style.display='none'" style="width:36px; height:36px; border-radius:50%; object-fit:cover; border:2px solid #0097D8;" />
          ` : ''}
        </button>

        <button id="btn-topbar-logout" style="
          background: #f1f5f9;
          border: 1px solid var(--border);
          padding: 8px 14px;
          border-radius: 8px;
          font-size: 13px;
          font-weight: 600;
          color: #dc2626;
          cursor: pointer;
          display: flex;
          align-items: center;
          gap: 6px;
        ">
          <span>Logout</span>
        </button>
      </div>
    </header>
  `;

  return {
    html,
    attachEvents: (container) => {
      const logoutBtn = container.querySelector('#btn-topbar-logout');
      if (logoutBtn && onLogout) {
        logoutBtn.addEventListener('click', onLogout);
      }

      const mobileMenuBtn = container.querySelector('#btn-mobile-menu');
      if (mobileMenuBtn && onToggleMobileMenu) {
        mobileMenuBtn.addEventListener('click', onToggleMobileMenu);
      }

      const qrBtn = container.querySelector('#btn-topbar-qr');
      if (qrBtn && onOpenQrExchange) {
        qrBtn.addEventListener('click', onOpenQrExchange);
      }

      const profBtn = container.querySelector('#btn-topbar-profile');
      if (profBtn && onOpenProfile) {
        profBtn.addEventListener('click', onOpenProfile);
      }

      const bellBtn = container.querySelector('#btn-topbar-bell');
      const dropdown = container.querySelector('#notif-dropdown-wrapper');
      if (bellBtn && dropdown) {
        bellBtn.addEventListener('click', (e) => {
          e.stopPropagation();
          const isShown = dropdown.style.display === 'flex';
          dropdown.style.display = isShown ? 'none' : 'flex';
        });

        document.addEventListener('click', (e) => {
          if (!dropdown.contains(e.target) && e.target !== bellBtn) {
            dropdown.style.display = 'none';
          }
        });
      }

      const markAllBtn = container.querySelector('#btn-mark-all-read');
      if (markAllBtn && notificationCenter) {
        markAllBtn.addEventListener('click', () => {
          notificationCenter.markAllRead();
        });
      }
    }
  };
}
