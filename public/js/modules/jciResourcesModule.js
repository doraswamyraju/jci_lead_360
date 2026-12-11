import { escapeHtml } from './authService.js';

/**
 * JCI Resources & Official 2026 Identity Hub (Matches iOS JciResourcesView.swift + JciLogoGenerator.swift)
 * - Official 2026 Brand Guidelines v1.2 Vector Logo Generator (4 official colourways + 3 social avatars)
 * - Exports crisp 2400x1600 PNG & scalable SVG
 * - Coming Soon Stationery Kits (Letterhead, Visiting Card, Certificate) + Governance Guides
 */

const SVG_PATH_J = 'M396.6,411.8v368c0,55.9-45.6,101.5-101.5,101.5c-28,0-53.3-11.4-71.7-29.8l-73,73c37,37,88.2,60,144.7,60s107.7-22.9,144.7-60c37-37,60-88.2,60-144.7v-368H396.6z';
const SVG_PATH_C = 'M751.7,827.6c-71.4-71.4-71.4-187.7,0-259.1s187.7-71.4,259.1,0l0,0l72.9-72.9l0,0c-111.8-111.8-293.1-111.8-404.9,0C567,607.4,567,788.7,678.9,900.5c111.8,111.8,293.1,111.8,404.9,0l-72.9-72.9C939.4,899,823.2,899,751.7,827.6z';
const SVG_PATH_SHIELD_TEAL = 'M2188,377.7c-23.7-13.4-48.3-25.6-73.8-36.3c4,26,6.7,52.3,7.9,79.1v0.2c0.7,13.1,1,26.1,1,39.2c0,7.7-0.2,15.5-0.5,23.2c-0.5,26-2.6,51.6-5.8,76.8c-2.4,20.1-5.8,40-9.8,59.8c-5.2,24.8-11.3,49-18.7,72.9c-19.3,63.1-46.4,122.7-79.9,177.9c-12,19.8-24.9,38.8-38.7,57.4c-10.7,14.8-22,29.2-34,43.1c-14.8,17.5-30.4,34.4-46.8,50.5c-13.1,13.1-26.6,25.8-40.7,37.6c-17.5,15.3-35.9,29.7-54.8,43.1c17.5,15.8,35.9,30.8,54.8,45.2c18.9-14.3,37.3-29.2,55-45c14.1-12.4,27.7-25.3,40.7-38.7c16.3-16.3,31.8-33.3,46.8-51.1c11.9-14.1,23.2-28.5,34.2-43.5c13.6-18.4,26.3-37.3,38.5-56.9c31.6-51.1,58.3-105.9,78.7-163.5c9.1-25.3,17-51.2,23.7-77.7c5.3-21,9.8-42.3,13.4-63.8c4.6-26.5,8.1-53.5,10.1-80.8c1.7-21.7,2.6-43.7,2.6-65.7v-1.2C2192,432.2,2190.6,404.7,2188,377.7z';
const SVG_PATH_SHIELD_CYAN = 'M1760.6,971c-12-13.9-23.4-28.4-34-43.1c-13.8-18.6-26.6-37.6-38.7-57.4c-33.5-55.2-60.7-114.8-79.9-177.9c-7.4-23.9-13.6-48.1-18.7-72.9c-4-19.8-7.4-39.7-9.8-59.8c-3.3-25.3-5.3-50.9-5.8-76.8c-0.3-7.7-0.5-15.5-0.5-23.2c0-13.1,0.3-26.1,1-39.2v-0.2c18.4-9.1,37.3-17.4,56.7-24.6c23.2-8.6,47.1-16,71.5-22c18.7-4.5,37.8-8.1,57.2-10.8c23.2-3.4,46.8-5.5,70.8-6.2c5.8-0.2,11.9-0.2,17.7-0.2s11.9,0,17.7,0.2c24.1,0.7,47.6,2.7,70.8,6.2c19.4,2.8,38.5,6.4,57.3,10.8c24.4,6,48.3,13.4,71.5,22c-2.2-25.8-5.8-51.2-10.7-76.3c-24.2-7.7-49-13.9-74.4-18.9c-19.4-3.8-39.2-6.7-59.3-8.8c-23.9-2.6-48-4-72.6-4c-0.2,0-0.2,0-0.3,0s-0.2,0-0.3,0c-24.6,0-48.7,1.4-72.5,4c-20.1,2.1-39.9,5-59.3,8.8c-25.4,5-50.2,11.2-74.4,18.9c-20.3,6.4-40.1,13.6-59.5,21.8h-0.2c-25.4,10.7-49.9,22.9-73.6,36.3c-2.6,27-4,54.5-4,82.2v1.2c0,22,0.9,44,2.6,65.7c2.1,27.3,5.5,54.3,10.1,80.8c3.6,21.5,8.1,42.6,13.6,63.6c6.5,26.5,14.4,52.4,23.6,77.7c20.5,57.6,47.1,112.4,78.9,163.5c12,19.6,24.8,38.5,38.5,56.9c10.8,15,22.2,29.4,34.2,43.5c14.8,17.7,30.4,34.9,46.6,51.2c19.1-13.1,37.5-27.3,55-42.3C1791,1005.4,1775.4,988.6,1760.6,971z';
const SVG_PATH_SHIELD_CREST1 = 'M1848.1,789.4c14.3-22.3,27.2-45.7,38.5-70c16.2-34,29.1-70,38.7-107.1c5.5-22,10-44.5,13.1-67.6c-22.2-4.6-44.9-7.6-68.1-8.8c-7.4-0.3-14.8-0.5-22.2-0.5s-14.8,0.2-22.2,0.5c-23.2,1.2-45.9,4.1-68.1,8.8c3.1,23,7.6,45.6,13.1,67.6c9.6,37.1,22.5,73.1,38.7,107.1C1821,743.6,1833.8,767,1848.1,789.4z';
const SVG_PATH_SHIELD_CREST2 = 'M1704.2,559.7c-22.5,7.6-44.4,17.2-65,28.4c4.1,23.9,9.5,47.3,15.8,70.3c17.2,61.2,42.1,119.3,73.6,172.9c11.9,20.5,24.8,40.2,38.5,59.1c10.8,15.1,22.4,29.6,34.2,43.7c14.8,17.5,30.4,34.4,46.8,50.4c16.3-16,32-32.8,46.8-50.4c11.9-14.1,23.4-28.5,34.2-43.7c13.8-18.9,26.6-38.7,38.5-59.1c31.5-53.6,56.4-111.7,73.6-172.9c6.4-23,11.7-46.4,15.8-70.3c3.4-19.1,6-38.2,7.9-57.6v-0.2c2.1-23.2,3.3-46.8,3.3-70.5v-3.6c-22.4-9.5-45.6-17.5-69.3-24.2c-18.2-5-37-9.1-55.9-12.4c-22.7-3.8-45.9-6.4-69.5-7.4c-8.4-0.3-16.8-0.5-25.4-0.5c-8.4,0-17,0.2-25.4,0.5c-23.6,1-46.8,3.6-69.5,7.6c-19.1,3.1-37.6,7.2-55.9,12.2v0.2c-23.9,6.5-46.9,14.6-69.3,24.2v3.4c0,23.7,1.2,47.3,3.3,70.5c21.3-10.5,43.7-19.4,66.9-26.8c17.7-5.5,35.9-10.1,54.5-13.8c22.2-4.5,45-7.2,68.4-8.4c8.9-0.7,17.9-0.9,27-0.9s18.1,0.2,27,0.9c23.4,1.2,46.2,4,68.4,8.4c18.6,3.6,36.8,8.3,54.5,13.8c-1.2,18.9-3.3,37.6-6,56v0.2c-3.4,23.2-8.1,45.7-13.9,67.9c-13.2,51.6-32.7,100.7-57.3,146.6c-11.7,21.8-24.6,43-38.5,63.3c-10.7,15.6-22.2,30.8-34.2,45.5c-12-14.8-23.6-29.9-34.2-45.5c-13.9-20.3-26.8-41.4-38.5-63.3c-24.6-45.9-44-95.1-57.3-146.6C1712.3,605.4,1707.7,582.9,1704.2,559.7z';
const SVG_PATH_TM_T = 'M2122.4,920.2v6.3h17.7v58h6.9v-58h17.6v-6.3H2122.4z';
const SVG_PATH_TM_M = 'M2232.7,920.2 2232.7,984.5 2225.7,984.5 2225.7,933.4 2204.3,964.7 2203.7,964.7 2182.3,933.2 2182.3,984.5 2175.2,984.5 2175.2,920.2 2181.4,920.2 2204,953.2 2226.6,920.2';

