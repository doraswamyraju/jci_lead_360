import { buildExchangeUrl, renderQrToCanvas } from './qrHelper.js';
import { escapeHtml } from './authService.js';

const DEFAULT_EVENT_PRESETS = [
  'Installation 2027',
  'Zonecon 2027',
  'GBM #1',
  'B2B Networking Expo'
];

export function openExchangeQrModal(user, { onOpenScanner } = {}) {
  const modalRoot = document.getElementById('global-modal-root') || document.body;
  const storageKey = `lead360_custom_qr_events_${user.id || 'usr_pres_01'}`;

  let savedCustomEvents = [];
  try {
    savedCustomEvents = JSON.parse(localStorage.getItem(storageKey) || '[]');
  } catch (e) {
    savedCustomEvents = [];
  }

  let selectedEventName = '';
  let showCustomInput = false;

  const overlay = document.createElement('div');
  overlay.className = 'jci-modal-backdrop';

  function getEventOptions() {
    const merged = [];
    [...savedCustomEvents, ...DEFAULT_EVENT_PRESETS].forEach((ev) => {
      if (ev && !merged.some((x) => x.toLowerCase() === ev.toLowerCase())) {
        merged.push(ev);
      }
    });
    return merged;
  }

  function render() {
    const userId = user.id || 'usr_pres_01';
    const url = buildExchangeUrl(userId, selectedEventName);
    const options = getEventOptions();

    overlay.innerHTML = `
      <div class="jci-modal-card" role="dialog" aria-modal="true" style="max-width: 470px;">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; margin-bottom:16px;">
          <div style="display:flex; align-items:center; gap:10px;">
            <div style="width:40px; height:40px; border-radius:50%; background:linear-gradient(135deg,#0097D8,#002F6C); display:flex; align-items:center; justify-content:center; color:#fff; font-size:18px; font-weight:800;">QR</div>
            <div>
              <h3 style="font-size:17px; font-weight:800; color:#0F182E; margin:0;">Reciprocal Contact Exchange</h3>
              <p style="font-size:12px; color:#64748B; margin:2px 0 0;">${escapeHtml(user.name)} • ${escapeHtml(user.chapterName || 'Partner Chapter')}</p>
            </div>
          </div>
          <button id="qr-modal-close" style="background:#f1f5f9; border:none; width:34px; height:34px; border-radius:50%; font-size:16px; font-weight:800; color:#475569; cursor:pointer;">✕</button>
        </div>

        <!-- Event Selector / Custom Event QR Creator -->
        <div style="background:#F6F8FC; border:1px solid #E2E8F0; border-radius:14px; padding:14px; margin-bottom:16px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
            <span style="font-size:11px; font-weight:800; text-transform:uppercase; color:#64748B; letter-spacing:0.4px;">Event / Program Tag (Optional)</span>
            <button id="btn-toggle-custom-ev" style="background:none; border:none; font-size:12px; font-weight:700; color:#0097D8; cursor:pointer;">+ Custom Event</button>
          </div>
          <div style="display:flex; gap:6px; flex-wrap:wrap;">
            <button class="qr-ev-pill ${selectedEventName === '' ? 'active' : ''}" data-ev="" style="padding:5px 11px; border-radius:16px; font-size:11.5px; font-weight:700; border:1px solid ${selectedEventName === '' ? '#005BAA' : '#CBD5E1'}; background:${selectedEventName === '' ? '#005BAA' : '#fff'}; color:${selectedEventName === '' ? '#fff' : '#334155'}; cursor:pointer;">General Card</button>
            ${options.map((ev) => {
              const active = selectedEventName === ev;
              return `<button class="qr-ev-pill" data-ev="${escapeHtml(ev)}" style="padding:5px 11px; border-radius:16px; font-size:11.5px; font-weight:700; border:1px solid ${active ? '#005BAA' : '#CBD5E1'}; background:${active ? '#005BAA' : '#fff'}; color:${active ? '#fff' : '#334155'}; cursor:pointer;">${escapeHtml(ev)}</button>`;
            }).join('')}
          </div>
          ${showCustomInput ? `
            <div style="display:flex; gap:8px; margin-top:10px;">
              <input type="text" id="qr-custom-ev-input" placeholder="e.g. Annual Chapter Expo 2027" style="flex:1; padding:8px 12px; border:1px solid #CBD5E1; border-radius:10px; font-size:12.5px;" />
              <button id="qr-save-custom-ev" style="background:#005BAA; color:#fff; border:none; padding:8px 14px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">Add</button>
            </div>
          ` : ''}
        </div>

        <!-- QR Canvas -->
        <div style="display:flex; flex-direction:column; align-items:center; background:#ffffff; border:1px solid #E2E8F0; border-radius:18px; padding:18px; margin-bottom:16px;">
          ${selectedEventName ? `<span style="background:#E6F8F5; color:#0F766E; border:1px solid #99F6E4; padding:4px 12px; border-radius:20px; font-size:11px; font-weight:800; margin-bottom:10px;">📌 Auto-Tag: ${escapeHtml(selectedEventName)}</span>` : ''}
          <canvas id="exchange-qr-canvas" style="width:220px; height:220px; border-radius:10px;"></canvas>
          <div style="font-size:11px; color:#64748B; word-break:break-all; text-align:center; margin-top:10px; background:#F8FAFC; padding:6px 10px; border-radius:8px; width:100%;">${escapeHtml(url)}</div>
        </div>

        <!-- Action Buttons -->
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-bottom:10px;">
          <button id="qr-btn-copy" style="padding:11px; border-radius:12px; border:1px solid #CBD5E1; background:#F8FAFC; color:#0F172A; font-size:12.5px; font-weight:700; cursor:pointer;">📋 Copy Link</button>
          <button id="qr-btn-download" style="padding:11px; border-radius:12px; border:none; background:#005BAA; color:#fff; font-size:12.5px; font-weight:700; cursor:pointer;">⬇️ Save PNG</button>
        </div>
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
          <a href="${escapeHtml(url)}" target="_blank" rel="noopener" style="text-align:center; text-decoration:none; padding:11px; border-radius:12px; border:1px solid #BAE6FD; background:#F0F9FF; color:#0369A1; font-size:12.5px; font-weight:700;">🌐 Preview Card</a>
          <button id="qr-btn-rolodex" style="padding:11px; border-radius:12px; border:none; background:linear-gradient(90deg,#0097D8,#36BBA6); color:#fff; font-size:12.5px; font-weight:700; cursor:pointer;">📇 Open Rolodex</button>
        </div>
      </div>
    `;

    const qrCanvas = overlay.querySelector('#exchange-qr-canvas');
    renderQrToCanvas(qrCanvas, url, 600);

    overlay.querySelector('#qr-modal-close').addEventListener('click', close);
    overlay.querySelector('#btn-toggle-custom-ev').addEventListener('click', () => {
      showCustomInput = !showCustomInput;
      render();
    });

    overlay.querySelectorAll('.qr-ev-pill').forEach((btn) => {
      btn.addEventListener('click', () => {
        selectedEventName = btn.getAttribute('data-ev') || '';
        render();
      });
    });

    const saveCustomBtn = overlay.querySelector('#qr-save-custom-ev');
    if (saveCustomBtn) {
      saveCustomBtn.addEventListener('click', () => {
        const val = (overlay.querySelector('#qr-custom-ev-input')?.value || '').trim();
        if (!val) return;
        if (!savedCustomEvents.some((x) => x.toLowerCase() === val.toLowerCase())) {
          savedCustomEvents.unshift(val);
          localStorage.setItem(storageKey, JSON.stringify(savedCustomEvents.slice(0, 12)));
        }
        selectedEventName = val;
        showCustomInput = false;
        render();
      });
    }

    overlay.querySelector('#qr-btn-copy').addEventListener('click', async (e) => {
      try {
        await navigator.clipboard.writeText(url);
        e.currentTarget.textContent = '✓ Link Copied!';
      } catch {
        e.currentTarget.textContent = 'Copy Failed';
      }
    });

    overlay.querySelector('#qr-btn-download').addEventListener('click', () => {
      const link = document.createElement('a');
      const slug = (selectedEventName || 'digital_card').replace(/[^a-z0-9]+/gi, '_').toLowerCase();
      link.download = `Lead360_QR_${slug}.png`;
      link.href = qrCanvas.toDataURL('image/png', 1.0);
      link.click();
    });

    overlay.querySelector('#qr-btn-rolodex').addEventListener('click', () => {
      close();
      if (onOpenScanner) onOpenScanner();
    });
  }

  function close() {
    overlay.remove();
  }

  overlay.addEventListener('click', (e) => {
    if (e.target === overlay) close();
  });

  modalRoot.appendChild(overlay);
  render();
}
