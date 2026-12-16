import { escapeHtml, resolveAssetUrl } from './authService.js';
import { renderQrToCanvas } from './qrHelper.js';

/**
 * Members Directory, Business Networking, Approvals & Live Map
 * (Matches iOS MembersAndNetworkingView.swift)
 */

export function renderMembersModule(container, user, { onNavigate, onOpenCelebrationFlyer } = {}) {
  const token = localStorage.getItem('lead360_token');
  const headers = token ? { Authorization: `Bearer ${token}` } : {};

  let members = [];
  let isLoading = true;
  let searchQuery = '';
  let selectedFilter = 'All';
  let showMapModal = false;
  let editingMember = null;
  let isAddMode = false;
  let qrMember = null;
  let toastText = '';
  let leafletMapInstance = null;

  function showToast(msg) {
    toastText = msg;
    render();
    setTimeout(() => {
      toastText = '';
      const el = container.querySelector('#mem-toast-bar');
      if (el) el.remove();
    }, 3200);
  }

  function getFilteredMembers() {
    const q = searchQuery.trim().toLowerCase();
    return members.filter(m => {
      const matchesSearch = !q ||
        (m.name || '').toLowerCase().includes(q) ||
        (m.businessName || '').toLowerCase().includes(q) ||
        (m.designation || '').toLowerCase().includes(q) ||
        (m.city || '').toLowerCase().includes(q) ||
        (m.businessCategory || '').toLowerCase().includes(q);

      if (!matchesSearch) return false;
      if (selectedFilter === 'LGB Board') {
        const r = (m.role || '').toLowerCase();
        return r.includes('president') || r.includes('vp') || r.includes('secretary') || r.includes('treasurer') || r.includes('director');
      }
      if (selectedFilter === 'Active') {
        return (m.status || 'Active').toLowerCase() === 'active';
      }
      if (selectedFilter === 'Pending') {
        return (m.status || '').toLowerCase() === 'pending';
      }
      return true;
    });
  }

  function downloadMemberVCard(m) {
    const vcf = [
      'BEGIN:VCARD',
      'VERSION:3.0',
      `FN:${m.name || 'Chapter Member'}`,
      `ORG:${m.businessName || m.chapterName || 'Partner Chapter'}`,
      `TITLE:${m.designation || m.role || 'Member'}`,
      m.phone ? `TEL;TYPE=CELL:${m.phone}` : '',
      m.email ? `EMAIL:${m.email}` : '',
      m.city ? `ADR:;;${m.businessAddress || ''};${m.city};;;` : '',
      m.website ? `URL:${m.website}` : '',
      'END:VCARD'
    ].filter(Boolean).join('\r\n');
    const blob = new Blob([vcf], { type: 'text/vcard;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${(m.name || 'Member').replace(/\s+/g, '_')}.vcf`;
    a.click();
    URL.revokeObjectURL(url);
  }

  async function loadMembers() {
    isLoading = true;
    render();
    try {
      const res = await fetch('/api/members', { headers });
      const data = await res.json();
      if (data.success && Array.isArray(data.members)) {
        members = data.members;
      }
    } catch (_) {}
    isLoading = false;
    render();
  }

  function render() {
    const filtered = getFilteredMembers();
    const joinUrl = `${window.location.origin}/join/${encodeURIComponent(user.chapterId || 'chap_tirupati_01')}`;

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:16px;">
        <div class="card-premium" style="padding:20px 24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:16px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">👥 Members & Chapter Networking</h2>
              <p style="font-size:12.5px; color:#64748B;">${escapeHtml(user.chapterName || 'Partner Chapter')} • ${members.length} total members</p>
            </div>
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
              <button id="mem-btn-copy-join" style="background:#F0F9FF; color:#0369A1; border:1px solid #BAE6FD; padding:9px 14px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">🔗 Copy Join Link</button>
              <button id="mem-btn-map" style="background:#E6F8F5; color:#0F766E; border:1px solid #99F6E4; padding:9px 14px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">🗺️ Chapter Map</button>
              <button id="mem-btn-add" style="background:linear-gradient(90deg,#005BAA,#0097D8); color:#fff; border:none; padding:9px 16px; border-radius:10px; font-size:12.5px; font-weight:700; cursor:pointer;">+ Add Member</button>
            </div>
          </div>

          <!-- Search & Segmented Filter -->
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
            <input type="text" id="mem-search" class="form-control" value="${escapeHtml(searchQuery)}" placeholder="🔍 Search name, business, designation, or city..." style="flex:1; min-width:240px;" />
            <div class="jci-segmented">
              ${['All', 'LGB Board', 'Active', 'Pending'].map(tab => `
                <button class="mem-filter-btn ${selectedFilter === tab ? 'active' : ''}" data-filter="${tab}">${tab}</button>
              `).join('')}
            </div>
          </div>
        </div>

        ${toastText ? `
          <div id="mem-toast-bar" style="background:#ECFDF5; border:1px solid #A7F3D0; color:#065F46; padding:10px 16px; border-radius:12px; font-size:13px; font-weight:700;">✓ ${escapeHtml(toastText)}</div>
        ` : ''}

        ${isLoading ? `
          <div class="card-premium" style="text-align:center; padding:40px; color:#64748B;">Syncing chapter directory...</div>
        ` : filtered.length === 0 ? `
          <div class="card-premium" style="text-align:center; padding:40px; color:#64748B;">No members match your filter. Share your Join Link or add a member above.</div>
        ` : `
          <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(330px,1fr)); gap:14px;">
            ${filtered.map(m => renderMemberCard(m)).join('')}
          </div>
        `}
      </div>

      ${showMapModal ? renderMapModal(filtered) : ''}
      ${editingMember ? renderMemberFormModal(editingMember) : ''}
      ${qrMember ? renderMemberQrModal(qrMember) : ''}
    `;

    container.querySelector('#mem-btn-copy-join')?.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(joinUrl);
        showToast('Public signup link copied: ' + joinUrl);
      } catch {
        showToast('Signup URL: ' + joinUrl);
      }
    });

    container.querySelector('#mem-btn-map')?.addEventListener('click', () => {
      showMapModal = true;
      render();
      initLeafletMap(filtered);
    });

    container.querySelector('#mem-btn-add')?.addEventListener('click', () => {
      isAddMode = true;
      editingMember = {
        name: '', phone: '', email: '', role: 'Member', membershipType: 'Active Member',
        dob: '', anniversaryDate: '', businessName: '', designation: '', businessCategory: 'General',
        city: 'Tirupati', website: '', status: 'Active', lat: 13.6288, lng: 79.4192
      };
      render();
    });

    const searchInput = container.querySelector('#mem-search');
    if (searchInput) {
      searchInput.addEventListener('input', (e) => {
        searchQuery = e.target.value;
        const caret = e.target.selectionStart;
        render();
        const next = container.querySelector('#mem-search');
        if (next) {
          next.focus();
          next.setSelectionRange(caret, caret);
        }
      });
    }

    container.querySelectorAll('.mem-filter-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedFilter = btn.getAttribute('data-filter');
        render();
      });
    });

    container.querySelectorAll('.mem-act-approve').forEach(btn => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        const res = await fetch(`/api/members/${encodeURIComponent(id)}/approve`, { method: 'POST', headers });
        const data = await res.json();
        if (data.success) {
          showToast(data.message || 'Member approved!');
          loadMembers();
        }
      });
    });

    container.querySelectorAll('.mem-act-edit').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        isAddMode = false;
        editingMember = { ...(members.find(x => x.id === id) || {}) };
        render();
      });
    });

    container.querySelectorAll('.mem-act-del').forEach(btn => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        if (!confirm('Remove this member from the chapter directory?')) return;
        const res = await fetch(`/api/members/${encodeURIComponent(id)}`, { method: 'DELETE', headers });
        const data = await res.json();
        if (data.success) {
          members = members.filter(x => x.id !== id);
          showToast('Member removed');
        }
      });
    });

    container.querySelectorAll('.mem-act-vcf').forEach(btn => {
      btn.addEventListener('click', () => {
        const m = members.find(x => x.id === btn.getAttribute('data-id'));
        if (m) downloadMemberVCard(m);
      });
    });

    container.querySelectorAll('.mem-act-qr').forEach(btn => {
      btn.addEventListener('click', () => {
        qrMember = members.find(x => x.id === btn.getAttribute('data-id')) || null;
        render();
      });
    });

    container.querySelectorAll('.mem-act-celeb').forEach(btn => {
      btn.addEventListener('click', () => {
        const m = members.find(x => x.id === btn.getAttribute('data-id'));
        if (m && onOpenCelebrationFlyer) onOpenCelebrationFlyer(m);
      });
    });

    if (showMapModal) {
      container.querySelector('#mem-map-close')?.addEventListener('click', () => {
        showMapModal = false;
        if (leafletMapInstance) {
          leafletMapInstance.remove();
          leafletMapInstance = null;
        }
        render();
      });
    }

    if (qrMember) {
      const qrCanvas = container.querySelector('#mem-qr-canvas');
      const vcfPayload = `BEGIN:VCARD\nVERSION:3.0\nFN:${qrMember.name}\nORG:${qrMember.businessName || qrMember.chapterName || 'Chapter Member'}\nTEL:${qrMember.phone || ''}\nEMAIL:${qrMember.email || ''}\nEND:VCARD`;
      renderQrToCanvas(qrCanvas, vcfPayload, 420);
      container.querySelector('#mem-qr-close')?.addEventListener('click', () => {
        qrMember = null;
        render();
      });
    }

    const form = container.querySelector('#mem-edit-form');
    if (form) {
      container.querySelector('#mem-form-close')?.addEventListener('click', () => {
        editingMember = null;
        render();
      });
      form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
          name: container.querySelector('#mf-name').value.trim(),
          phone: container.querySelector('#mf-phone').value.trim(),
          email: container.querySelector('#mf-email').value.trim(),
          role: container.querySelector('#mf-role').value.trim(),
          businessName: container.querySelector('#mf-biz').value.trim(),
          designation: container.querySelector('#mf-desig').value.trim(),
          businessCategory: container.querySelector('#mf-cat').value.trim(),
          city: container.querySelector('#mf-city').value.trim(),
          dob: container.querySelector('#mf-dob').value.trim(),
          anniversaryDate: container.querySelector('#mf-anniv').value.trim()
        };
        const url = isAddMode ? '/api/members' : `/api/members/${encodeURIComponent(editingMember.id)}`;
        const method = isAddMode ? 'POST' : 'PUT';
        const res = await fetch(url, {
          method,
          headers: { 'Content-Type': 'application/json', ...headers },
          body: JSON.stringify(payload)
        });
        const data = await res.json();
        if (data.success) {
          editingMember = null;
          showToast(isAddMode ? 'Member added!' : 'Member updated!');
          loadMembers();
        }
      });
    }
  }

  function renderMemberCard(m) {
    const photo = resolveAssetUrl(m.photoUrl);
    const isPending = (m.status || '').toLowerCase() === 'pending';
    const cleanPhone = (m.phone || '').replace(/[^0-9]/g, '');

    return `
      <div class="card-premium" style="padding:18px; display:flex; flex-direction:column; gap:12px;">
        <div style="display:flex; gap:12px; align-items:center;">
          <div style="width:52px; height:52px; border-radius:50%; background:#E0F2FE; overflow:hidden; display:flex; align-items:center; justify-content:center; font-weight:800; color:#005BAA; font-size:18px; flex-shrink:0;">
            ${photo ? `<img src="${escapeHtml(photo)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />` : escapeHtml((m.name || 'M').charAt(0))}
          </div>
          <div style="flex:1; min-width:0;">
            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px;">
              <div style="font-size:15px; font-weight:800; color:#0F172A; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${escapeHtml(m.name)}</div>
              <span style="font-size:10px; font-weight:800; padding:2px 8px; border-radius:10px; background:${isPending ? '#FEF3C7' : '#ECFDF5'}; color:${isPending ? '#B45309' : '#047857'};">${escapeHtml(m.status || 'Active')}</span>
            </div>
            <div style="font-size:12px; font-weight:700; color:#005BAA;">${escapeHtml(m.role || 'Member')} • ${escapeHtml(m.businessCategory || 'General')}</div>
            ${m.businessName ? `<div style="font-size:12px; color:#64748B;">🏢 ${escapeHtml(m.businessName)} ${m.city ? `• ${escapeHtml(m.city)}` : ''}</div>` : ''}
          </div>
        </div>

        <div style="display:flex; gap:6px; flex-wrap:wrap;">
          ${m.phone ? `<a href="tel:${escapeHtml(m.phone)}" style="text-decoration:none; background:#F0F9FF; color:#0369A1; font-size:11.5px; font-weight:700; padding:5px 10px; border-radius:8px;">📞 Call</a>` : ''}
          ${cleanPhone ? `<a href="https://wa.me/${cleanPhone}" target="_blank" style="text-decoration:none; background:#ECFDF5; color:#15803D; font-size:11.5px; font-weight:700; padding:5px 10px; border-radius:8px;">💬 WhatsApp</a>` : ''}
          <button class="mem-act-vcf" data-id="${escapeHtml(m.id)}" style="background:#F8FAFC; border:1px solid #E2E8F0; color:#334155; font-size:11.5px; font-weight:700; padding:5px 10px; border-radius:8px; cursor:pointer;">📇 Save vCard</button>
          <button class="mem-act-qr" data-id="${escapeHtml(m.id)}" style="background:#F8FAFC; border:1px solid #E2E8F0; color:#005BAA; font-size:11.5px; font-weight:700; padding:5px 10px; border-radius:8px; cursor:pointer;">QR</button>
          ${(m.dob || m.anniversaryDate) ? `<button class="mem-act-celeb" data-id="${escapeHtml(m.id)}" style="background:#FFF7ED; border:1px solid #FED7AA; color:#C2410C; font-size:11.5px; font-weight:700; padding:5px 10px; border-radius:8px; cursor:pointer;">🎉 Wish</button>` : ''}
        </div>

        <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:8px;">
          ${isPending ? `<button class="mem-act-approve" data-id="${escapeHtml(m.id)}" style="background:#10B981; color:#fff; border:none; padding:6px 12px; border-radius:8px; font-size:11.5px; font-weight:700; cursor:pointer;">✓ Approve Member</button>` : `<span style="font-size:11px; color:#94A3B8;">${escapeHtml(m.dob ? `🎂 ${m.dob}` : (m.email || ''))}</span>`}
          <div style="display:flex; gap:8px;">
            <button class="mem-act-edit" data-id="${escapeHtml(m.id)}" style="background:none; border:none; color:#005BAA; font-size:12px; font-weight:700; cursor:pointer;">Edit</button>
            <button class="mem-act-del" data-id="${escapeHtml(m.id)}" style="background:none; border:none; color:#EF4444; font-size:12px; font-weight:700; cursor:pointer;">Delete</button>
          </div>
        </div>
      </div>
    `;
  }

  function renderMapModal(list) {
    return `
      <div class="jci-modal-backdrop">
        <div class="jci-modal-card" style="max-width:780px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
            <div>
              <h3 style="font-size:18px; font-weight:800; color:#0F182E;">🗺️ Chapter Networking Map</h3>
              <p style="font-size:12px; color:#64748B;">Showing ${list.length} chapter members by business location</p>
            </div>
            <button id="mem-map-close" style="background:#f1f5f9; border:none; width:34px; height:34px; border-radius:50%; cursor:pointer;">✕</button>
          </div>
          <div id="mem-leaflet-map" style="height:420px; border-radius:16px; border:1px solid #E2E8F0; background:#F8FAFC;"></div>
        </div>
      </div>
    `;
  }

  function initLeafletMap(list) {
    setTimeout(() => {
      const mapEl = document.getElementById('mem-leaflet-map');
      if (!mapEl) return;
      if (typeof window.L === 'undefined') {
        mapEl.innerHTML = `<div style="padding:24px; text-align:center; color:#64748B;">Map library offline. Members located across: ${list.map(m => escapeHtml(m.city || 'Tirupati')).join(', ')}</div>`;
        return;
      }
      const firstLat = list[0]?.lat || 13.6288;
      const firstLng = list[0]?.lng || 79.4192;
      leafletMapInstance = window.L.map(mapEl).setView([firstLat, firstLng], 12);
      window.L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; OpenStreetMap'
      }).addTo(leafletMapInstance);

      list.forEach(m => {
        const lat = Number(m.lat) || 13.6288;
        const lng = Number(m.lng) || 79.4192;
        window.L.marker([lat, lng])
          .addTo(leafletMapInstance)
          .bindPopup(`<strong>${escapeHtml(m.name)}</strong><br/>${escapeHtml(m.businessName || m.role || '')}<br/>${escapeHtml(m.phone || '')}`);
      });
    }, 60);
  }

  function renderMemberFormModal(m) {
    return `
      <div class="jci-modal-backdrop">
        <div class="jci-modal-card" style="max-width:520px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
            <h3 style="font-size:18px; font-weight:800;">${isAddMode ? 'Add Chapter Member' : 'Edit Member'}</h3>
            <button id="mem-form-close" style="background:#f1f5f9; border:none; width:32px; height:32px; border-radius:50%; cursor:pointer;">✕</button>
          </div>
          <form id="mem-edit-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
            <div><label style="font-size:11.5px; font-weight:700;">Full Name *</label><input id="mf-name" class="form-control" value="${escapeHtml(m.name)}" required /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Phone *</label><input id="mf-phone" class="form-control" value="${escapeHtml(m.phone)}" required /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Email</label><input id="mf-email" class="form-control" value="${escapeHtml(m.email)}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Chapter Role</label><input id="mf-role" class="form-control" value="${escapeHtml(m.role || 'Member')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Business Name</label><input id="mf-biz" class="form-control" value="${escapeHtml(m.businessName)}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Designation</label><input id="mf-desig" class="form-control" value="${escapeHtml(m.designation)}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Category</label><input id="mf-cat" class="form-control" value="${escapeHtml(m.businessCategory || 'General')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">City</label><input id="mf-city" class="form-control" value="${escapeHtml(m.city || 'Tirupati')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">DOB (YYYY-MM-DD)</label><input id="mf-dob" class="form-control" value="${escapeHtml(m.dob)}" placeholder="1990-05-15" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Anniversary (YYYY-MM-DD)</label><input id="mf-anniv" class="form-control" value="${escapeHtml(m.anniversaryDate)}" placeholder="2020-11-22" /></div>
            <div style="grid-column:1 / -1; margin-top:6px;">
              <button type="submit" class="btn-primary">${isAddMode ? 'Save New Member' : 'Save Changes'}</button>
            </div>
          </form>
        </div>
      </div>
    `;
  }

  function renderMemberQrModal(m) {
    return `
      <div class="jci-modal-backdrop">
        <div class="jci-modal-card" style="max-width:360px; text-align:center;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
            <h3 style="font-size:16px; font-weight:800;">Member Contact QR</h3>
            <button id="mem-qr-close" style="background:#f1f5f9; border:none; width:30px; height:30px; border-radius:50%; cursor:pointer;">✕</button>
          </div>
          <canvas id="mem-qr-canvas" style="width:210px; height:210px; margin:8px auto;"></canvas>
          <div style="font-size:15px; font-weight:800; color:#0F172A; margin-top:8px;">${escapeHtml(m.name)}</div>
          <div style="font-size:12px; color:#64748B;">${escapeHtml(m.businessName || m.role || '')}</div>
        </div>
      </div>
    `;
  }

  loadMembers();
}