const COLOURWAYS = [
  { id: 'default', title: 'Default (Full Color)', desc: 'Primary colorway on white or light backgrounds', bg: '#FFFFFF', wordmark: '#130F2D', teal: '#57BCBC', cyan: '#0097D7', loc: '#0097D7' },
  { id: 'inverted', title: 'Inverted (White / Dark)', desc: 'For dark backgrounds: white wordmark with teal shield', bg: '#130F2D', wordmark: '#FFFFFF', teal: '#57BCBC', cyan: '#FFFFFF', loc: '#FFFFFF' },
  { id: 'monoBlack', title: 'Monochrome Black', desc: '100% Black for single-color print', bg: '#FFFFFF', wordmark: '#000000', teal: '#000000', cyan: '#000000', loc: '#000000' },
  { id: 'monoWhite', title: 'Monochrome White', desc: '100% White for solid blue or photo backdrops', bg: '#0097D7', wordmark: '#FFFFFF', teal: '#FFFFFF', cyan: '#FFFFFF', loc: '#FFFFFF' }
];

function toProperCase(str) {
  return (str || '').trim().split(/\s+/).filter(Boolean).map(w => {
    const l = w.toLowerCase();
    if (l === 'jci') return 'JCI';
    if (l === 'lo') return 'LO';
    return l.charAt(0).toUpperCase() + l.slice(1);
  }).join(' ');
}

