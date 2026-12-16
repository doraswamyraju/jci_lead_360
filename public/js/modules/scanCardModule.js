import { escapeHtml, resolveAssetUrl } from './authService.js';

/**
 * Scan Card & Rolodex Module (Matches iOS ScanCardModuleView.swift)
 * - Hero Banner with Card Capture / Upload & Manual Add
 * - Search + Dynamic Event Tag Filter Pills
 * - Contact Detail, Edit, Delete, vCard .vcf Export, and 1-Tap WhatsApp Welcome CTA
 */

export function renderScanCardModule(container, user, { onOpenQrExchange } = {}) {
  const token = localStorage.getItem('lead360_token');
  const headers = token ? { Authorization: `Bearer ${token}` } : {};

  let contacts = [];
  let isLoading = true;
  let searchQuery = '';
  let selectedEvent = 'All Events';
  let activeContact = null;
  let showAddModal = false;
  let cardPreviewUrl = '';
  let toastText = '';

  function showToast(msg) {
    toastText = msg;
    render();
    setTimeout(() => {
      toastText = '';
      const t = container.querySelector('#sc-toast');
      if (t) t.remove();
    }, 3000);
  }

  async function loadContacts() {
    isLoading = true;
    render();
    try {
      const res = await fetch('/api/contacts', { headers });
      const data = await res.json();
      if (data.success && Array.isArray(data.contacts)) {
        contacts = data.contacts;
      }
    } catch (_) {}
    isLoading = false;
    render();
  }

  function downloadVCard(c) {
    const vcf = [
      'BEGIN:VCARD',
      'VERSION:3.0',
      `FN:${c.name || 'Visitor'}`,
      c.company ? `ORG:${c.company}` : '',
      c.designation ? `TITLE:${c.designation}` : '',
      c.phone ? `TEL;TYPE=CELL:${c.phone}` : '',
      c.email ? `EMAIL:${c.email}` : '',
      c.website ? `URL:${c.website}` : '',
      `NOTE:${c.eventTag ? `Met at ${c.eventTag}` : 'Lead 360 Rolodex'}`,
      'END:VCARD'
    ].filter(Boolean).join('\r\n');
    const blob = new Blob([vcf], { type: 'text/vcard;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${(c.name || 'Contact').replace(/\s+/g, '_')}.vcf`;
    a.click();
    URL.revokeObjectURL(url);
  }

  function render() {
    const eventTags = ['All Events', ...Array.from(new Set(contacts.map(c => c.eventTag || 'Reciprocal QR Exchange'))).sort()];
    const q = searchQuery.trim().toLowerCase();
    const filtered = contacts.filter(c => {
      const evMatch = selectedEvent === 'All Events' || (c.eventTag || 'Reciprocal QR Exchange') === selectedEvent;
      const qMatch = !q ||
        (c.name || '').toLowerCase().includes(q) ||
        (c.company || '').toLowerCase().includes(q) ||
        (c.designation || '').toLowerCase().includes(q) ||
        (c.city || '').toLowerCase().includes(q) ||
        (c.eventTag || '').toLowerCase().includes(q) ||
        (c.phone || '').toLowerCase().includes(q);
      return evMatch && qMatch;
    });

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:16px;">
        <!-- AI CardSnap Hero -->
        <div style="background:linear-gradient(135deg,#0F182E,#005BAA); color:#fff; border-radius:20px; padding:22px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:16px;">
          <div>
            <span style="background:rgba(56,189,248,0.22); color:#BAE6FD; padding:4px 10px; border-radius:16px; font-size:10.5px; font-weight:800; text-transform:uppercase;">📇 Exchange & CardSnap Rolodex</span>
            <h2 style="font-size:22px; font-weight:800; margin:8px 0 4px;">Business Cards & QR Contacts</h2>
            <p style="font-size:13px; color:rgba(255,255,255,0.8);">Capture physical cards, auto-receive QR visitors, filter by event, and message on WhatsApp in 1 tap.</p>
          </div>
          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <button id="sc-btn-qr" style="background:rgba(255,255,255,0.16); border:1px solid rgba(255,255,255,0.28); color:#fff; padding:10px 16px; border-radius:12px; font-size:12.5px; font-weight:700; cursor:pointer;">📱 My Exchange QR</button>
            <button id="sc-btn-add" style="background:linear-gradient(90deg,#0097D8,#36BBA6); border:none; color:#fff; padding:10px 18px; border-radius:12px; font-size:13px; font-weight:800; cursor:pointer;">📸 Scan / Add Card</button>
          </div>
        </div>

        <!-- Search & Event Pills -->
        <div class="card-premium" style="padding:18px;">
          <input id="sc-search" class="form-control" value="${escapeHtml(searchQuery)}" placeholder="🔍 Search contacts by name, company, city, phone, or event..." style="margin-bottom:12px;" />
          <div class="jci-pill-tabs">
            ${eventTags.map(tag => `
              <button class="jci-pill-tab sc-ev-btn ${selectedEvent === tag ? 'active' : ''}" data-tag="${escapeHtml(tag)}">${escapeHtml(tag)}</button>
            `).join('')}
          </div>
        </div>

        ${toastText ? `<div id="sc-toast" style="background:#ECFDF5; border:1px solid #A7F3D0; color:#065F46; padding:10px 16px; border-radius:12px; font-size:13px; font-weight:700;">✓ ${escapeHtml(toastText)}</div>` : ''}

        <!-- Contacts Grid -->
        ${isLoading ? `
          <div class="card-premium" style="text-align:center; padding:40px; color:#64748B;">Loading Rolodex contacts...</div>
        ` : filtered.length === 0 ? `
          <div class="card-premium" style="text-align:center; padding:40px; color:#64748B;">No contacts found. Share your Exchange QR or click "Scan / Add Card" to add your first contact.</div>
        ` : `
          <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(320px,1fr)); gap:14px;">
            ${filtered.map(c => renderContactCard(c)).join('')}
          </div>
        `}
      </div>

      ${showAddModal ? renderAddOrEditModal(null) : ''}
      ${activeContact ? renderAddOrEditModal(activeContact) : ''}
    `;

    container.querySelector('#sc-btn-qr')?.addEventListener('click', () => {
      if (onOpenQrExchange) onOpenQrExchange();
    });

    container.querySelector('#sc-btn-add')?.addEventListener('click', () => {
      cardPreviewUrl = '';
      showAddModal = true;
      render();
    });

    const searchInput = container.querySelector('#sc-search');
    if (searchInput) {
      searchInput.addEventListener('input', (e) => {
        searchQuery = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const next = container.querySelector('#sc-search');
        if (next) { next.focus(); next.setSelectionRange(pos, pos); }
      });
    }

    container.querySelectorAll('.sc-ev-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedEvent = btn.getAttribute('data-tag');
        render();
      });
    });

    container.querySelectorAll('.sc-btn-edit').forEach(btn => {
      btn.addEventListener('click', () => {
        activeContact = contacts.find(c => c.id === btn.getAttribute('data-id')) || null;
        cardPreviewUrl = activeContact?.photoUrl || '';
        render();
      });
    });

    container.querySelectorAll('.sc-btn-vcf').forEach(btn => {
      btn.addEventListener('click', () => {
        const c = contacts.find(x => x.id === btn.getAttribute('data-id'));
        if (c) downloadVCard(c);
      });
    });

    container.querySelectorAll('.sc-btn-del').forEach(btn => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        if (!confirm('Delete this contact from Rolodex?')) return;
        const res = await fetch(`/api/contacts/${encodeURIComponent(id)}`, { method: 'DELETE', headers });
        const data = await res.json();
        if (data.success) {
          contacts = contacts.filter(c => c.id !== id);
          showToast('Contact deleted');
        }
      });
    });

    const modalForm = container.querySelector('#sc-modal-form');
    if (modalForm) {
      container.querySelector('#sc-modal-close')?.addEventListener('click', () => {
        showAddModal = false;
        activeContact = null;
        render();
      });

      const fileInput = container.querySelector('#sc-card-file');
      if (fileInput) {
        fileInput.addEventListener('change', async (e) => {
          const file = e.target.files?.[0];
          if (!file) return;
          const fd = new FormData();
          fd.append('file', file);
          try {
            const up = await fetch('/api/upload', { method: 'POST', headers, body: fd });
            const upData = await up.json();
            if (upData.success && upData.url) {
              cardPreviewUrl = upData.url;
              const imgEl = container.querySelector('#sc-card-preview');
              if (imgEl) { imgEl.src = resolveAssetUrl(cardPreviewUrl); imgEl.style.display = 'block'; }
            }
          } catch (_) {}
        });
      }

      modalForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
          name: container.querySelector('#sc-name').value.trim(),
          phone: container.querySelector('#sc-phone').value.trim(),
          email: container.querySelector('#sc-email').value.trim(),
          company: container.querySelector('#sc-company').value.trim(),
          designation: container.querySelector('#sc-desig').value.trim(),
          city: container.querySelector('#sc-city').value.trim(),
          eventTag: container.querySelector('#sc-event').value.trim() || 'Business Card Scan',
          notes: container.querySelector('#sc-notes').value.trim(),
          photoUrl: cardPreviewUrl
        };
        const isEdit = Boolean(activeContact);
        const url = isEdit ? `/api/contacts/${encodeURIComponent(activeContact.id)}` : '/api/contacts';
        const method = isEdit ? 'PUT' : 'POST';
        const res = await fetch(url, {
          method,
          headers: { 'Content-Type': 'application/json', ...headers },
          body: JSON.stringify(payload)
        });
        const data = await res.json();
        if (data.success) {
          showAddModal = false;
          activeContact = null;
          showToast(isEdit ? 'Contact updated!' : 'Contact saved to Rolodex!');
          loadContacts();
        }
      });
    }
  }

  function renderContactCard(c) {
    const img = resolveAssetUrl(c.photoUrl);
    const cleanPhone = (c.phone || '').replace(/[^0-9]/g, '');
    const waText = encodeURIComponent(`Hello ${c.name || ''}! Great connecting with you${c.eventTag ? ` at ${c.eventTag}` : ''}. Warm regards, ${user.name}${user.chapterName ? ` (${user.chapterName})` : ''}`);

    return `
      <div class="card-premium" style="padding:18px; display:flex; flex-direction:column; gap:10px;">
        <div style="display:flex; gap:12px; align-items:center;">
          <div style="width:48px; height:48px; border-radius:12px; background:#E0F2FE; overflow:hidden; display:flex; align-items:center; justify-content:center; font-weight:800; color:#005BAA; flex-shrink:0;">
            ${img ? `<img src="${escapeHtml(img)}" onerror="this.remove()" style="width:100%; height:100%; object-fit:cover;" />` : escapeHtml((c.name || 'C').charAt(0))}
          </div>
          <div style="flex:1; min-width:0;">
            <div style="font-size:15px; font-weight:800; color:#0F172A; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${escapeHtml(c.name)}</div>
            <div style="font-size:12px; color:#64748B;">${escapeHtml([c.designation, c.company].filter(Boolean).join(' • ') || c.email || c.phone)}</div>
          </div>
        </div>

        <div style="display:flex; gap:6px; flex-wrap:wrap;">
          <span style="background:#E6F8F5; color:#0F766E; font-size:10.5px; font-weight:700; padding:3px 9px; border-radius:12px;">📌 ${escapeHtml(c.eventTag || 'General')}</span>
          ${c.city ? `<span style="background:#F1F5F9; color:#475569; font-size:10.5px; font-weight:700; padding:3px 9px; border-radius:12px;">📍 ${escapeHtml(c.city)}</span>` : ''}
        </div>

        ${c.notes ? `<div style="font-size:12px; color:#475569; background:#F8FAFC; padding:8px 10px; border-radius:8px;">${escapeHtml(c.notes)}</div>` : ''}

        <div style="display:flex; gap:6px; flex-wrap:wrap; margin-top:2px;">
          ${cleanPhone ? `<a href="https://wa.me/${cleanPhone}?text=${waText}" target="_blank" style="text-decoration:none; background:#ECFDF5; color:#15803D; font-size:11.5px; font-weight:700; padding:6px 10px; border-radius:8px;">💬 WhatsApp Welcome</a>` : ''}
          <button class="sc-btn-vcf" data-id="${escapeHtml(c.id)}" style="background:#F0F9FF; border:1px solid #BAE6FD; color:#0369A1; font-size:11.5px; font-weight:700; padding:6px 10px; border-radius:8px; cursor:pointer;">📇 .VCF</button>
          <button class="sc-btn-edit" data-id="${escapeHtml(c.id)}" style="background:#F1F5F9; border:none; color:#334155; font-size:11.5px; font-weight:700; padding:6px 10px; border-radius:8px; cursor:pointer;">Edit</button>
          <button class="sc-btn-del" data-id="${escapeHtml(c.id)}" style="background:none; border:none; color:#EF4444; font-size:11.5px; font-weight:700; padding:6px 8px; cursor:pointer;">Delete</button>
        </div>
      </div>
    `;
  }

  function renderAddOrEditModal(existing) {
    const c = existing || {};
    const imgUrl = resolveAssetUrl(cardPreviewUrl || c.photoUrl);
    return `
      <div class="jci-modal-backdrop">
        <div class="jci-modal-card" style="max-width:520px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
            <h3 style="font-size:18px; font-weight:800;">${existing ? 'Edit Rolodex Contact' : 'Scan / Save Business Card'}</h3>
            <button id="sc-modal-close" style="background:#f1f5f9; border:none; width:32px; height:32px; border-radius:50%; cursor:pointer;">✕</button>
          </div>

          <form id="sc-modal-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
            <div style="grid-column:1 / -1; background:#F6F8FC; border:1.5px dashed #CBD5E1; border-radius:12px; padding:12px; text-align:center;">
              <label style="font-size:12px; font-weight:700; color:#005BAA; cursor:pointer; display:block;">
                📸 Upload / Capture Card Photo
                <input type="file" id="sc-card-file" accept="image/*" capture="environment" style="display:none;" />
              </label>
              <img id="sc-card-preview" src="${escapeHtml(imgUrl)}" style="display:${imgUrl ? 'block' : 'none'}; max-height:140px; margin:10px auto 0; border-radius:8px;" />
            </div>

            <div><label style="font-size:11.5px; font-weight:700;">Full Name *</label><input id="sc-name" class="form-control" value="${escapeHtml(c.name || '')}" required /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Phone</label><input id="sc-phone" class="form-control" value="${escapeHtml(c.phone || '')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Email</label><input id="sc-email" class="form-control" value="${escapeHtml(c.email || '')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Company</label><input id="sc-company" class="form-control" value="${escapeHtml(c.company || '')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">Designation</label><input id="sc-desig" class="form-control" value="${escapeHtml(c.designation || '')}" /></div>
            <div><label style="font-size:11.5px; font-weight:700;">City</label><input id="sc-city" class="form-control" value="${escapeHtml(c.city || '')}" /></div>
            <div style="grid-column:1 / -1;"><label style="font-size:11.5px; font-weight:700;">Event Tag</label><input id="sc-event" class="form-control" value="${escapeHtml(c.eventTag || 'Business Card Scan')}" /></div>
            <div style="grid-column:1 / -1;"><label style="font-size:11.5px; font-weight:700;">Notes</label><textarea id="sc-notes" class="form-control" rows="2">${escapeHtml(c.notes || '')}</textarea></div>
            <div style="grid-column:1 / -1;">
              <button type="submit" class="btn-primary">${existing ? 'Update Contact' : 'Save to Rolodex'}</button>
            </div>
          </form>
        </div>
      </div>
    `;
  }

  loadContacts();
}
