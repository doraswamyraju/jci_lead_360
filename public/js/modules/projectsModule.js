import { escapeHtml } from './authService.js';

/**
 * Projects & Chapter KPIs Module (Matches iOS ProjectsAndTasksView.swift)
 * Supports filtering across JCI 4 Areas of Opportunity + adding/updating chapter projects.
 */

const DEFAULT_PROJECTS = [
  { id: 'p1', title: 'Installation Ceremony 2027', category: 'Individual', progress: 0.85, dueDate: '15 Jan 2027', status: 'In Progress' },
  { id: 'p2', title: 'Youth Leadership Conclave', category: 'Community', progress: 0.40, dueDate: '28 Feb 2027', status: 'Planning' },
  { id: 'p3', title: 'B2B Chapter Networking Expo', category: 'Business', progress: 0.65, dueDate: '12 Mar 2027', status: 'In Progress' },
  { id: 'p4', title: 'Global Sister Chapter Summit', category: 'International', progress: 0.15, dueDate: '25 Apr 2027', status: 'Initiated' }
];

export function renderProjectsModule(container, user) {
  const storageKey = `lead360_projects_${user.chapterId || 'default'}`;
  let projects = [];
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) || 'null');
    projects = Array.isArray(saved) && saved.length > 0 ? saved : [...DEFAULT_PROJECTS];
  } catch {
    projects = [...DEFAULT_PROJECTS];
  }

  const categories = ['All', 'Community', 'Business', 'Individual', 'International'];
  let selectedFilter = 'All';
  let showAddForm = false;

  function persist() {
    localStorage.setItem(storageKey, JSON.stringify(projects));
  }

  function render() {
    const filtered = selectedFilter === 'All'
      ? projects
      : projects.filter(p => p.category === selectedFilter);

    container.innerHTML = `
      <div class="card-premium">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:14px; margin-bottom:20px;">
          <div>
            <h2 style="font-size:22px; font-weight:800; color:#0F172A;">🚀 Projects & Chapter KPIs</h2>
            <p style="font-size:13px; color:#64748B; margin-top:4px;">${escapeHtml(user.chapterName || 'Partner Chapter')} • 4 Chapter Areas of Opportunity</p>
          </div>
          <button id="btn-toggle-add-proj" style="background:linear-gradient(90deg,#005BAA,#0097D8); color:#fff; border:none; padding:10px 18px; border-radius:12px; font-size:13px; font-weight:700; cursor:pointer;">
            ${showAddForm ? '✕ Close' : '+ Add Project'}
          </button>
        </div>

        ${showAddForm ? `
          <form id="add-project-form" style="background:#F6F8FC; border:1px solid #E2E8F0; border-radius:16px; padding:18px; margin-bottom:20px; display:grid; grid-template-columns:repeat(auto-fit,minmax(190px,1fr)); gap:12px;">
            <div>
              <label style="font-size:11.5px; font-weight:700; color:#475569; display:block; margin-bottom:4px;">Project Title</label>
              <input type="text" id="proj-title" class="form-control" placeholder="e.g. Clean Campus Drive" required />
            </div>
            <div>
              <label style="font-size:11.5px; font-weight:700; color:#475569; display:block; margin-bottom:4px;">Area of Opportunity</label>
              <select id="proj-cat" class="form-control">
                <option value="Community">Community</option>
                <option value="Business">Business</option>
                <option value="Individual">Individual</option>
                <option value="International">International</option>
              </select>
            </div>
            <div>
              <label style="font-size:11.5px; font-weight:700; color:#475569; display:block; margin-bottom:4px;">Target Date</label>
              <input type="text" id="proj-due" class="form-control" placeholder="e.g. 20 May 2027" required />
            </div>
            <div>
              <label style="font-size:11.5px; font-weight:700; color:#475569; display:block; margin-bottom:4px;">Initial Progress (%)</label>
              <input type="number" id="proj-prog" class="form-control" min="0" max="100" value="25" required />
            </div>
            <div style="grid-column:1 / -1; display:flex; justify-content:flex-end;">
              <button type="submit" style="background:#005BAA; color:#fff; border:none; padding:10px 20px; border-radius:10px; font-weight:700; cursor:pointer;">Save Project</button>
            </div>
          </form>
        ` : ''}

        <div class="jci-pill-tabs" style="margin-bottom:20px;">
          ${categories.map(cat => `
            <button class="jci-pill-tab proj-cat-btn ${selectedFilter === cat ? 'active' : ''}" data-cat="${cat}">${cat}</button>
          `).join('')}
        </div>

        <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(300px,1fr)); gap:16px;">
          ${filtered.map(item => {
            const pct = Math.round((item.progress || 0) * 100);
            return `
              <div style="background:#fff; border:1px solid #E2E8F0; border-radius:18px; padding:18px; box-shadow:var(--shadow-sm); display:flex; flex-direction:column; gap:12px;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                  <span style="background:rgba(0,91,170,0.1); color:#005BAA; font-size:10px; font-weight:800; padding:4px 9px; border-radius:6px; text-transform:uppercase;">${escapeHtml(item.category)}</span>
                  <span style="font-size:12px; font-weight:600; color:#64748B;">${escapeHtml(item.dueDate)}</span>
                </div>
                <div style="font-size:16px; font-weight:800; color:#0F172A;">${escapeHtml(item.title)}</div>
                <div>
                  <div style="display:flex; justify-content:space-between; font-size:11.5px; margin-bottom:6px;">
                    <span style="color:#64748B; font-weight:600;">Execution Progress • ${escapeHtml(item.status || 'Active')}</span>
                    <span style="color:#005BAA; font-weight:800;">${pct}%</span>
                  </div>
                  <div style="height:8px; background:#E2E8F0; border-radius:6px; overflow:hidden;">
                    <div style="width:${pct}%; height:100%; background:linear-gradient(90deg,#005BAA,#0097D8); border-radius:6px;"></div>
                  </div>
                </div>
                <div style="display:flex; justify-content:space-between; align-items:center; padding-top:6px; border-top:1px solid #F1F5F9;">
                  <input type="range" min="0" max="100" step="5" value="${pct}" class="proj-range" data-id="${escapeHtml(item.id)}" style="flex:1; accent-color:#005BAA; cursor:pointer;" title="Adjust progress" />
                  <button class="proj-del-btn" data-id="${escapeHtml(item.id)}" style="background:none; border:none; color:#ef4444; font-size:12px; font-weight:700; cursor:pointer; margin-left:10px;">Remove</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      </div>
    `;

    container.querySelector('#btn-toggle-add-proj')?.addEventListener('click', () => {
      showAddForm = !showAddForm;
      render();
    });

    container.querySelectorAll('.proj-cat-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedFilter = btn.getAttribute('data-cat');
        render();
      });
    });

    const addForm = container.querySelector('#add-project-form');
    if (addForm) {
      addForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const progVal = Math.min(100, Math.max(0, Number(container.querySelector('#proj-prog').value) || 0)) / 100;
        projects.unshift({
          id: `p_${Date.now()}`,
          title: container.querySelector('#proj-title').value.trim(),
          category: container.querySelector('#proj-cat').value,
          dueDate: container.querySelector('#proj-due').value.trim(),
          progress: progVal,
          status: progVal >= 1 ? 'Completed' : progVal >= 0.5 ? 'In Progress' : 'Planning'
        });
        persist();
        showAddForm = false;
        render();
      });
    }

    container.querySelectorAll('.proj-range').forEach(rng => {
      rng.addEventListener('change', (e) => {
        const id = rng.getAttribute('data-id');
        const val = Number(e.target.value) / 100;
        const found = projects.find(p => p.id === id);
        if (found) {
          found.progress = val;
          found.status = val >= 1 ? 'Completed' : val >= 0.5 ? 'In Progress' : 'Planning';
          persist();
          render();
        }
      });
    });

    container.querySelectorAll('.proj-del-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        projects = projects.filter(p => p.id !== id);
        persist();
        render();
      });
    });
  }

  render();
}
