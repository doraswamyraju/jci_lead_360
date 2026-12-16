import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * Executive Home Dashboard Overview (1:1 Parity with iOS DashboardOverviewView.swift)
 * - Live parallel fetch across members, contacts, calendar events, leader profile & celebrations
 * - Executive Hero Card with JCI INDIA / PRESIDENT PORTAL / YEAR 2027 badges & leader portrait
 * - Live Celebration Alert Banner when todayCount > 0
 * - Quick Action Pills, KPI Metric Cards, Brand 2026 Resources Banner, Efficiency Tracker & 6 Leadership Modules
 */

export function renderPresidentOverview(container, user, { onNavigate, onOpenQrExchange } = {}) {
  const token = localStorage.getItem('lead360_token');
  const avatarUrl = resolveAssetUrl(user.photoUrl || user.profilePhotoUrl);

  container.innerHTML = `
    <div style="display:flex; flex-direction:column; gap:18px;">
      <!-- 1. EXECUTIVE HERO CARD -->
      <div style="position:relative; overflow:hidden; border-radius:22px; background:linear-gradient(135deg,#0F182E 0%,#132247 55%,#005BAA 100%); padding:24px; color:#fff; box-shadow:0 16px 36px rgba(15,24,46,0.28);">
        <div style="position:absolute; right:-60px; top:-60px; width:240px; height:240px; border-radius:50%; background:radial-gradient(circle, rgba(56,189,248,0.28) 0%, rgba(89,189,189,0.12) 45%, transparent 72%); pointer-events:none;"></div>

        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:18px;">
          <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
            <span style="background:rgba(255,255,255,0.15); border:1px solid rgba(255,255,255,0.25); padding:4px 10px; border-radius:20px; font-size:10px; font-weight:800; letter-spacing:0.8px;">🏛️ LEAD 360 CHAPTER</span>
            <span style="background:rgba(2,132,199,0.35); border:1px solid rgba(56,189,248,0.35); padding:4px 10px; border-radius:20px; font-size:10px; font-weight:800; color:#BAE6FD; display:inline-flex; align-items:center; gap:5px;">
              <span style="width:6px; height:6px; border-radius:50%; background:#38BDF8; display:inline-block;"></span>
              ${escapeHtml(user.role || 'PRESIDENT')} PORTAL
            </span>
          </div>
          <span style="background:rgba(255,255,255,0.12); padding:4px 10px; border-radius:20px; font-size:10px; font-weight:800; color:#E2E8F0;">COMMAND CENTER</span>
        </div>

        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:16px;">
          <div style="display:flex; align-items:center; gap:16px;">
            <div id="ov-avatar-wrap" style="width:66px; height:66px; border-radius:50%; overflow:hidden; border:2.5px solid rgba(56,189,248,0.75); background:linear-gradient(135deg,#0097D8,#36BBA6); display:flex; align-items:center; justify-content:center; font-size:24px; font-weight:800; flex-shrink:0;">
              ${avatarUrl
                ? `<img src="${escapeHtml(avatarUrl)}" alt="${escapeHtml(user.name)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />`
                : escapeHtml((user.name || 'JC').charAt(0))}
            </div>
            <div>
              <div style="font-size:12px; color:#BAE6FD; font-weight:600;">Welcome back,</div>
              <h2 style="font-size:22px; font-weight:800; margin:2px 0;">${escapeHtml(user.name)}</h2>
              <div style="font-size:13px; color:rgba(255,255,255,0.82); font-weight:500;">${escapeHtml(user.chapterName || 'Chapter Workspace')} • ${escapeHtml(user.zone || 'Chapter Network')}</div>
            </div>
          </div>

          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <button id="ov-btn-qr" style="background:rgba(255,255,255,0.16); border:1px solid rgba(255,255,255,0.28); color:#fff; padding:10px 16px; border-radius:12px; font-size:12.5px; font-weight:700; cursor:pointer;">📱 Instant Exchange QR</button>
            <button id="ov-btn-refresh" style="background:rgba(255,255,255,0.1); border:1px solid rgba(255,255,255,0.2); color:#BAE6FD; padding:10px 14px; border-radius:12px; font-size:12.5px; font-weight:700; cursor:pointer;">↻ Sync Live</button>
          </div>
        </div>
      </div>

      <!-- 2. LIVE CELEBRATION ALERT BANNER -->
      <div id="ov-celebration-banner" style="display:none; background:linear-gradient(90deg,#FFF7ED,#FEF3C7); border:1px solid #FCD34D; border-radius:16px; padding:14px 18px; cursor:pointer;">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap;">
          <div style="display:flex; align-items:center; gap:12px;">
            <span style="font-size:24px;">🎂</span>
            <div>
              <div style="font-size:13.5px; font-weight:800; color:#92400E;" id="ov-celeb-title">Today's Member Celebrations</div>
              <div style="font-size:12px; color:#B45309;" id="ov-celeb-sub">Generate a 300 DPI birthday or anniversary flyer in 1 tap.</div>
            </div>
          </div>
          <span style="background:#F59E0B; color:#fff; padding:6px 14px; border-radius:20px; font-size:12px; font-weight:800;">Open Celebrations →</span>
        </div>
      </div>

      <!-- 3. QUICK ACTION PILLS -->
      <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(145px,1fr)); gap:10px;">
        ${[
          { id: 'scancard', icon: '📇', label: 'Scan Card', bg: '#E0F2FE', fg: '#0369A1' },
          { id: 'qr', icon: '📱', label: 'My QR Card', bg: '#E6F8F5', fg: '#0F766E' },
          { id: 'flyers', icon: '⚡', label: 'Flyer Studio', bg: '#EEF2FF', fg: '#4338CA' },
          { id: 'celebrations', icon: '🎉', label: 'Celebrations', bg: '#FFF7ED', fg: '#C2410C' },
          { id: 'members', icon: '👥', label: 'Members', bg: '#F0FDF4', fg: '#15803D' },
          { id: 'store', icon: '🛍️', label: 'Vendor Store', bg: '#FAF5FF', fg: '#7E22CE' }
        ].map(a => `
          <button class="ov-quick-btn" data-nav="${a.id}" style="background:#fff; border:1px solid #E2E8F0; border-radius:14px; padding:12px 14px; display:flex; align-items:center; gap:10px; cursor:pointer; box-shadow:var(--shadow-sm); text-align:left;">
            <span style="width:34px; height:34px; border-radius:10px; background:${a.bg}; color:${a.fg}; display:flex; align-items:center; justify-content:center; font-size:16px; flex-shrink:0;">${a.icon}</span>
            <span style="font-size:13px; font-weight:700; color:#0F172A;">${a.label}</span>
          </button>
        `).join('')}
      </div>

      <!-- 4. LIVE KPI METRICS -->
      <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(200px,1fr)); gap:14px;">
        <div class="kpi-card" style="border-left:4px solid #0097D8; cursor:pointer;" data-nav="members">
          <div class="kpi-icon" style="background:#E0F2FE; color:#005BAA;">👥</div>
          <div>
            <div style="font-size:11px; font-weight:700; color:#64748B; text-transform:uppercase;">Active Members</div>
            <div style="font-size:24px; font-weight:800; color:#0F172A;" id="ov-kpi-members">—</div>
            <div style="font-size:11px; color:#D97706; font-weight:600;" id="ov-kpi-pending">Checking approvals...</div>
          </div>
        </div>
        <div class="kpi-card" style="border-left:4px solid #36BBA6; cursor:pointer;" data-nav="scancard">
          <div class="kpi-icon" style="background:#E6F8F5; color:#0F766E;">📇</div>
          <div>
            <div style="font-size:11px; font-weight:700; color:#64748B; text-transform:uppercase;">Rolodex Contacts</div>
            <div style="font-size:24px; font-weight:800; color:#0F172A;" id="ov-kpi-contacts">—</div>
            <div style="font-size:11px; color:#64748B;">QR & Scanned Cards</div>
          </div>
        </div>
        <div class="kpi-card" style="border-left:4px solid #8B5CF6; cursor:pointer;" data-nav="projects">
          <div class="kpi-icon" style="background:#F3E8FF; color:#7E22CE;">🚀</div>
          <div>
            <div style="font-size:11px; font-weight:700; color:#64748B; text-transform:uppercase;">Chapter Projects</div>
            <div style="font-size:24px; font-weight:800; color:#0F172A;" id="ov-kpi-projects">4</div>
            <div style="font-size:11px; color:#64748B;">2027 Plan of Action</div>
          </div>
        </div>
        <div class="kpi-card" style="border-left:4px solid #F37023; cursor:pointer;" data-nav="calendar">
          <div class="kpi-icon" style="background:#FFEDD5; color:#C2410C;">📅</div>
          <div>
            <div style="font-size:11px; font-weight:700; color:#64748B; text-transform:uppercase;">Next Milestone</div>
            <div style="font-size:14px; font-weight:800; color:#0F172A; margin-top:2px;" id="ov-kpi-event-title">1st LOM GBM</div>
            <div style="font-size:11px; color:#0097D8; font-weight:700;" id="ov-kpi-event-date">2027-01-15</div>
          </div>
        </div>
      </div>

      <!-- 5. 2026 BRAND RESOURCES BANNER & EFFICIENCY TRACKER -->
      <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(300px,1fr)); gap:16px;">
        <div style="background:linear-gradient(135deg,#005BAA,#0097D8); color:#fff; border-radius:18px; padding:20px; display:flex; justify-content:space-between; align-items:center; gap:14px;">
          <div>
            <div style="font-size:10px; font-weight:800; letter-spacing:0.8px; color:#BAE6FD; text-transform:uppercase;">Brand Guidelines 2026 v1.2</div>
            <h3 style="font-size:17px; font-weight:800; margin:4px 0;">Official Chapter Logo Maker</h3>
            <p style="font-size:12px; color:rgba(255,255,255,0.85);">Generate primary, secondary & 4-colourway PNG/SVG logos in 1 tap.</p>
          </div>
          <button class="ov-nav-btn" data-nav="resources" style="background:#fff; color:#005BAA; border:none; padding:10px 16px; border-radius:12px; font-size:12.5px; font-weight:800; cursor:pointer; flex-shrink:0;">Open Studio</button>
        </div>

        <div class="card-premium" style="padding:20px; display:flex; flex-direction:column; justify-content:center;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
            <span style="font-size:14px; font-weight:800; color:#0F172A;">⭐ 100% Efficiency 2027 Tracker</span>
            <span style="font-size:12px; font-weight:800; color:#0097D8;">72% On Track</span>
          </div>
          <div style="height:10px; background:#E2E8F0; border-radius:99px; overflow:hidden; margin-bottom:8px;">
            <div style="width:72%; height:100%; background:linear-gradient(90deg,#005BAA,#36BBA6); border-radius:99px;"></div>
          </div>
          <div style="display:flex; justify-content:space-between; font-size:11.5px; color:#64748B;">
            <span>GBM, Budget & TOYP Milestones</span>
            <button class="ov-nav-btn" data-nav="calendar" style="background:none; border:none; color:#0097D8; font-weight:700; cursor:pointer; font-size:11.5px;">View Calendar →</button>
          </div>
        </div>
      </div>

      <!-- 6. LEADERSHIP MODULES GRID -->
      <div class="card-premium" style="padding:22px;">
        <h3 style="font-size:16px; font-weight:800; color:#0F172A; margin-bottom:14px;">All Leadership Modules</h3>
        <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(190px,1fr)); gap:12px;">
          ${[
            { id: 'projects', icon: '🚀', title: 'Projects & KPIs', desc: 'Track Community, Business & Individual impact' },
            { id: 'lgb', icon: '🪪', title: 'Board & Officers', desc: 'Executive roster, Past Presidents & access' },
            { id: 'celebrations', icon: '🎉', title: 'Celebration Flyers', desc: 'Auto birthday & anniversary wishes' },
            { id: 'flyers', icon: '⚡', title: 'Flyer Studio', desc: '20 templates with 1:1 & 4:5 live compositor' },
            { id: 'store', icon: '🛍️', title: 'Vendor Store', desc: 'Mementoes, standees & chapter apparel' },
            { id: 'frames', icon: '📸', title: 'Photo Frames', desc: 'Custom chapter portrait frame overlays' },
            { id: 'website_portal', icon: '🌐', title: 'Chapter Website', desc: 'Configure public chapter homepage' },
            { id: 'profile', icon: '👤', title: 'Profile & Card', desc: '3D Digital ID, portrait & chapter logo' }
          ].map(m => `
            <button class="ov-nav-btn" data-nav="${m.id}" style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:14px; padding:16px; text-align:left; cursor:pointer; transition:all 0.15s;">
              <div style="font-size:24px; margin-bottom:8px;">${m.icon}</div>
              <div style="font-size:13.5px; font-weight:800; color:#0F172A; margin-bottom:3px;">${m.title}</div>
              <div style="font-size:11.5px; color:#64748B; line-height:1.35;">${m.desc}</div>
            </button>
          `).join('')}
        </div>
      </div>
    </div>
  `;

  function handleNav(dest) {
    if (dest === 'qr') {
      if (onOpenQrExchange) onOpenQrExchange();
    } else if (onNavigate) {
      onNavigate(dest);
    }
  }

  container.querySelector('#ov-btn-qr')?.addEventListener('click', () => handleNav('qr'));
  container.querySelector('#ov-btn-refresh')?.addEventListener('click', loadLiveMetrics);
  container.querySelectorAll('.ov-quick-btn, .ov-nav-btn, .kpi-card[data-nav]').forEach(el => {
    el.addEventListener('click', () => handleNav(el.getAttribute('data-nav')));
  });
  container.querySelector('#ov-celebration-banner')?.addEventListener('click', () => handleNav('celebrations'));

  async function loadLiveMetrics() {
    const headers = token ? { Authorization: `Bearer ${token}` } : {};
    const savedProjectsKey = `lead360_projects_${user.chapterId || 'default'}`;
    try {
      const storedProjects = JSON.parse(localStorage.getItem(savedProjectsKey) || 'null');
      if (Array.isArray(storedProjects)) {
        const el = document.getElementById('ov-kpi-projects');
        if (el) el.textContent = String(storedProjects.length);
      }
    } catch (_) {}

    const [memRes, contRes, calRes, celebRes] = await Promise.all([
      fetch('/api/members', { headers }).then(r => r.json()).catch(() => null),
      fetch('/api/contacts', { headers }).then(r => r.json()).catch(() => null),
      fetch('/api/templates/calendar/events', { headers }).then(r => r.json()).catch(() => null),
      fetch('/api/members/celebrations', { headers }).then(r => r.json()).catch(() => null)
    ]);

    if (memRes?.success && Array.isArray(memRes.members)) {
      const active = memRes.members.filter(m => (m.status || 'Active').toLowerCase() === 'active').length;
      const pending = memRes.members.filter(m => (m.status || '').toLowerCase() === 'pending').length;
      const mEl = document.getElementById('ov-kpi-members');
      const pEl = document.getElementById('ov-kpi-pending');
      if (mEl) mEl.textContent = String(active);
      if (pEl) pEl.textContent = pending > 0 ? `${pending} pending approval` : 'All members synced';
    }

    if (contRes?.success && Array.isArray(contRes.contacts)) {
      const cEl = document.getElementById('ov-kpi-contacts');
      if (cEl) cEl.textContent = String(contRes.contacts.length);
    }

    if (calRes?.success && Array.isArray(calRes.events) && calRes.events.length > 0) {
      const next = calRes.events[0];
      const tEl = document.getElementById('ov-kpi-event-title');
      const dEl = document.getElementById('ov-kpi-event-date');
      if (tEl) tEl.textContent = next.title;
      if (dEl) dEl.textContent = next.targetDate;
    }

    if (celebRes?.success && celebRes.data) {
      const d = celebRes.data;
      if (d.todayCount > 0) {
        const banner = document.getElementById('ov-celebration-banner');
        const names = [...(d.todayBirthdays || []), ...(d.todayAnniversaries || [])].map(x => x.name).slice(0, 3).join(', ');
        if (banner) banner.style.display = 'block';
        const titleEl = document.getElementById('ov-celeb-title');
        const subEl = document.getElementById('ov-celeb-sub');
        if (titleEl) titleEl.textContent = `🎉 ${d.todayCount} Chapter Celebration${d.todayCount > 1 ? 's' : ''} Today!`;
        if (subEl && names) subEl.textContent = `${names} — Tap to generate & send a WhatsApp greeting flyer.`;
      }
    }
  }

  loadLiveMetrics();
}
