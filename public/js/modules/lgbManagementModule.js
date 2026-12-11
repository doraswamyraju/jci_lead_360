import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * LGB & Past Presidents Management Studio (Matches iOS LgbAndPstManagementView.swift)
 * - Tab 0: Board Directory (LGB & PST officers with Call / WhatsApp / Edit modal)
 * - Tab 1: Past Presidents Roll of Honor (2022–2026)
 * - Tab 2: Grant Officer Access (creates live Secretary/Treasurer accounts via /api/users/create-team-member)
 */

const PAST_PRESIDENTS = [
  { year: '2026', name: 'JC Sen. Ramesh Babu', designation: 'Immediate Past President (IPP)', phone: '+91 98850 99887', awards: 'Best Zone Chapter Award, 100% Efficiency' },
  { year: '2025', name: 'JC HGF Manoj Varma', designation: 'Past President 2025', phone: '+91 99081 22334', awards: 'National Excellence Citation, 40+ Projects' },
  { year: '2024', name: 'JC Sen. K. Venugopal', designation: 'Past President 2024', phone: '+91 98490 66778', awards: 'Major Community Project Suvidha Grant' },
  { year: '2023', name: 'JC Rajeshwari Rao', designation: 'Past President 2023', phone: '+91 94401 22334', awards: 'Zone Convention Best Delegation Winner' },
  { year: '2022', name: 'JC Sen. Prakash Reddy', designation: 'Past President 2022', phone: '+91 98480 33445', awards: 'Chapter Charter Silver Jubilee Celebration' }
];

const DEFAULT_OFFICERS = [
  { id: 'off_1', role: 'PRESIDENT', name: 'JC HGF Doraswamy Raju', email: 'doraswamyraju.ca@gmail.com', phone: '+91 98765 43210', photoUrl: '/assets/president_profile.jpg' },
  { id: 'off_2', role: 'SECRETARY', name: 'JC Kiran Kumar', email: 'secretary@jcitirupati.com', phone: '+91 98480 12345', photoUrl: '/assets/member_kiran.png' },
  { id: 'off_3', role: 'TREASURER', name: 'JC Venkat Raman', email: 'treasurer@jcitirupati.com', phone: '+91 99887 76655', photoUrl: '/assets/member_venkat.png' },
  { id: 'off_4', role: 'VP MANAGEMENT', name: 'JC Anita Desai', email: 'anita@jcitirupati.com', phone: '+91 97000 11223', photoUrl: '/assets/member_anita.png' },
  { id: 'off_5', role: 'VP COMMUNITY', name: 'JC Dr. Sneha Reddy', email: 'sneha@jcitirupati.com', phone: '+91 98499 88776', photoUrl: '/assets/member_sneha.png' },
  { id: 'off_6', role: 'VP INDIVIDUAL', name: 'JC Rajesh Varma', email: 'rajesh@jcitirupati.com', phone: '+91 98481 22334', photoUrl: '' },
  { id: 'off_7', role: 'VP INTERNATIONAL', name: 'JC Priya Mohan', email: 'priya@jcitirupati.com', phone: '+91 99490 88776', photoUrl: '' }
];

