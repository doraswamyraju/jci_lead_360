import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * Member Celebrations & Automated Flyer Studio (Matches iOS CelebrationFlyersView.swift)
 * - Fetches live birthdays & anniversaries from /api/members/celebrations
 * - Auto-composites 1080x1080 celebratory flyers using member photo or monogram circle fallback
 * - 1-tap Download PNG & 1-tap WhatsApp Wish
 */

export function renderCelebrationsModule(container, user, { preselectedMember, onClearPreselected } = {}) {
  const token = localStorage.getItem('lead360_token');
  const headers = token ? { Authorization: `Bearer ${token}` } : {};

  let selectedTab = 0; // 0: Birthdays, 1: Anniversaries
  let data = { todayBirthdays: [], todayAnniversaries: [], upcomingBirthdays: [], upcomingAnniversaries: [] };
  let templates = [];
  let selectedMember = preselectedMember || null;
  let selectedTemplate = null;
  let isLoading = true;

  if (preselectedMember && onClearPreselected) {
    if (!preselectedMember.dob && preselectedMember.anniversaryDate) selectedTab = 1;
    onClearPreselected();
  }

  function loadImg(src) {
    return new Promise((resolve, reject) => {
      if (!src) return reject(new Error('empty'));
      const img = new Image();
      img.crossOrigin = 'anonymous';
      img.onload = () => resolve(img);
      img.onerror = () => reject(new Error('load failed'));
      img.src = src;
    });
  }

  async function loadAll() {
    isLoading = true;
    render();
    const [celRes, tplRes] = await Promise.all([
      fetch('/api/members/celebrations', { headers }).then(r => r.json()).catch(() => null),
      fetch('/api/templates', { headers }).then(r => r.json()).catch(() => null)
    ]);

    if (celRes?.success && celRes.data) {
      data = celRes.data;
    }
    if (tplRes?.success && Array.isArray(tplRes.templates)) {
      templates = tplRes.templates;
    }

    if (!selectedMember) {
      selectedMember =
        data.todayBirthdays?.[0] ||
        data.upcomingBirthdays?.[0] ||
        data.todayAnniversaries?.[0] ||
        data.upcomingAnniversaries?.[0] ||
        null;
    }

    pickDefaultTemplate();
    isLoading = false;
    render();
  }

  function getMatchingTemplates() {
    const keyword = selectedTab === 0 ? 'birthday' : 'anniversar';
    const filtered = templates.filter(t =>
      (t.category || '').toLowerCase().includes(keyword) || (t.title || '').toLowerCase().includes(keyword)
    );
    return filtered.length > 0 ? filtered : templates;
  }

  function pickDefaultTemplate() {
    const list = getMatchingTemplates();
    selectedTemplate = list[0] || null;
  }

  async function compositeFlyer() {
    const canvas = container.querySelector('#cel-canvas');
    if (!canvas || !selectedMember) return;
    const ctx = canvas.getContext('2d');
    const size = 1080;
    canvas.width = size;
    canvas.height = size;

    const isBirthday = selectedTab === 0;
    const fallbackBg = isBirthday ? '/assets/tpl_birthday_gold_bg.png' : '/assets/tpl_anniversary_gold_bg.png';
    const bgSrc = resolveAssetUrl(selectedTemplate?.baseImageUrl || fallbackBg);

    try {
      const bg = await loadImg(bgSrc);
      ctx.drawImage(bg, 0, 0, size, size);
    } catch {
      const grad = ctx.createLinearGradient(0, 0, size, size);
      grad.addColorStop(0, '#0F182E');
      grad.addColorStop(0.55, '#132247');
      grad.addColorStop(1, '#005BAA');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, size, size);
    }

    // Subtle dark gradient scrim at bottom for high contrast text
    const scrim = ctx.createLinearGradient(0, 620, 0, size);
    scrim.addColorStop(0, 'rgba(15,24,46,0)');
    scrim.addColorStop(1, 'rgba(15,24,46,0.88)');
    ctx.fillStyle = scrim;
    ctx.fillRect(0, 620, size, size - 620);

    // Chapter Logo top-left
    try {
      const logo = await loadImg(resolveAssetUrl(user.chapterLogoUrl || '/assets/logo.png'));
      const ratio = Math.min(220 / logo.naturalWidth, 88 / logo.naturalHeight);
      const nw = logo.naturalWidth * ratio;
      const nh = logo.naturalHeight * ratio;
      ctx.fillStyle = 'rgba(255,255,255,0.92)';
      ctx.beginPath();
      ctx.roundRect(54, 48, nw + 24, nh + 18, 14);
      ctx.fill();
      ctx.drawImage(logo, 66, 57, nw, nh);
    } catch (_) {}

    // Header Badge
    ctx.save();
    ctx.textAlign = 'center';
    ctx.fillStyle = '#FCD34D';
    ctx.font = '800 32px "Plus Jakarta Sans", sans-serif';
    ctx.shadowColor = 'rgba(0,0,0,0.7)';
    ctx.shadowBlur = 10;
    ctx.fillText(isBirthday ? 'HAPPY BIRTHDAY' : 'HAPPY ANNIVERSARY', size / 2, 195);
    ctx.restore();

    // 360x360 Member Portrait or Monogram Circle Fallback
    const cx = size / 2;
    const cy = 430;
    const radius = 175;
    let drewPhoto = false;

    if (selectedMember.photoUrl) {
      try {
        const photo = await loadImg(resolveAssetUrl(selectedMember.photoUrl));
        ctx.save();
        ctx.beginPath();
        ctx.arc(cx, cy, radius, 0, Math.PI * 2);
        ctx.closePath();
        ctx.clip();
        ctx.drawImage(photo, cx - radius, cy - radius, radius * 2, radius * 2);
        ctx.restore();
        drewPhoto = true;
      } catch (_) {}
    }

    if (!drewPhoto) {
      const grad = ctx.createLinearGradient(cx - radius, cy - radius, cx + radius, cy + radius);
      grad.addColorStop(0, '#0097D8');
      grad.addColorStop(1, '#36BBA6');
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(cx, cy, radius, 0, Math.PI * 2);
      ctx.fill();

      const initials = (selectedMember.name || 'JC')
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map(w => w[0].toUpperCase())
        .join('');
      ctx.fillStyle = '#FFFFFF';
      ctx.font = '800 116px "Plus Jakarta Sans", sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(initials, cx, cy);
    }

    // Gold/Cyan ring around portrait
    ctx.strokeStyle = '#FCD34D';
    ctx.lineWidth = 10;
    ctx.beginPath();
    ctx.arc(cx, cy, radius + 4, 0, Math.PI * 2);
    ctx.stroke();

    // Member Name & Designation
    ctx.save();
    ctx.textAlign = 'center';
    ctx.textBaseline = 'alphabetic';
    ctx.shadowColor = 'rgba(0,0,0,0.85)';
    ctx.shadowBlur = 12;
    ctx.fillStyle = '#FFFFFF';
    ctx.font = '800 50px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(selectedMember.name || 'Chapter Member', size / 2, 705);

    ctx.fillStyle = '#BAE6FD';
    ctx.font = '600 28px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(selectedMember.businessName || selectedMember.role || user.chapterName || 'Chapter Member', size / 2, 755);

    ctx.fillStyle = '#E2E8F0';
    ctx.font = '500 25px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(
      isBirthday
        ? 'Wishing you a year filled with leadership, joy & success!'
        : 'Wishing you endless happiness and togetherness!',
      size / 2,
      835
    );

    // President Sign-off
    ctx.fillStyle = '#36BBA6';
    ctx.font = '700 26px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(`Warm Wishes • ${user.name || 'Chapter President'}`, size / 2, 955);
    ctx.fillStyle = '#CBD5E1';
    ctx.font = '600 22px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(user.chapterName || 'Chapter Executive Board', size / 2, 995);
    ctx.restore();
  }

  function renderMemberChips(list, emptyLabel) {
    if (!list || list.length === 0) {
      return `<div style="font-size:12.5px; color:#64748B; padding:10px 0;">${emptyLabel}</div>`;
    }
    return `
      <div style="display:flex; gap:10px; flex-wrap:wrap;">
        ${list.map(m => {
          const active = selectedMember && selectedMember.id === m.id;
          return `
            <button class="cel-mem-btn" data-id="${escapeHtml(m.id)}" style="
              display:flex; align-items:center; gap:8px; padding:8px 14px; border-radius:14px; cursor:pointer;
              border:1.5px solid ${active ? '#005BAA' : '#E2E8F0'};
              background:${active ? '#E0F2FE' : '#FFFFFF'};
            ">
              <span style="width:30px; height:30px; border-radius:50%; background:#005BAA; color:#fff; display:flex; align-items:center; justify-content:center; font-size:12px; font-weight:800;">${escapeHtml((m.name || 'M').charAt(0))}</span>
              <span style="text-align:left;">
                <div style="font-size:12.5px; font-weight:800; color:#0F172A;">${escapeHtml(m.name)}</div>
                <div style="font-size:10.5px; color:#64748B;">${m.daysUntil === 0 ? '🎂 Today!' : m.daysUntil ? `In ${m.daysUntil} days` : escapeHtml(m.dob || m.anniversaryDate || '')}</div>
              </span>
            </button>
          `;
        }).join('')}
      </div>
    `;
  }

  function render() {
    const todayList = selectedTab === 0 ? data.todayBirthdays : data.todayAnniversaries;
    const upcomingList = selectedTab === 0 ? data.upcomingBirthdays : data.upcomingAnniversaries;
    const tplList = getMatchingTemplates();

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:18px;">
        <div class="card-premium" style="padding:20px 24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:16px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">🎉 Celebration Flyers Studio</h2>
              <p style="font-size:12.5px; color:#64748B;">Auto-detects member birthdays & anniversaries and generates 1-tap 300 DPI WhatsApp flyers.</p>
            </div>
            <div class="jci-segmented">
              <button class="cel-tab-btn ${selectedTab === 0 ? 'active' : ''}" data-tab="0">🎂 Birthdays</button>
              <button class="cel-tab-btn ${selectedTab === 1 ? 'active' : ''}" data-tab="1">💍 Anniversaries</button>
            </div>
          </div>

          ${isLoading ? `<div style="color:#64748B; font-size:13px;">Loading chapter celebrations...</div>` : `
            <div style="margin-bottom:14px;">
              <div style="font-size:11px; font-weight:800; color:#D97706; text-transform:uppercase; margin-bottom:6px;">Today's Celebrations (${todayList.length})</div>
              ${renderMemberChips(todayList, 'No celebrations scheduled for today.')}
            </div>
            <div>
              <div style="font-size:11px; font-weight:800; color:#005BAA; text-transform:uppercase; margin-bottom:6px;">Upcoming (Next 30 Days: ${upcomingList.length})</div>
              ${renderMemberChips(upcomingList, 'No upcoming celebrations in the next 30 days. Add DOB / Anniversary dates in Members.')}
            </div>
          `}
        </div>

        ${selectedMember ? `
          <div class="card-premium" style="display:grid; grid-template-columns:repeat(auto-fit,minmax(310px,1fr)); gap:24px; align-items:start;">
            <div>
              <h3 style="font-size:17px; font-weight:800; color:#0F182E; margin-bottom:6px;">Selected: ${escapeHtml(selectedMember.name)}</h3>
              <p style="font-size:12.5px; color:#64748B; margin-bottom:16px;">Choose a celebration backdrop and export or share instantly.</p>

              <label style="font-size:12px; font-weight:700; display:block; margin-bottom:6px;">Celebration Template</label>
              <select id="cel-tpl-select" class="form-control" style="margin-bottom:16px;">
                ${tplList.length > 0
                  ? tplList.map(t => `<option value="${escapeHtml(t.id)}" ${selectedTemplate?.id === t.id ? 'selected' : ''}>${escapeHtml(t.title)}</option>`).join('')
                  : `<option value="">Default Chapter Celebration Backdrop</option>`}
              </select>

              <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                <button id="cel-btn-download" class="btn-primary" style="background:#10B981;">⬇️ Save PNG</button>
                <button id="cel-btn-wa" class="btn-primary" style="background:#25D366;">💬 WhatsApp Wish</button>
              </div>
            </div>

            <div style="background:#0F182E; border-radius:16px; padding:14px; text-align:center;">
              <canvas id="cel-canvas" style="max-width:100%; width:380px; border-radius:10px; box-shadow:0 8px 24px rgba(0,0,0,0.45);"></canvas>
            </div>
          </div>
        ` : ''}
      </div>
    `;

    container.querySelectorAll('.cel-tab-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedTab = Number(btn.getAttribute('data-tab'));
        selectedMember = (selectedTab === 0
          ? (data.todayBirthdays?.[0] || data.upcomingBirthdays?.[0])
          : (data.todayAnniversaries?.[0] || data.upcomingAnniversaries?.[0])) || null;
        pickDefaultTemplate();
        render();
      });
    });

    container.querySelectorAll('.cel-mem-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const pool = [...(data.todayBirthdays || []), ...(data.upcomingBirthdays || []), ...(data.todayAnniversaries || []), ...(data.upcomingAnniversaries || [])];
        if (preselectedMember) pool.push(preselectedMember);
        selectedMember = pool.find(m => m.id === id) || selectedMember;
        render();
      });
    });

    container.querySelector('#cel-tpl-select')?.addEventListener('change', (e) => {
      selectedTemplate = templates.find(t => t.id === e.target.value) || null;
      compositeFlyer();
    });

    container.querySelector('#cel-btn-download')?.addEventListener('click', () => {
      const canvas = container.querySelector('#cel-canvas');
      if (!canvas) return;
      const link = document.createElement('a');
      link.download = `Chapter_Wish_${(selectedMember?.name || 'Member').replace(/\s+/g, '_')}.png`;
      link.href = canvas.toDataURL('image/png', 1.0);
      link.click();
    });

    container.querySelector('#cel-btn-wa')?.addEventListener('click', () => {
      const cleanPhone = (selectedMember?.phone || '').replace(/[^0-9]/g, '');
      const wishType = selectedTab === 0 ? 'Happy Birthday' : 'Happy Anniversary';
      const msg = encodeURIComponent(
        `🎉 *${wishType}, ${selectedMember?.name || 'Dear Member'}!*\n\n` +
        `Warm greetings from *${user.name}* & all members of *${user.chapterName || 'our Chapter'}*!\n` +
        `_Sent via Lead 360_`
      );
      window.open(cleanPhone ? `https://wa.me/${cleanPhone}?text=${msg}` : `https://wa.me/?text=${msg}`, '_blank');
    });

    if (selectedMember) {
      compositeFlyer();
    }
  }

  loadAll();
}
