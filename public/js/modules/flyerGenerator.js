import { CanvasRenderer } from './canvasRenderer.js';
import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * President Flyer Studio & 300 DPI Compositor (Matches iOS PresidentFlyerStudioView.swift)
 * - Mode Switcher: Catalogue Grid (with dynamic Category Pills) vs Live Studio
 * - Aspect Ratio Switcher: 1:1 Square (1080x1080) vs 4:5 Story (1080x1350)
 * - Quick Venue Presets, Auto-branded Chapter Logo & Leader Portrait sync
 * - Full-screen Zoom Preview, 1-Tap PNG Download & 1-Tap WhatsApp Share
 */

const VENUE_PRESETS = [
  'Chapter Secretariat Hall',
  'Hotel Fortune Select Grand Ridge',
  'Convention Ballroom',
  'Chamber Auditorium',
  'Virtual / Zoom Meeting'
];

export function renderFlyerGenerator(container, user) {
  const token = localStorage.getItem('lead360_token');

  let templates = [];
  let selectedCategory = 'All';
  let studioMode = 0; // 0: Catalogue Grid, 1: Live Studio
  let aspectRatio = '1:1'; // '1:1' | '4:5'
  let currentTemplate = null;

  const formValues = {
    chapterLogo: resolveAssetUrl(user.chapterLogoUrl || user.chapterLogo || '/assets/logo.png'),
    presidentPhoto: resolveAssetUrl(user.photoUrl || user.profilePhotoUrl || '/assets/president_profile.jpg'),
    president_name: user.name || 'Chapter President',
    event_date_time: 'Sunday, 15th Jan 2027 • 6:30 PM',
    event_venue: 'Chapter Secretariat Hall',
    chief_guest: 'Rajesh Singhania (National President)'
  };

  function getDimensions() {
    return aspectRatio === '4:5' ? { width: 1080, height: 1350 } : { width: 1080, height: 1080 };
  }

  async function loadTemplates() {
    try {
      const res = await fetch('/api/templates', {
        headers: { Authorization: `Bearer ${token}` }
      });
      const data = await res.json();
      if (data.success && Array.isArray(data.templates) && data.templates.length > 0) {
        templates = data.templates;
        currentTemplate = templates[0];
      }
    } catch (_) {}
    render();
  }

  function getCategories() {
    const uniq = Array.from(new Set(templates.map(t => t.category).filter(Boolean))).sort();
    return ['All', ...uniq];
  }

  function getFilteredTemplates() {
    if (selectedCategory === 'All') return templates;
    return templates.filter(t => (t.category || '').toLowerCase() === selectedCategory.toLowerCase());
  }

  async function triggerCanvasRender() {
    const canvas = container.querySelector('#preview-canvas');
    const status = container.querySelector('#render-status');
    const dimBadge = container.querySelector('#canvas-dim-badge');
    if (!canvas || !currentTemplate) return;

    const dims = getDimensions();
    if (dimBadge) dimBadge.textContent = `${dims.width}×${dims.height} (${aspectRatio})`;
    if (status) {
      status.style.color = '#38BDF8';
      status.textContent = '⏳ Rendering 300 DPI composite...';
    }

    const renderer = new CanvasRenderer(canvas);
    try {
      await renderer.renderFlyer({
        template: currentTemplate,
        values: {
          ...formValues,
          presidentName: formValues.president_name,
          dateTime: formValues.event_date_time,
          venue: formValues.event_venue,
          chiefGuest: formValues.chief_guest
        },
        dimensions: dims
      });
      if (status) {
        status.style.color = '#10B981';
        status.textContent = '✓ High-Resolution Flyer Ready';
      }
    } catch (err) {
      if (status) {
        status.style.color = '#EF4444';
        status.textContent = `Render note: ${err.message}`;
      }
    }
  }

  function render() {
    const categories = getCategories();
    const filtered = getFilteredTemplates();

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:18px;">
        <!-- Studio Header & Switcher -->
        <div class="card-premium" style="padding:20px 24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:14px; margin-bottom:16px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">⚡ President Flyer Studio</h2>
              <p style="font-size:12.5px; color:#64748B;">Browse official templates, toggle 1:1 Square or 4:5 Story format, and export 300 DPI flyers.</p>
            </div>
            <div class="jci-segmented">
              <button class="fly-mode-btn ${studioMode === 0 ? 'active' : ''}" data-mode="0">🗂️ Catalogue (${templates.length})</button>
              <button class="fly-mode-btn ${studioMode === 1 ? 'active' : ''}" data-mode="1">⚡ Live Studio</button>
            </div>
          </div>

          ${studioMode === 0 ? `
            <div class="jci-pill-tabs">
              ${categories.map(cat => `
                <button class="jci-pill-tab fly-cat-btn ${selectedCategory === cat ? 'active' : ''}" data-cat="${escapeHtml(cat)}">${escapeHtml(cat)}</button>
              `).join('')}
            </div>
          ` : ''}
        </div>

        ${studioMode === 0 ? renderCatalogueView(filtered) : renderStudioView()}
      </div>
    `;

    container.querySelectorAll('.fly-mode-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        studioMode = Number(btn.getAttribute('data-mode'));
        if (studioMode === 1 && !currentTemplate && templates.length > 0) currentTemplate = templates[0];
        render();
      });
    });

    if (studioMode === 0) {
      container.querySelectorAll('.fly-cat-btn').forEach(btn => {
        btn.addEventListener('click', () => {
          selectedCategory = btn.getAttribute('data-cat');
          render();
        });
      });

      container.querySelectorAll('.fly-tpl-card').forEach(card => {
        card.addEventListener('click', () => {
          const id = card.getAttribute('data-id');
          currentTemplate = templates.find(t => t.id === id) || currentTemplate;
          studioMode = 1;
          render();
        });
      });
    } else {
      bindStudioEvents();
      triggerCanvasRender();
    }
  }

  function renderCatalogueView(list) {
    if (list.length === 0) {
      return `<div class="card-premium" style="text-align:center; padding:40px; color:#64748B;">Loading official flyer templates...</div>`;
    }
    return `
      <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(240px,1fr)); gap:16px;">
        ${list.map(t => {
          const active = currentTemplate?.id === t.id;
          return `
            <div class="card-premium fly-tpl-card" data-id="${escapeHtml(t.id)}" style="padding:14px; cursor:pointer; border:${active ? '2px solid #005BAA' : '1px solid #E2E8F0'};">
              <div style="aspect-ratio:1; border-radius:12px; overflow:hidden; background:#0F182E; margin-bottom:10px;">
                <img src="${escapeHtml(resolveAssetUrl(t.baseImageUrl))}" alt="${escapeHtml(t.title)}" style="width:100%; height:100%; object-fit:cover;" />
              </div>
              <span style="display:inline-block; background:#E0F2FE; color:#005BAA; font-size:10px; font-weight:800; padding:2px 8px; border-radius:10px; margin-bottom:4px;">${escapeHtml(t.category || 'Official')}</span>
              <div style="font-size:14px; font-weight:800; color:#0F172A;">${escapeHtml(t.title)}</div>
              <div style="font-size:11.5px; color:#0097D8; font-weight:700; margin-top:6px;">Use in Live Studio →</div>
            </div>
          `;
        }).join('')}
      </div>
    `;
  }

  function renderStudioView() {
    if (!currentTemplate) {
      return `<div class="card-premium" style="text-align:center; padding:40px;">No template selected.</div>`;
    }
    const layers = currentTemplate.layers || [];
    const editableLayers = layers.filter(l => {
      const tp = (l.type || '').toLowerCase();
      return !tp.includes('logo') && !tp.includes('photo');
    });

    const fieldsToRender = editableLayers.length > 0
      ? editableLayers.map(l => ({ key: (l.type || 'custom_text').toLowerCase(), label: l.label || l.type }))
      : [
          { key: 'event_title', label: 'Event Headline' },
          { key: 'event_date_time', label: '📅 Date & Time' },
          { key: 'event_venue', label: '📍 Venue Location' },
          { key: 'chief_guest', label: '🌟 Chief Guest' },
          { key: 'president_name', label: '👤 President Name' }
        ];

    return `
      <div class="card-premium" style="display:grid; grid-template-columns:repeat(auto-fit,minmax(320px,1fr)); gap:26px; align-items:start;">
        <!-- LEFT CONTROLS -->
        <div style="display:flex; flex-direction:column; gap:16px;">
          <div>
            <label style="font-size:11.5px; font-weight:800; color:#475569; text-transform:uppercase; display:block; margin-bottom:6px;">1. Active Template</label>
            <select id="flyer-template-select" class="form-control">
              ${templates.map(t => `<option value="${escapeHtml(t.id)}" ${t.id === currentTemplate.id ? 'selected' : ''}>${escapeHtml(t.title)} (${escapeHtml(t.category)})</option>`).join('')}
            </select>
          </div>

          <div>
            <label style="font-size:11.5px; font-weight:800; color:#475569; text-transform:uppercase; display:block; margin-bottom:6px;">2. Output Aspect Ratio</label>
            <div class="jci-segmented">
              <button type="button" class="fly-ratio-btn ${aspectRatio === '1:1' ? 'active' : ''}" data-ratio="1:1">1:1 Square (Post)</button>
              <button type="button" class="fly-ratio-btn ${aspectRatio === '4:5' ? 'active' : ''}" data-ratio="4:5">4:5 Story (Portrait)</button>
            </div>
          </div>

          <div>
            <label style="font-size:11.5px; font-weight:800; color:#475569; text-transform:uppercase; display:block; margin-bottom:6px;">3. Quick Venue Presets</label>
            <div style="display:flex; gap:6px; flex-wrap:wrap;">
              ${VENUE_PRESETS.map(v => `
                <button type="button" class="fly-venue-chip" data-venue="${escapeHtml(v)}" style="padding:5px 10px; border-radius:14px; font-size:11.5px; font-weight:700; border:1px solid #CBD5E1; background:#F8FAFC; color:#334155; cursor:pointer;">📍 ${escapeHtml(v)}</button>
              `).join('')}
            </div>
          </div>

          <div style="display:flex; flex-direction:column; gap:12px;">
            ${fieldsToRender.map(f => {
              if (formValues[f.key] === undefined) {
                formValues[f.key] = f.key === 'event_title' ? currentTemplate.title : '';
              }
              return `
                <div>
                  <label style="font-size:12px; font-weight:700; color:#0F172A; display:block; margin-bottom:4px;">${escapeHtml(f.label)}</label>
                  <input type="text" class="form-control fly-dyn-input" data-key="${escapeHtml(f.key)}" value="${escapeHtml(formValues[f.key])}" />
                </div>
              `;
            }).join('')}
          </div>
        </div>

        <!-- RIGHT LIVE PREVIEW -->
        <div style="display:flex; flex-direction:column; align-items:center;">
          <div style="width:100%; background:#0F182E; border-radius:16px; padding:16px; text-align:center;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
              <span style="font-size:12px; font-weight:700; color:#94A3B8;">Instant Canvas Composite</span>
              <span id="canvas-dim-badge" style="font-size:10.5px; background:rgba(255,255,255,0.12); color:#CBD5E1; padding:3px 8px; border-radius:6px;">1080×1080</span>
            </div>
            <canvas id="preview-canvas" style="max-width:100%; max-height:480px; border-radius:8px; cursor:zoom-in;"></canvas>
            <div id="render-status" style="font-size:12px; color:#10B981; margin-top:10px; font-weight:700;">✓ Ready</div>
          </div>

          <div style="width:100%; margin-top:14px; display:grid; grid-template-columns:1fr 1fr; gap:12px;">
            <button id="btn-download-flyer" class="btn-primary" style="background:#10B981;">⬇️ Download PNG</button>
            <button id="btn-whatsapp-share" class="btn-primary" style="background:#25D366;">💬 Share WhatsApp</button>
          </div>
        </div>
      </div>
    `;
  }

  function bindStudioEvents() {
    container.querySelector('#flyer-template-select')?.addEventListener('change', (e) => {
      currentTemplate = templates.find(t => t.id === e.target.value) || currentTemplate;
      render();
    });

    container.querySelectorAll('.fly-ratio-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        aspectRatio = btn.getAttribute('data-ratio');
        render();
      });
    });

    container.querySelectorAll('.fly-venue-chip').forEach(chip => {
      chip.addEventListener('click', () => {
        const v = chip.getAttribute('data-venue');
        formValues.event_venue = v;
        const venueInput = container.querySelector('.fly-dyn-input[data-key="event_venue"]');
        if (venueInput) venueInput.value = v;
        triggerCanvasRender();
      });
    });

    container.querySelectorAll('.fly-dyn-input').forEach(inp => {
      inp.addEventListener('input', (e) => {
        formValues[inp.getAttribute('data-key')] = e.target.value;
        triggerCanvasRender();
      });
    });

    container.querySelector('#preview-canvas')?.addEventListener('click', () => {
      const canvas = container.querySelector('#preview-canvas');
      if (!canvas) return;
      const modalRoot = document.getElementById('global-modal-root') || document.body;
      const overlay = document.createElement('div');
      overlay.className = 'jci-modal-backdrop';
      overlay.innerHTML = `
        <div style="position:relative; max-width:92vw; max-height:92vh;">
          <img src="${canvas.toDataURL('image/png', 1.0)}" style="max-width:90vw; max-height:88vh; border-radius:14px; box-shadow:0 24px 60px rgba(0,0,0,0.6);" />
          <button style="position:absolute; top:-12px; right:-12px; width:36px; height:36px; border-radius:50%; border:none; background:#fff; font-weight:800; cursor:pointer;">✕</button>
        </div>
      `;
      overlay.addEventListener('click', () => overlay.remove());
      modalRoot.appendChild(overlay);
    });

    container.querySelector('#btn-download-flyer')?.addEventListener('click', () => {
      const canvas = container.querySelector('#preview-canvas');
      if (!canvas) return;
      const link = document.createElement('a');
      link.download = `${(user.chapterName || 'Chapter').replace(/\s+/g, '_')}_Flyer_${Date.now()}.png`;
      link.href = canvas.toDataURL('image/png', 1.0);
      link.click();
    });

    container.querySelector('#btn-whatsapp-share')?.addEventListener('click', () => {
      const title = currentTemplate?.title || 'Official Chapter Event';
      const message = encodeURIComponent(
        `🏛️ *${user.chapterName || 'Chapter Workspace'}*\n` +
        `📢 *${title}*\n\n` +
        (formValues.event_date_time ? `📅 *Date & Time:* ${formValues.event_date_time}\n` : '') +
        (formValues.event_venue ? `📍 *Venue:* ${formValues.event_venue}\n` : '') +
        `👤 *President:* ${formValues.president_name || user.name}\n\n` +
        `_Generated via Lead 360_`
      );
      window.open(`https://wa.me/?text=${message}`, '_blank');
    });
  }

  loadTemplates();
}
