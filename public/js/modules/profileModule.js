import { escapeHtml, resolveAssetUrl } from './authService.js';
import { buildExchangeUrl, renderQrToCanvas } from './qrHelper.js';

/**
 * President Profile & 3D Interactive Digital Business Card (Matches iOS ProfileView.swift)
 * - 3D flip card (front: portrait + chapter + role, back: live Exchange QR)
 * - LO Chapter settings + Chapter Logo upload -> /api/users/chapter-details
 * - Personal Leader settings + Portrait upload -> /api/users/officer-details
 */

export function renderProfileModule(container, user, { onUserUpdated } = {}) {
  const token = localStorage.getItem('lead360_token');
  const headers = token ? { Authorization: `Bearer ${token}` } : {};

  let isFlipped = false;
  let statusMsg = '';
  let photoUrl = user.photoUrl || user.profilePhotoUrl || '';
  let chapterLogoUrl = user.chapterLogoUrl || '/assets/logo.png';
  let chapterEmail = '';
  let chapterPhone = '';

  async function loadDetails() {
    try {
      const res = await fetch('/api/users/chapter-details', { headers });
      const data = await res.json();
      if (data.success && data.chapter) {
        if (data.chapter.logoUrl) chapterLogoUrl = data.chapter.logoUrl;
        chapterEmail = data.chapter.email || '';
        chapterPhone = data.chapter.phone || '';
        render();
      }
    } catch (_) {}
  }

  async function uploadImageFile(file) {
    const fd = new FormData();
    fd.append('file', file);
    const res = await fetch('/api/upload', { method: 'POST', headers, body: fd });
    const data = await res.json();
    if (!data.success || !data.url) throw new Error(data.message || 'Upload failed');
    return data.url;
  }

  function render() {
    const exchangeUrl = buildExchangeUrl(user.id || 'usr_pres_01');
    const resolvedPortrait = resolveAssetUrl(photoUrl);
    const resolvedLogo = resolveAssetUrl(chapterLogoUrl);

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:20px;">
        <div class="card-premium" style="padding:24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:20px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">👤 President Profile & Digital ID</h2>
              <p style="font-size:12.5px; color:#64748B;">Click the card below to flip between your Official Digital ID and Scannable QR Code</p>
            </div>
            <a href="${escapeHtml(exchangeUrl)}" target="_blank" style="text-decoration:none; background:#E0F2FE; color:#005BAA; padding:8px 14px; border-radius:10px; font-size:12.5px; font-weight:700;">🌐 Open Public Card</a>
          </div>

          <!-- 1. 3D INTERACTIVE FLIP DIGITAL BUSINESS CARD -->
          <div class="jci-flip-scene">
            <div id="prof-flip-card" class="jci-flip-card ${isFlipped ? 'is-flipped' : ''}">
              <!-- FRONT FACE -->
              <div class="jci-flip-face" style="background:linear-gradient(135deg,#0F182E 0%,#132247 55%,#005BAA 100%); color:#fff; display:flex; flex-direction:column; justify-content:space-between;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                  <div style="background:#fff; padding:4px 10px; border-radius:8px; display:inline-flex; align-items:center;">
                    <img src="${escapeHtml(resolvedLogo)}" onerror="this.src='/assets/logo.png'" style="height:26px; width:auto; object-fit:contain;" />
                  </div>
                  <span style="font-size:10px; font-weight:800; letter-spacing:1px; color:#BAE6FD; background:rgba(255,255,255,0.12); padding:4px 10px; border-radius:14px;">LEAD 360 • TAP TO FLIP ↻</span>
                </div>

                <div style="display:flex; align-items:center; gap:14px; margin:12px 0;">
                  <div style="width:68px; height:68px; border-radius:50%; overflow:hidden; border:2.5px solid #38BDF8; background:#0097D8; display:flex; align-items:center; justify-content:center; font-size:24px; font-weight:800; flex-shrink:0;">
                    ${resolvedPortrait ? `<img src="${escapeHtml(resolvedPortrait)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />` : escapeHtml((user.name || 'JC').charAt(0))}
                  </div>
                  <div>
                    <div style="font-size:18px; font-weight:800;">${escapeHtml(user.name)}</div>
                    <div style="font-size:12px; font-weight:700; color:#36BBA6;">${escapeHtml(user.role || 'PRESIDENT')}</div>
                    <div style="font-size:12px; color:rgba(255,255,255,0.85); margin-top:2px;">${escapeHtml(user.chapterName || 'Partner Chapter')} • ${escapeHtml(user.zone || 'Chapter Network')}</div>
                  </div>
                </div>

                <div style="display:flex; justify-content:space-between; font-size:11.5px; color:#BAE6FD; border-top:1px solid rgba(255,255,255,0.15); padding-top:10px;">
                  <span>📞 ${escapeHtml(user.phone || '+91 98765 43210')}</span>
                  <span>✉️ ${escapeHtml(user.email || '')}</span>
                </div>
              </div>

              <!-- BACK FACE -->
              <div class="jci-flip-face jci-flip-back" style="background:#ffffff; border:2px solid #005BAA; display:flex; align-items:center; justify-content:space-between; gap:16px;">
                <div style="flex:1;">
                  <span style="font-size:10px; font-weight:800; color:#0097D8; text-transform:uppercase;">Reciprocal QR Exchange</span>
                  <h4 style="font-size:16px; font-weight:800; color:#0F182E; margin:4px 0;">Scan to Save & Connect</h4>
                  <p style="font-size:11.5px; color:#64748B; line-height:1.4;">Scanning opens ${escapeHtml(user.name)}'s live digital card & syncs visitor details directly into your Rolodex.</p>
                  <div style="margin-top:10px; font-size:10.5px; color:#005BAA; font-weight:700;">Tap card to flip back ↻</div>
                </div>
                <canvas id="prof-card-qr" style="width:155px; height:155px; border:1px solid #E2E8F0; border-radius:12px; flex-shrink:0;"></canvas>
              </div>
            </div>
          </div>
        </div>

        ${statusMsg ? `<div style="background:#ECFDF5; border:1px solid #A7F3D0; color:#065F46; padding:12px 16px; border-radius:12px; font-size:13px; font-weight:700;">✓ ${escapeHtml(statusMsg)}</div>` : ''}

        <!-- 2. PROFILE & CHAPTER FORMS -->
        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(320px,1fr)); gap:18px;">
          <!-- Personal Leader Details -->
          <form id="prof-officer-form" class="card-premium" style="display:flex; flex-direction:column; gap:14px;">
            <h3 style="font-size:16px; font-weight:800; color:#0F182E;">👤 Personal Leader Details</h3>
            <div style="display:flex; align-items:center; gap:12px;">
              <div style="width:54px; height:54px; border-radius:50%; overflow:hidden; background:#E0F2FE; display:flex; align-items:center; justify-content:center; font-weight:800; color:#005BAA;">
                ${resolvedPortrait ? `<img src="${escapeHtml(resolvedPortrait)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />` : escapeHtml((user.name || 'JC').charAt(0))}
              </div>
              <label style="background:#F0F9FF; color:#005BAA; border:1px solid #BAE6FD; padding:8px 14px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">
                📸 Upload Portrait Photo
                <input type="file" id="prof-portrait-file" accept="image/*" style="display:none;" />
              </label>
            </div>
            <div><label style="font-size:12px; font-weight:700;">Full Name</label><input id="po-name" class="form-control" value="${escapeHtml(user.name || '')}" required /></div>
            <div><label style="font-size:12px; font-weight:700;">Phone</label><input id="po-phone" class="form-control" value="${escapeHtml(user.phone || '')}" /></div>
            <div><label style="font-size:12px; font-weight:700;">Email</label><input id="po-email" class="form-control" value="${escapeHtml(user.email || '')}" /></div>
            <button type="submit" class="btn-primary">Save Leader Profile</button>
          </form>

          <!-- Chapter LO Details -->
          <form id="prof-chapter-form" class="card-premium" style="display:flex; flex-direction:column; gap:14px;">
            <h3 style="font-size:16px; font-weight:800; color:#0F182E;">🏛️ Local Organization (LO) Chapter Profile</h3>
            <div style="display:flex; align-items:center; gap:12px;">
              <img src="${escapeHtml(resolvedLogo)}" onerror="this.src='/assets/logo.png'" style="height:44px; max-width:120px; object-fit:contain; background:#F8FAFC; padding:4px; border-radius:8px; border:1px solid #E2E8F0;" />
              <label style="background:#E6F8F5; color:#0F766E; border:1px solid #99F6E4; padding:8px 14px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">
                🖼️ Upload Chapter Logo
                <input type="file" id="prof-logo-file" accept="image/*" style="display:none;" />
              </label>
            </div>
            <div><label style="font-size:12px; font-weight:700;">Chapter Name</label><input id="pc-name" class="form-control" value="${escapeHtml(user.chapterName || '')}" required /></div>
            <div><label style="font-size:12px; font-weight:700;">Region / Zone</label><input id="pc-zone" class="form-control" value="${escapeHtml(user.zone || 'Chapter Network')}" /></div>
            <div><label style="font-size:12px; font-weight:700;">Chapter Email</label><input id="pc-email" class="form-control" value="${escapeHtml(chapterEmail)}" placeholder="info@chapter.org" /></div>
            <div><label style="font-size:12px; font-weight:700;">Chapter Phone</label><input id="pc-phone" class="form-control" value="${escapeHtml(chapterPhone)}" placeholder="+91 98765 43210" /></div>
            <button type="submit" class="btn-primary" style="background:linear-gradient(90deg,#0097D8,#36BBA6);">Save Chapter Settings</button>
          </form>
        </div>
      </div>
    `;

    const qrCanvas = container.querySelector('#prof-card-qr');
    renderQrToCanvas(qrCanvas, exchangeUrl, 320);

    container.querySelector('#prof-flip-card')?.addEventListener('click', () => {
      isFlipped = !isFlipped;
      container.querySelector('#prof-flip-card')?.classList.toggle('is-flipped', isFlipped);
    });

    container.querySelector('#prof-portrait-file')?.addEventListener('change', async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      try {
        const url = await uploadImageFile(file);
        photoUrl = url;
        await fetch('/api/users/officer-details', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', ...headers },
          body: JSON.stringify({ userId: user.id, photoUrl: url })
        });
        statusMsg = 'Leader portrait synced to cloud!';
        if (onUserUpdated) onUserUpdated({ photoUrl: url });
        else render();
      } catch (err) {
        alert(err.message);
      }
    });

    container.querySelector('#prof-logo-file')?.addEventListener('change', async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      try {
        const url = await uploadImageFile(file);
        chapterLogoUrl = url;
        await fetch('/api/users/chapter-details', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', ...headers },
          body: JSON.stringify({ chapterName: user.chapterName, logoUrl: url })
        });
        statusMsg = 'Official chapter logo updated across flyers & portal!';
        if (onUserUpdated) onUserUpdated({ chapterLogoUrl: url });
        else render();
      } catch (err) {
        alert(err.message);
      }
    });

    container.querySelector('#prof-officer-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const name = container.querySelector('#po-name').value.trim();
      const phone = container.querySelector('#po-phone').value.trim();
      const email = container.querySelector('#po-email').value.trim();
      const res = await fetch('/api/users/officer-details', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...headers },
        body: JSON.stringify({ userId: user.id, name, phone, email, photoUrl })
      });
      const data = await res.json();
      if (data.success) {
        statusMsg = 'Leader profile saved!';
        if (onUserUpdated) onUserUpdated({ name, phone, email, photoUrl });
      }
    });

    container.querySelector('#prof-chapter-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const chapterName = container.querySelector('#pc-name').value.trim();
      const zone = container.querySelector('#pc-zone').value.trim();
      chapterEmail = container.querySelector('#pc-email').value.trim();
      chapterPhone = container.querySelector('#pc-phone').value.trim();
      const res = await fetch('/api/users/chapter-details', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...headers },
        body: JSON.stringify({ chapterName, zone, email: chapterEmail, phone: chapterPhone, logoUrl: chapterLogoUrl })
      });
      const data = await res.json();
      if (data.success) {
        statusMsg = 'Chapter LO settings updated!';
        if (onUserUpdated) onUserUpdated({ chapterName, zone, chapterLogoUrl });
      }
    });
  }

  render();
  loadDetails();
}