export function renderLgbManagementModule(container, user) {
  const token = localStorage.getItem('lead360_token');
  let selectedTab = 0;
  let officers = DEFAULT_OFFICERS.map(o =>
    o.role === 'PRESIDENT'
      ? { ...o, name: user.name || o.name, email: user.email || o.email, phone: user.phone || o.phone, photoUrl: user.photoUrl || o.photoUrl }
      : { ...o }
  );
  let editingOfficer = null;
  let accessMsg = null;

  async function syncChapterOfficers() {
    try {
      const res = await fetch('/api/users/chapter-details', {
        headers: { Authorization: `Bearer ${token}` }
      });
      const data = await res.json();
      if (data.success && Array.isArray(data.members) && data.members.length > 0) {
        data.members.forEach(m => {
          const idx = officers.findIndex(o => o.role.toLowerCase() === (m.role || '').toLowerCase());
          const item = {
            id: m.id,
            role: m.role,
            name: m.name,
            email: m.email || '',
            phone: m.phone || '',
            photoUrl: m.photoUrl || ''
          };
          if (idx >= 0) officers[idx] = { ...officers[idx], ...item };
          else officers.push(item);
        });
        render();
      }
    } catch (_) {}
  }

  function render() {
    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:18px;">
        <div class="card-premium" style="padding:20px 24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:16px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">🪪 LGB & Past Presidents</h2>
              <p style="font-size:12.5px; color:#64748B;">${escapeHtml(user.chapterName || 'JCI Chapter')} • Executive Board Roster, Roll of Honor & Officer Access</p>
            </div>
            <span class="badge badge-president">Tenure 2027</span>
          </div>

          <div class="jci-pill-tabs">
            <button class="jci-pill-tab lgb-tab ${selectedTab === 0 ? 'active' : ''}" data-tab="0">👥 Board Directory</button>
            <button class="jci-pill-tab lgb-tab ${selectedTab === 1 ? 'active' : ''}" data-tab="1">🏅 Roll of Honor</button>
            <button class="jci-pill-tab lgb-tab ${selectedTab === 2 ? 'active' : ''}" data-tab="2">🔑 Grant Access</button>
          </div>
        </div>

        ${selectedTab === 0 ? renderDirectoryTab() : selectedTab === 1 ? renderRollTab() : renderGrantTab()}
      </div>
      ${editingOfficer ? renderEditModal(editingOfficer) : ''}
    `;

    container.querySelectorAll('.lgb-tab').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedTab = Number(btn.getAttribute('data-tab'));
        render();
      });
    });

    container.querySelectorAll('.btn-edit-officer').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        editingOfficer = officers.find(o => o.id === id) || null;
        render();
      });
    });

    const editForm = container.querySelector('#edit-officer-form');
    if (editForm && editingOfficer) {
      container.querySelector('#close-edit-officer')?.addEventListener('click', () => {
        editingOfficer = null;
        render();
      });
      editForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const updated = {
          ...editingOfficer,
          name: container.querySelector('#eo-name').value.trim(),
          role: container.querySelector('#eo-role').value.trim(),
          phone: container.querySelector('#eo-phone').value.trim(),
          email: container.querySelector('#eo-email').value.trim()
        };
        const idx = officers.findIndex(o => o.id === updated.id);
        if (idx >= 0) officers[idx] = updated;
        if (updated.id && updated.id.startsWith('usr_')) {
          fetch('/api/users/officer-details', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
            body: JSON.stringify({ userId: updated.id, name: updated.name, phone: updated.phone, email: updated.email, role: updated.role })
          }).catch(() => {});
        }
        editingOfficer = null;
        render();
      });
    }

    const grantForm = container.querySelector('#create-pst-form');
    if (grantForm) {
      grantForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
          name: container.querySelector('#pst-name').value.trim(),
          email: container.querySelector('#pst-email').value.trim(),
          password: container.querySelector('#pst-password').value,
          phone: container.querySelector('#pst-phone').value.trim(),
          role: container.querySelector('#pst-role').value
        };
        try {
          const res = await fetch('/api/users/create-team-member', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
            body: JSON.stringify(payload)
          });
          const data = await res.json();
          if (data.success) {
            accessMsg = { ok: true, text: `✓ Created ${data.user.role} account for ${data.user.name}` };
            officers.push({ id: data.user.id, role: data.user.role, name: data.user.name, email: data.user.email, phone: payload.phone, photoUrl: '' });
          } else {
            accessMsg = { ok: false, text: `✗ ${data.message || 'Failed to create account'}` };
          }
        } catch {
          accessMsg = { ok: false, text: '✗ Network/Server error' };
        }
        render();
      });
    }
  }

  function renderDirectoryTab() {
    return `
      <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(310px,1fr)); gap:14px;">
        ${officers.map(off => {
          const img = resolveAssetUrl(off.photoUrl);
          const cleanPhone = (off.phone || '').replace(/[^0-9]/g, '');
          return `
            <div class="card-premium" style="padding:18px; display:flex; align-items:center; gap:14px;">
              <div style="width:54px; height:54px; border-radius:50%; background:#E0F2FE; overflow:hidden; display:flex; align-items:center; justify-content:center; font-weight:800; color:#005BAA; font-size:18px; flex-shrink:0;">
                ${img ? `<img src="${escapeHtml(img)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />` : escapeHtml((off.name || 'JC').charAt(0))}
              </div>
              <div style="flex:1; min-width:0;">
                <span style="display:inline-block; background:#E0F2FE; color:#005BAA; font-size:10px; font-weight:800; padding:2px 8px; border-radius:10px; margin-bottom:4px;">${escapeHtml(off.role)}</span>
                <div style="font-size:15px; font-weight:800; color:#0F172A; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${escapeHtml(off.name)}</div>
                <div style="font-size:12px; color:#64748B;">${escapeHtml(off.phone || off.email)}</div>
                <div style="display:flex; gap:8px; margin-top:8px; flex-wrap:wrap;">
                  ${off.phone ? `<a href="tel:${escapeHtml(off.phone)}" style="text-decoration:none; background:#F0F9FF; color:#0369A1; font-size:11.5px; font-weight:700; padding:4px 10px; border-radius:8px;">📞 Call</a>` : ''}
                  ${cleanPhone ? `<a href="https://wa.me/${cleanPhone}" target="_blank" style="text-decoration:none; background:#ECFDF5; color:#15803D; font-size:11.5px; font-weight:700; padding:4px 10px; border-radius:8px;">💬 WhatsApp</a>` : ''}
                  <button class="btn-edit-officer" data-id="${escapeHtml(off.id)}" style="background:#F1F5F9; border:none; color:#334155; font-size:11.5px; font-weight:700; padding:4px 10px; border-radius:8px; cursor:pointer;">✏️ Edit</button>
                </div>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;
  }

  function renderRollTab() {
    return `
      <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(320px,1fr)); gap:14px;">
        ${PAST_PRESIDENTS.map(pp => `
          <div class="card-premium" style="padding:20px; border-left:4px solid #F59E0B;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px;">
              <span style="background:#FEF3C7; color:#92400E; font-size:11px; font-weight:800; padding:3px 10px; border-radius:12px;">Year ${escapeHtml(pp.year)}</span>
              <a href="tel:${escapeHtml(pp.phone)}" style="text-decoration:none; font-size:12px; font-weight:700; color:#005BAA;">📞 ${escapeHtml(pp.phone)}</a>
            </div>
            <div style="font-size:16px; font-weight:800; color:#0F172A;">${escapeHtml(pp.name)}</div>
            <div style="font-size:12.5px; font-weight:600; color:#64748B; margin-bottom:8px;">${escapeHtml(pp.designation)}</div>
            <div style="font-size:12px; color:#0F766E; background:#E6F8F5; padding:8px 10px; border-radius:10px;">🏆 ${escapeHtml(pp.awards)}</div>
          </div>
        `).join('')}
      </div>
    `;
  }

  function renderGrantTab() {
    return `
      <div class="card-premium">
        <h3 style="font-size:17px; font-weight:800; color:#0F172A; margin-bottom:6px;">Grant Secretary / Treasurer Login Access</h3>
        <p style="font-size:13px; color:#64748B; margin-bottom:18px;">Create live login credentials for your chapter PST officers to access flyers, frames, and calendar workflows.</p>
        <form id="create-pst-form" style="display:grid; grid-template-columns:repeat(auto-fit,minmax(210px,1fr)); gap:14px;">
          <div>
            <label style="font-size:12px; font-weight:700; display:block; margin-bottom:4px;">Officer Full Name</label>
            <input type="text" id="pst-name" class="form-control" placeholder="e.g. JC Jane Doe" required />
          </div>
          <div>
            <label style="font-size:12px; font-weight:700; display:block; margin-bottom:4px;">Email Address</label>
            <input type="email" id="pst-email" class="form-control" placeholder="e.g. secretary@jci.org" required />
          </div>
          <div>
            <label style="font-size:12px; font-weight:700; display:block; margin-bottom:4px;">Phone</label>
            <input type="text" id="pst-phone" class="form-control" placeholder="+91 98765 43210" />
          </div>
          <div>
            <label style="font-size:12px; font-weight:700; display:block; margin-bottom:4px;">Password</label>
            <input type="password" id="pst-password" class="form-control" placeholder="••••••••" required />
          </div>
          <div>
            <label style="font-size:12px; font-weight:700; display:block; margin-bottom:4px;">Role Designation</label>
            <select id="pst-role" class="form-control" required>
              <option value="SECRETARY">Secretary (2027)</option>
              <option value="TREASURER">Treasurer (2027)</option>
            </select>
          </div>
          <div style="grid-column:1 / -1;">
            <button type="submit" class="btn-primary" style="width:auto; padding:12px 22px;">➕ Create Team Login</button>
          </div>
        </form>
        ${accessMsg ? `<div style="margin-top:14px; font-size:13px; font-weight:700; color:${accessMsg.ok ? '#15803D' : '#DC2626'};">${escapeHtml(accessMsg.text)}</div>` : ''}
      </div>
    `;
  }

  function renderEditModal(off) {
    return `
      <div class="jci-modal-backdrop">
        <div class="jci-modal-card" style="max-width:440px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px;">
            <h3 style="font-size:17px; font-weight:800;">Edit Board Officer</h3>
            <button id="close-edit-officer" style="background:#f1f5f9; border:none; width:32px; height:32px; border-radius:50%; cursor:pointer;">✕</button>
          </div>
          <form id="edit-officer-form" style="display:flex; flex-direction:column; gap:12px;">
            <div>
              <label style="font-size:12px; font-weight:700;">Full Name</label>
              <input id="eo-name" class="form-control" value="${escapeHtml(off.name)}" required />
            </div>
            <div>
              <label style="font-size:12px; font-weight:700;">Role Title</label>
              <input id="eo-role" class="form-control" value="${escapeHtml(off.role)}" required />
            </div>
            <div>
              <label style="font-size:12px; font-weight:700;">Phone</label>
              <input id="eo-phone" class="form-control" value="${escapeHtml(off.phone)}" />
            </div>
            <div>
              <label style="font-size:12px; font-weight:700;">Email</label>
              <input id="eo-email" class="form-control" value="${escapeHtml(off.email)}" />
            </div>
            <button type="submit" class="btn-primary">Save Officer</button>
          </form>
        </div>
      </div>
    `;
  }

  render();
  syncChapterOfficers();
}
