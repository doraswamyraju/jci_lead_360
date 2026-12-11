import { escapeHtml } from './authService.js';

/**
 * LO Public Website Portal Builder (Matches iOS ChapterWebsiteBuilderView)
 * - Copyable public chapter link + live preview
 * - Editable Banner Headline, President's Welcome Note, and Public Section Toggles
 */

export function renderWebsiteBuilderModule(container, user) {
  const storageKey = `lead360_lo_site_${user.chapterId || 'default'}`;
  const slug = (user.chapterName || 'tirupati').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
  const liveUrl = `${window.location.origin}/join/${encodeURIComponent(user.chapterId || slug)}`;

  let config = {
    headline: `Welcome to ${user.chapterName || 'JCI Tirupati Innovations'}`,
    aboutMessage: 'Dedicated to leadership development, active citizenship, and impactful community projects throughout 2027.',
    showProjects: true,
    showBoard: true,
    showJoinForm: true
  };

  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) || 'null');
    if (saved) config = { ...config, ...saved };
  } catch (_) {}

  let copied = false;
  let savedToast = false;

  function render() {
    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:18px;">
        <div class="card-premium">
          <h2 style="font-size:21px; font-weight:800; color:#0F182E; margin-bottom:4px;">🌐 LO Public Website Portal</h2>
          <p style="font-size:12.5px; color:#64748B; margin-bottom:18px;">Configure your chapter's public homepage and share your live member onboarding URL.</p>

          <div style="background:#F6F8FC; border:1px solid #E2E8F0; border-radius:14px; padding:14px 16px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:20px;">
            <div>
              <div style="font-size:11px; font-weight:800; color:#64748B; text-transform:uppercase;">Live Public Link</div>
              <a href="${escapeHtml(liveUrl)}" target="_blank" style="font-size:13.5px; font-weight:700; color:#005BAA; text-decoration:none;">${escapeHtml(liveUrl)}</a>
            </div>
            <button id="web-btn-copy" style="background:#005BAA; color:#fff; border:none; padding:8px 16px; border-radius:10px; font-size:12.5px; font-weight:700; cursor:pointer;">${copied ? '✓ Copied!' : '📋 Copy Link'}</button>
          </div>

          <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(300px,1fr)); gap:22px; align-items:start;">
            <form id="lo-site-form" style="display:flex; flex-direction:column; gap:14px;">
              <div>
                <label style="font-size:12px; font-weight:700; display:block; margin-bottom:5px;">Banner Headline</label>
                <input id="lo-headline" class="form-control" value="${escapeHtml(config.headline)}" required />
              </div>
              <div>
                <label style="font-size:12px; font-weight:700; display:block; margin-bottom:5px;">President's Welcome Note</label>
                <textarea id="lo-about" class="form-control" rows="4" required>${escapeHtml(config.aboutMessage)}</textarea>
              </div>
              <div style="display:flex; flex-direction:column; gap:8px; background:#F8FAFC; padding:12px; border-radius:12px;">
                <label style="font-size:12.5px; font-weight:700; display:flex; align-items:center; gap:8px;"><input type="checkbox" id="lo-show-proj" ${config.showProjects ? 'checked' : ''} /> Show 2027 Projects Showcase</label>
                <label style="font-size:12.5px; font-weight:700; display:flex; align-items:center; gap:8px;"><input type="checkbox" id="lo-show-board" ${config.showBoard ? 'checked' : ''} /> Show LGB Executive Board</label>
                <label style="font-size:12.5px; font-weight:700; display:flex; align-items:center; gap:8px;"><input type="checkbox" id="lo-show-join" ${config.showJoinForm ? 'checked' : ''} /> Enable Public Join Application</label>
              </div>
              <button type="submit" class="btn-primary">Save Portal Content</button>
              ${savedToast ? `<div style="font-size:12.5px; font-weight:700; color:#15803D;">✓ Website portal configuration saved!</div>` : ''}
            </form>

            <!-- Live Preview Card -->
            <div style="border:1px solid #E2E8F0; border-radius:18px; overflow:hidden; background:#fff; box-shadow:var(--shadow-md);">
              <div style="background:linear-gradient(135deg,#0F182E,#005BAA); color:#fff; padding:24px;">
                <span style="font-size:10px; font-weight:800; color:#36BBA6; letter-spacing:1px; text-transform:uppercase;">Live Homepage Preview</span>
                <h3 style="font-size:20px; font-weight:800; margin:8px 0 6px;">${escapeHtml(config.headline)}</h3>
                <p style="font-size:12.5px; color:rgba(255,255,255,0.84); line-height:1.45;">${escapeHtml(config.aboutMessage)}</p>
              </div>
              <div style="padding:18px; display:flex; flex-direction:column; gap:10px;">
                <div style="font-size:12px; font-weight:700; color:#0F172A;">President: ${escapeHtml(user.name)}</div>
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                  ${config.showProjects ? `<span class="badge badge-president">🚀 Projects Live</span>` : ''}
                  ${config.showBoard ? `<span class="badge" style="background:#E6F8F5; color:#0F766E;">🪪 Board Roster</span>` : ''}
                  ${config.showJoinForm ? `<span class="badge" style="background:#FEF3C7; color:#92400E;">📝 Join CTA Active</span>` : ''}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    `;

    container.querySelector('#web-btn-copy')?.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(liveUrl);
        copied = true;
        render();
      } catch (_) {}
    });

    container.querySelector('#lo-site-form')?.addEventListener('submit', (e) => {
      e.preventDefault();
      config = {
        headline: container.querySelector('#lo-headline').value.trim(),
        aboutMessage: container.querySelector('#lo-about').value.trim(),
        showProjects: container.querySelector('#lo-show-proj').checked,
        showBoard: container.querySelector('#lo-show-board').checked,
        showJoinForm: container.querySelector('#lo-show-join').checked
      };
      localStorage.setItem(storageKey, JSON.stringify(config));
      savedToast = true;
      render();
    });
  }

  render();
}
