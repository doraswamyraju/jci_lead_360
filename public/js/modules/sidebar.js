import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * Standalone Sidebar Component
 * Role-aware workspace navigation matching iOS AppScreen.swift (President)
 * plus existing Super Admin, Vendor, and PST modules.
 */

export function renderSidebar(user, activeModule, onSelectModule) {
  const isSuperAdmin = user.role === 'SUPER_ADMIN' || user.role === 'EMPLOYEE';
  const isPresident = user.role === 'PRESIDENT';
  const isVendor = user.role === 'VENDOR';

  let navItems = [];

  if (isVendor) {
    navItems = [
      { id: 'overview', icon: '📊', label: 'Vendor Overview', badge: 'Live' },
      { id: 'catalog', icon: '📦', label: 'Product Catalog', badge: null },
      { id: 'studio', icon: '🛠️', label: 'Customization Studio', badge: 'New' },
      { id: 'orders', icon: '🚚', label: 'Orders & Production', badge: 'Active' },
      { id: 'rfqs', icon: '📑', label: 'RFQs & Quotes', badge: null },
      { id: 'earnings', icon: '💰', label: 'Earnings & Payouts', badge: null },
      { id: 'profile', icon: '⚙️', label: 'Business Profile', badge: null }
    ];
  } else if (isSuperAdmin) {
    navItems = [
      { id: 'templates', icon: '🎨', label: 'Template Studio', badge: 'Active' },
      { id: 'vendors', icon: '🏪', label: 'Vendors & Products', badge: 'Commerce' },
      { id: 'frames', icon: '🖼️', label: 'Frame Studio', badge: null },
      { id: 'users', icon: '👥', label: 'Leaders & Staff DB', badge: null },
      { id: 'calendar', icon: '📅', label: '100% Efficiency 2027', badge: '2027' }
    ];
  } else if (isPresident) {
    navItems = [
      { id: 'dashboard', icon: '🏛️', label: 'Home Overview', badge: 'Live' },
      { id: 'projects', icon: '🚀', label: 'Projects & KPIs', badge: null },
      { id: 'members', icon: '👥', label: 'Members & Map', badge: null },
      { id: 'scancard', icon: '📇', label: 'Scan Card & Rolodex', badge: 'AI' },
      { id: 'flyers', icon: '⚡', label: 'Flyer Studio', badge: '300 DPI' },
      { id: 'celebrations', icon: '🎉', label: 'Celebrations', badge: null },
      { id: 'store', icon: '🛍️', label: 'Vendor Store', badge: null },
      { id: 'website_portal', icon: '🌐', label: 'Chapter Website', badge: null },
      { id: 'resources', icon: '🗂️', label: 'Brand Resources', badge: 'Kit' },
      { id: 'calendar', icon: '📅', label: 'Calendar', badge: null },
      { id: 'lgb', icon: '🪪', label: 'Board & Officers', badge: null },
      { id: 'frames', icon: '📸', label: 'Photo Frames', badge: null },
      { id: 'profile', icon: '👤', label: 'Profile & Card', badge: null }
    ];
  } else {
    // Secretary / Treasurer
    navItems = [
      { id: 'dashboard', icon: '🏛️', label: 'Home Overview', badge: null },
      { id: 'notices', icon: '📢', label: 'Flyer & Notices', badge: null },
      { id: 'celebrations', icon: '🎉', label: 'Celebrations', badge: null },
      { id: 'greetings', icon: '📸', label: 'Photo Frames', badge: null },
      { id: 'calendar', icon: '📅', label: 'Chapter Calendar', badge: null },
      { id: 'resources', icon: '🗂️', label: 'Brand Resources', badge: null },
      { id: 'profile', icon: '👤', label: 'Profile & Card', badge: null }
    ];
  }

  const isCollapsed = localStorage.getItem('lead360_sidebar_collapsed') === 'true';
  const avatarUrl = resolveAssetUrl(user.photoUrl || user.profilePhotoUrl);
  const logoUrl = resolveAssetUrl(user.chapterLogoUrl || '/assets/logo.png?v=20261216');

  const html = `
    <aside class="sidebar ${isCollapsed ? 'collapsed' : ''}" id="app-sidebar">
      <!-- Top Brand Logo + Collapse Toggle Button -->
      <div style="padding: 16px 14px; border-bottom: 1px solid rgba(255,255,255,0.08); display: flex; align-items: center; justify-content: space-between;">
        <div class="sidebar-hide-collapsed" style="background: #ffffff; border-radius: 10px; padding: 6px 10px; display: flex; align-items: center; justify-content: center; box-shadow: 0 4px 12px rgba(0,0,0,0.25); flex: 1; margin-right: 8px;">
          <img src="${escapeHtml(logoUrl)}" alt="Lead 360" onerror="this.src='/assets/logo.png?v=20261216'" style="max-height: 34px; width: auto; object-fit: contain;" />
        </div>

        <button id="btn-toggle-sidebar" style="background: rgba(255,255,255,0.1); border: 1px solid rgba(255,255,255,0.15); width: 34px; height: 34px; border-radius: 8px; color: #ffffff; cursor: pointer; display: flex; align-items: center; justify-content: center; font-size: 14px; transition: all 0.2s;" title="Toggle Sidebar">
          ${isCollapsed ? '▶' : '◀'}
        </button>
      </div>

      <!-- User Role Indicator Profile Card -->
      <div style="padding: 12px; margin: 10px; background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.09); border-radius: 12px; display: flex; align-items: center; gap: 10px;">
        ${avatarUrl ? `
          <img src="${escapeHtml(avatarUrl)}" alt="${escapeHtml(user.name)}" onerror="this.style.display='none'" style="width: 40px; height: 40px; border-radius: 50%; object-fit: cover; border: 2px solid #0097D8; flex-shrink: 0;" />
        ` : `
          <div style="width: 40px; height: 40px; border-radius: 50%; background: linear-gradient(135deg, #0097D8 0%, #36BBA6 100%); display: flex; align-items: center; justify-content: center; font-weight: 800; color: #fff; font-size: 15px; flex-shrink: 0;">
            ${escapeHtml((user.name || 'JC').charAt(0))}
          </div>
        `}
        <div class="sidebar-hide-collapsed" style="overflow: hidden; flex: 1;">
          <div style="font-size: 13px; font-weight: 700; color: #ffffff; white-space: nowrap; text-overflow: ellipsis; overflow: hidden;">${escapeHtml(user.name)}</div>
          <div style="font-size: 10px; color: #38bdf8; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px;">${escapeHtml(user.role)}</div>
        </div>
      </div>

      <!-- Navigation Links -->
      <nav style="flex: 1; padding: 6px 10px; display: flex; flex-direction: column; gap: 3px; overflow-y: auto;">
        <div class="sidebar-hide-collapsed" style="font-size: 10px; font-weight: 700; color: #64748b; text-transform: uppercase; padding: 6px 10px; letter-spacing: 0.8px;">Workspace Modules</div>
        ${navItems.map(item => `
          <button class="sidebar-item ${activeModule === item.id ? 'active' : ''}" data-id="${item.id}" title="${escapeHtml(item.label)}" style="
            display: flex;
            align-items: center;
            justify-content: space-between;
            width: 100%;
            padding: 9px 12px;
            border-radius: 10px;
            background: ${activeModule === item.id ? 'linear-gradient(135deg, #0097D8 0%, #005BAA 100%)' : 'transparent'};
            color: ${activeModule === item.id ? '#ffffff' : '#94a3b8'};
            box-shadow: ${activeModule === item.id ? '0 4px 14px rgba(0, 151, 216, 0.32)' : 'none'};
            border: none;
            font-size: 13px;
            font-weight: 600;
            cursor: pointer;
            text-align: left;
            transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
          ">
            <span style="display: flex; align-items: center; gap: 11px; min-width: 0;">
              <span style="font-size: 17px; line-height: 1; flex-shrink: 0;">${item.icon}</span>
              <span style="white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(item.label)}</span>
            </span>
            ${item.badge ? `<span class="sidebar-hide-collapsed" style="font-size: 9px; padding: 2px 6px; border-radius: 12px; background: rgba(255,255,255,0.18); color: #fff; font-weight: 700; flex-shrink: 0;">${escapeHtml(item.badge)}</span>` : ''}
          </button>
        `).join('')}
      </nav>

      <!-- Bottom Platform Info -->
      <div class="sidebar-hide-collapsed" style="padding: 10px 12px; margin: 10px; border-radius: 10px; background: rgba(0,0,0,0.22); font-size: 11px; color: #64748b; text-align: center; border: 1px solid rgba(255,255,255,0.05);">
        <div style="color: #94a3b8; font-weight: 600; font-size: 10px; margin-bottom: 2px;">Lead 360 • Chapter Command Center</div>
        <div style="color: #36BBA6; font-size: 9px; font-weight: 700;">● iOS & ANDROID SYNCED</div>
      </div>
    </aside>
  `;

  return {
    html,
    attachEvents: (container) => {
      const btnToggle = container.querySelector('#btn-toggle-sidebar');
      const sidebar = container.querySelector('#app-sidebar');
      const mainWrapper = container.querySelector('.main-wrapper');

      if (btnToggle && sidebar) {
        btnToggle.addEventListener('click', () => {
          const isNowCollapsed = sidebar.classList.toggle('collapsed');
          if (mainWrapper) {
            mainWrapper.classList.toggle('sidebar-collapsed', isNowCollapsed);
          }
          localStorage.setItem('lead360_sidebar_collapsed', isNowCollapsed ? 'true' : 'false');
          btnToggle.textContent = isNowCollapsed ? '▶' : '◀';
        });
      }

      container.querySelectorAll('.sidebar-item').forEach(btn => {
        btn.addEventListener('click', () => {
          const id = btn.getAttribute('data-id');
          if (sidebar) sidebar.classList.remove('mobile-open');
          if (onSelectModule) onSelectModule(id);
        });
      });
    }
  };
}