function buildOfficialSvg(cw, line1, line2, isSecondary, isTransparent) {
  const c1 = toProperCase(line1 || 'Tirupati');
  const c2 = toProperCase(line2);
  const shiftY = c2 ? -100 : 0;
  const bgRect = isTransparent ? '' : `<rect width="2400" height="1600" fill="${cw.bg}"/>`;
  const secText = isSecondary
    ? `<text x="185" y="${1070 + shiftY}" font-family="'Plus Jakarta Sans', sans-serif" font-weight="600" font-size="42" fill="${cw.wordmark}" opacity="0.85">Junior Chamber International</text>`
    : '';
  const locText = !c2
    ? `<text x="185" y="${(isSecondary ? 1255 : 1305) + shiftY}" font-family="'Plus Jakarta Sans', sans-serif" font-weight="700" font-size="120" fill="${cw.loc}">${escapeHtml(c1)}</text>`
    : `<text x="185" y="${(isSecondary ? 1210 : 1240) + shiftY}" font-family="'Plus Jakarta Sans', sans-serif" font-weight="700" font-size="110" fill="${cw.loc}">${escapeHtml(c1)}</text>
       <text x="185" y="${(isSecondary ? 1340 : 1370) + shiftY}" font-family="'Plus Jakarta Sans', sans-serif" font-weight="700" font-size="110" fill="${cw.loc}">${escapeHtml(c2)}</text>`;

  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 2400 1600" width="2400" height="1600">
    ${bgRect}
    <g transform="translate(0, ${shiftY})">
      <path d="${SVG_PATH_J}" fill="${cw.wordmark}"/>
      <path d="${SVG_PATH_C}" fill="${cw.wordmark}"/>
      <rect x="1187.1" y="411.8" width="103.2" height="572.7" fill="${cw.wordmark}"/>
      <path d="${SVG_PATH_SHIELD_TEAL}" fill="${cw.teal}"/>
      <path d="${SVG_PATH_SHIELD_CYAN}" fill="${cw.cyan}"/>
      <path d="${SVG_PATH_SHIELD_CREST1}" fill="${cw.wordmark}"/>
      <path d="${SVG_PATH_SHIELD_CREST2}" fill="${cw.wordmark}"/>
      <path d="${SVG_PATH_TM_T}" fill="${cw.wordmark}"/>
      <path d="${SVG_PATH_TM_M}" fill="${cw.wordmark}"/>
    </g>
    ${secText}
    ${locText}
  </svg>`;
}

export function renderJciResourcesModule(container, user) {
  let selectedCategory = 0; // 0: Official Logo 2026, 1: Letterhead, 2: Visiting Card, 3: Certificate, 4: Governance
  const defaultLoc = (user.chapterName || 'Tirupati').replace(/jci/i, '').trim() || 'Tirupati';
  let line1 = defaultLoc;
  let line2 = '';
  let isSecondary = false;
  let isTransparent = false;

  const tabs = [
    { id: 0, label: '🎨 Official Logo 2026', badge: 'Active' },
    { id: 1, label: '📄 Letterhead', badge: 'Q1 2027' },
    { id: 2, label: '🪪 Visiting Card', badge: 'Q1 2027' },
    { id: 3, label: '🏆 Certificate', badge: 'Q1 2027' },
    { id: 4, label: '📚 Governance', badge: 'Guides' }
  ];

  function downloadSvg(svgString, filename) {
    const blob = new Blob([svgString], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  }

  function downloadPngFromSvg(svgString, filename) {
    const blob = new Blob([svgString], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const img = new Image();
    img.onload = () => {
      const canvas = document.createElement('canvas');
      canvas.width = 2400;
      canvas.height = 1600;
      const ctx = canvas.getContext('2d');
      ctx.drawImage(img, 0, 0, 2400, 1600);
      URL.revokeObjectURL(url);
      const a = document.createElement('a');
      a.download = filename;
      a.href = canvas.toDataURL('image/png', 1.0);
      a.click();
    };
    img.src = url;
  }

  function render() {
    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:18px;">
        <div class="card-premium" style="padding:20px 24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:16px;">
            <div>
              <h2 style="font-size:21px; font-weight:800; color:#0F182E;">🗂️ JCI Brand & Resources Hub</h2>
              <p style="font-size:12.5px; color:#64748B;">Conforming to JCI Brand Guidelines 2026 (v1.2) • PMS 2925 C, 5395 C & 3255 C</p>
            </div>
            <span class="badge badge-president">2026 Guidelines v1.2</span>
          </div>

          <div class="jci-pill-tabs">
            ${tabs.map(t => `
              <button class="jci-pill-tab res-tab ${selectedCategory === t.id ? 'active' : ''}" data-id="${t.id}">${t.label}</button>
            `).join('')}
          </div>
        </div>

        ${selectedCategory === 0 ? renderLogoStudio()
          : selectedCategory === 1 ? renderComingSoon('📄', 'Official LO Letterhead Generator', 'Automated vector Letterhead creator with chapter logo, president signature zone, and postal footer conforming to JCI Brand Guidelines 2026.', ['Single & Double Page Executive Layouts', 'Pre-populated Chapter Executive Roster', 'Zone & National Affiliation Crests', 'Export as High-Resolution Print-Ready PDF'])
          : selectedCategory === 2 ? renderComingSoon('🪪', 'Jaycee Visiting Card Kit', 'Customized double-sided business card templates incorporating dynamic personal QR code and official chapter branding.', ['Standard 3.5" x 2" Bleed & Cut Guides', 'High-Res Vector PDF for Commercial Printers', 'Dynamic vCard QR Code on Backside', 'Matte & Velvet Finish Simulation'])
          : selectedCategory === 3 ? renderComingSoon('🏆', 'Official Citation & Certificate Maker', 'Generate certificates of appreciation, participation, and outstanding leadership recognition with gold foil borders and chapter seal.', ['Certificate of Appreciation & Participation', 'Zone Officer & Speaker Felicitation Templates', 'Dynamic Recipient Name & Project Title Insertion', 'Print-Ready Landscape Vector PDF Export'])
          : renderGovernance()}
      </div>
    `;

    container.querySelectorAll('.res-tab').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedCategory = Number(btn.getAttribute('data-id'));
        render();
      });
    });

    if (selectedCategory === 0) {
      const l1 = container.querySelector('#logo-line1');
      const l2 = container.querySelector('#logo-line2');
      const sec = container.querySelector('#logo-sec');
      const tr = container.querySelector('#logo-trans');

      const updatePreviews = () => {
        line1 = l1.value;
        line2 = l2.value;
        isSecondary = sec.checked;
        isTransparent = tr.checked;
        COLOURWAYS.forEach(cw => {
          const holder = container.querySelector(`#logo-preview-${cw.id}`);
          if (holder) holder.innerHTML = buildOfficialSvg(cw, line1, line2, isSecondary, isTransparent);
        });
      };

      l1?.addEventListener('input', updatePreviews);
      l2?.addEventListener('input', updatePreviews);
      sec?.addEventListener('change', updatePreviews);
      tr?.addEventListener('change', updatePreviews);

      container.querySelectorAll('.btn-dl-png').forEach(btn => {
        btn.addEventListener('click', () => {
          const cw = COLOURWAYS.find(c => c.id === btn.getAttribute('data-cw'));
          if (!cw) return;
          const svg = buildOfficialSvg(cw, line1, line2, isSecondary, isTransparent);
          downloadPngFromSvg(svg, `JCI_${toProperCase(line1 || 'Chapter').replace(/\s+/g, '_')}_${cw.id}.png`);
        });
      });

      container.querySelectorAll('.btn-dl-svg').forEach(btn => {
        btn.addEventListener('click', () => {
          const cw = COLOURWAYS.find(c => c.id === btn.getAttribute('data-cw'));
          if (!cw) return;
          const svg = buildOfficialSvg(cw, line1, line2, isSecondary, isTransparent);
          downloadSvg(svg, `JCI_${toProperCase(line1 || 'Chapter').replace(/\s+/g, '_')}_${cw.id}.svg`);
        });
      });
    }
  }

  function renderLogoStudio() {
    return `
      <div class="card-premium" style="padding:22px;">
        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(210px,1fr)); gap:14px; margin-bottom:20px; background:#F6F8FC; padding:16px; border-radius:14px; border:1px solid #E2E8F0;">
          <div>
            <label style="font-size:11.5px; font-weight:700; display:block; margin-bottom:4px;">Location Line 1 (Proper Case)</label>
            <input id="logo-line1" class="form-control" value="${escapeHtml(line1)}" placeholder="e.g. Tirupati" />
          </div>
          <div>
            <label style="font-size:11.5px; font-weight:700; display:block; margin-bottom:4px;">Location Line 2 (Optional)</label>
            <input id="logo-line2" class="form-control" value="${escapeHtml(line2)}" placeholder="e.g. Innovations" />
          </div>
          <label style="display:flex; align-items:center; gap:8px; font-size:12.5px; font-weight:700; cursor:pointer; padding-top:18px;">
            <input type="checkbox" id="logo-sec" ${isSecondary ? 'checked' : ''} /> Secondary Logo ("Junior Chamber International")
          </label>
          <label style="display:flex; align-items:center; gap:8px; font-size:12.5px; font-weight:700; cursor:pointer; padding-top:18px;">
            <input type="checkbox" id="logo-trans" ${isTransparent ? 'checked' : ''} /> Transparent PNG Background
          </label>
        </div>

        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(290px,1fr)); gap:16px;">
          ${COLOURWAYS.map(cw => `
            <div style="border:1px solid #E2E8F0; border-radius:16px; overflow:hidden; background:#fff; display:flex; flex-direction:column;">
              <div id="logo-preview-${cw.id}" style="aspect-ratio:3/2; display:flex; align-items:center; justify-content:center; background:${isTransparent ? 'repeating-conic-gradient(#e2e8f0 0% 25%, #fff 0% 50%) 50% / 16px 16px' : cw.bg}; padding:10px;">
                ${buildOfficialSvg(cw, line1, line2, isSecondary, isTransparent)}
              </div>
              <div style="padding:14px; border-top:1px solid #E2E8F0;">
                <div style="font-size:14px; font-weight:800; color:#0F172A;">${escapeHtml(cw.title)}</div>
                <div style="font-size:11.5px; color:#64748B; margin:2px 0 12px;">${escapeHtml(cw.desc)}</div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                  <button class="btn-dl-png" data-cw="${cw.id}" style="background:#005BAA; color:#fff; border:none; padding:8px; border-radius:9px; font-size:12px; font-weight:700; cursor:pointer;">⬇️ PNG (2400px)</button>
                  <button class="btn-dl-svg" data-cw="${cw.id}" style="background:#F1F5F9; color:#0F172A; border:1px solid #CBD5E1; padding:8px; border-radius:9px; font-size:12px; font-weight:700; cursor:pointer;">📐 SVG Vector</button>
                </div>
              </div>
            </div>
          `).join('')}
        </div>
      </div>
    `;
  }

  function renderComingSoon(emoji, title, desc, features) {
    return `
      <div class="card-premium" style="text-align:center; max-width:640px; margin:0 auto; padding:36px 28px;">
        <div style="font-size:52px; margin-bottom:10px;">${emoji}</div>
        <span class="badge" style="background:#FEF3C7; color:#92400E; margin-bottom:10px;">Coming Soon • Q1 2027</span>
        <h3 style="font-size:20px; font-weight:800; color:#0F182E; margin-bottom:8px;">${escapeHtml(title)}</h3>
        <p style="font-size:13.5px; color:#64748B; line-height:1.5; margin-bottom:20px;">${escapeHtml(desc)}</p>
        <div style="text-align:left; background:#F6F8FC; border-radius:14px; padding:16px; display:flex; flex-direction:column; gap:8px;">
          ${features.map(f => `<div style="font-size:13px; font-weight:600; color:#334155;">✓ ${escapeHtml(f)}</div>`).join('')}
        </div>
      </div>
    `;
  }

  function renderGovernance() {
    const docs = [
      { title: 'JCI Brand Guidelines 2026 (v1.2)', sub: 'Official PMS Palette (#0097D7, #130F2D, #57BCBC), Plus Jakarta Sans & Proper Case Rules', tag: 'Identity' },
      { title: 'JCI Constitution & Policy Manual', sub: 'Charter governance, LOM bylaws, board responsibilities, and parliamentary procedures', tag: 'Governance' },
      { title: '100% Efficiency 2027 Checklist', sub: 'Monthly reporting calendar, mandatory GBM/budget filings, and TOYP nominations', tag: 'Operations' },
      { title: 'Protocol & Flag Salutation Handbook', sub: 'Official JCI Creed, invocation order, dais seating, and ceremony scripts', tag: 'Protocol' }
    ];
    return `
      <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(300px,1fr)); gap:14px;">
        ${docs.map(d => `
          <div class="card-premium" style="padding:20px;">
            <span style="background:#E0F2FE; color:#005BAA; font-size:10.5px; font-weight:800; padding:3px 9px; border-radius:10px;">${escapeHtml(d.tag)}</span>
            <h4 style="font-size:16px; font-weight:800; color:#0F172A; margin:8px 0 4px;">${escapeHtml(d.title)}</h4>
            <p style="font-size:12.5px; color:#64748B; line-height:1.45;">${escapeHtml(d.sub)}</p>
          </div>
        `).join('')}
      </div>
    `;
  }

  render();
}
