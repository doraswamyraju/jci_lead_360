/**
 * Standalone Floating Action Buttons (FAB) & Mobile Bottom Navigation Component
 * Aligns President Bottom Nav with iOS AppScreen.bottomNavItems (Home, Projects, Members, Flyers, Store)
 */

export function renderFloatingActions(user, activeModule, onActionTrigger) {
  const isSuperAdmin = user.role === 'SUPER_ADMIN' || user.role === 'EMPLOYEE';
  const isVendor = user.role === 'VENDOR';
  const isPresident = user.role === 'PRESIDENT';

  if (isVendor) {
    return {
      html: '',
      attachEvents: () => {}
    };
  }

  const bottomItems = isSuperAdmin
    ? [
        { id: 'templates', icon: '🎨', label: 'Templates' },
        { id: 'frames', icon: '🖼️', label: 'Frames' },
        { id: 'users', icon: '👥', label: 'Users' }
      ]
    : isPresident
    ? [
        { id: 'dashboard', icon: '🏛️', label: 'Home' },
        { id: 'projects', icon: '🚀', label: 'Projects' },
        { id: 'members', icon: '👥', label: 'Members' },
        { id: 'flyers', icon: '⚡', label: 'Flyers' },
        { id: 'store', icon: '🛍️', label: 'Store' }
      ]
    : [
        { id: 'dashboard', icon: '🏛️', label: 'Home' },
        { id: 'notices', icon: '📢', label: 'Flyers' },
        { id: 'celebrations', icon: '🎉', label: 'Wishes' },
        { id: 'calendar', icon: '📅', label: 'Calendar' }
      ];

  const html = `
    <!-- Floating Action Button (Desktop & Mobile) -->
    <div class="fab-container">
      <button class="fab-main" id="btn-fab-main" title="Quick Action">
        +
      </button>
      <div id="fab-menu" style="display: none; flex-direction: column; gap: 8px; align-items: flex-end;">
        ${isSuperAdmin ? `
          <button class="btn-fab-sub" data-action="new-template" style="background:#ffffff; color:#0369a1; border:1px solid #bfdbfe; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            🎨 New Template
          </button>
          <button class="btn-fab-sub" data-action="new-frame" style="background:#ffffff; color:#c2410c; border:1px solid #fed7aa; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            🖼️ New Frame
          </button>
          <button class="btn-fab-sub" data-action="new-user" style="background:#ffffff; color:#15803d; border:1px solid #bbf7d0; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            👥 Add Leader
          </button>
        ` : `
          <button class="btn-fab-sub" data-action="exchange-qr" style="background:#ffffff; color:#005BAA; border:1px solid #BAE6FD; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            📱 Exchange QR
          </button>
          <button class="btn-fab-sub" data-action="scancard" style="background:#ffffff; color:#0F766E; border:1px solid #99F6E4; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            📇 Scan Card
          </button>
          <button class="btn-fab-sub" data-action="generate-flyer" style="background:#ffffff; color:#0369a1; border:1px solid #bfdbfe; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            ⚡ 1-Tap Flyer
          </button>
          <button class="btn-fab-sub" data-action="celebrations" style="background:#ffffff; color:#c2410c; border:1px solid #fed7aa; padding:8px 14px; border-radius:20px; font-size:12px; font-weight:700; cursor:pointer; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            🎉 Celebrations
          </button>
        `}
      </div>
    </div>

    <!-- Mobile Bottom Navigation Bar -->
    <nav class="bottom-nav">
      ${bottomItems.map((item) => {
        const isActive = activeModule === item.id;
        return `
          <button class="btn-bottom-nav ${isActive ? 'active' : ''}" data-id="${item.id}" style="background:none; border:none; display:flex; flex-direction:column; align-items:center; gap:3px; font-size:11px; font-weight:${isActive ? '800' : '600'}; color:${isActive ? '#0097D8' : '#64748b'}; cursor:pointer;">
            <span style="font-size:18px;">${item.icon}</span>${item.label}
          </button>
        `;
      }).join('')}
    </nav>
  `;

  return {
    html,
    attachEvents: (container) => {
      const fabMain = container.querySelector('#btn-fab-main');
      const fabMenu = container.querySelector('#fab-menu');

      if (fabMain && fabMenu) {
        fabMain.addEventListener('click', () => {
          const isShown = fabMenu.style.display === 'flex';
          fabMenu.style.display = isShown ? 'none' : 'flex';
        });
      }

      container.querySelectorAll('.btn-fab-sub').forEach(btn => {
        btn.addEventListener('click', () => {
          const action = btn.getAttribute('data-action');
          if (fabMenu) fabMenu.style.display = 'none';
          if (onActionTrigger) onActionTrigger(action);
        });
      });

      container.querySelectorAll('.btn-bottom-nav').forEach(btn => {
        btn.addEventListener('click', () => {
          const id = btn.getAttribute('data-id');
          if (onActionTrigger) onActionTrigger(id);
        });
      });
    }
  };
}
