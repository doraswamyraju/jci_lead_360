import { escapeHtml } from './authService.js';

/**
 * Interactive 2027 Calendar & 100% Efficiency Milestones (Matches iOS InteractiveCalendarView.swift)
 * Combines interactive monthly 31-day grid with live backend /api/templates/calendar/events.
 */

const BUILTIN_MONTH_EVENTS = {
  15: {
    day: 15,
    title: '1st LOM General Body Meeting & Board Meeting',
    category: '⭐ 100% Efficiency',
    fullDate: 'Friday, 15th January 2027 • 6:30 PM',
    hasFlyer: true,
    description: 'Mandatory adoption of Chapter Plan of Action, Budget 2027, and committee appointments.'
  },
  26: {
    day: 26,
    title: 'Republic Day Flag Hoisting & Community Outreach',
    category: '🌍 Special National Day',
    fullDate: 'Tuesday, 26th January 2027 • 8:30 AM',
    hasFlyer: true,
    description: 'Flag salutation, fellowship breakfast, and community service project.'
  },
  31: {
    day: 31,
    title: 'Submission of 1st Month Efficiency Report',
    category: '🏛️ Compliance Deadline',
    fullDate: 'Sunday, 31st January 2027 • 11:59 PM',
    hasFlyer: false,
    description: 'Official reporting on JCI India national portal for 100% Efficiency points.'
  }
};

export function renderCalendarModule(container, user, onTriggerTemplate) {
  const token = localStorage.getItem('lead360_token');
  let selectedDay = 15;
  let apiEvents = [];

  // Jan 2027 starts on Friday (Mon=0..Sun=6 -> 4 leading blank cells)
  const leadingBlanks = 4;
  const daysInJan = 31;

  function render() {
    const selectedInfo = BUILTIN_MONTH_EVENTS[selectedDay] || null;
    const dayStr = String(selectedDay).padStart(2, '0');
    const matchingApiEvents = apiEvents.filter(ev => (ev.targetDate || '').endsWith(`-01-${dayStr}`));

    container.innerHTML = `
      <div style="display:flex; flex-direction:column; gap:20px;">
        <!-- Month Hero Banner -->
        <div style="background:linear-gradient(135deg,#0F182E,#005BAA); color:#fff; border-radius:20px; padding:22px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:14px;">
          <div>
            <div style="font-size:11px; font-weight:700; color:#94A3B8; text-transform:uppercase;">📅 Interactive Year Calendar</div>
            <h2 style="font-size:22px; font-weight:800; margin:4px 0;">January 2027 — Official Milestones</h2>
            <p style="font-size:13px; color:rgba(255,255,255,0.8);">Tap any highlighted date to inspect 100% Efficiency requirements or generate a flyer.</p>
          </div>
          <span class="badge" style="background:rgba(54,187,166,0.22); color:#6EE7B7; border:1px solid rgba(54,187,166,0.4);">Year 2027 Active</span>
        </div>

        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(320px,1fr)); gap:20px; align-items:start;">
          <!-- Interactive 31-day Monthly Grid -->
          <div class="card-premium" style="padding:20px;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
              <h3 style="font-size:16px; font-weight:800; color:#0F172A;">January 2027</h3>
              <span style="font-size:11px; color:#64748B; font-weight:600;">Blue dot = Milestone</span>
            </div>

            <div style="display:grid; grid-template-columns:repeat(7,1fr); gap:6px; text-align:center; margin-bottom:8px;">
              ${['M', 'T', 'W', 'T', 'F', 'S', 'S'].map(d => `<div style="font-size:11px; font-weight:800; color:#64748B;">${d}</div>`).join('')}
            </div>

            <div style="display:grid; grid-template-columns:repeat(7,1fr); gap:6px;">
              ${Array(leadingBlanks).fill('<div></div>').join('')}
              ${Array.from({ length: daysInJan }, (_, idx) => {
                const day = idx + 1;
                const dPad = String(day).padStart(2, '0');
                const hasEvent = Boolean(BUILTIN_MONTH_EVENTS[day]) || apiEvents.some(e => (e.targetDate || '').endsWith(`-01-${dPad}`));
                const isSelected = selectedDay === day;
                return `
                  <button class="cal-day-btn" data-day="${day}" style="
                    aspect-ratio:1; border-radius:12px; border:1px solid ${isSelected ? '#005BAA' : hasEvent ? '#BAE6FD' : '#E2E8F0'};
                    background:${isSelected ? '#005BAA' : hasEvent ? '#F0F9FF' : '#FFFFFF'};
                    color:${isSelected ? '#FFFFFF' : '#0F172A'};
                    font-size:13px; font-weight:${hasEvent || isSelected ? '800' : '600'};
                    cursor:pointer; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:3px;
                  ">
                    <span>${day}</span>
                    ${hasEvent ? `<span style="width:5px; height:5px; border-radius:50%; background:${isSelected ? '#fff' : '#0097D8'};"></span>` : ''}
                  </button>
                `;
              }).join('')}
            </div>
          </div>

          <!-- Selected Day Inspector -->
          <div class="card-premium" style="padding:22px;">
            <div style="font-size:11px; font-weight:800; color:#64748B; text-transform:uppercase; margin-bottom:10px;">Selected Date: ${selectedDay} January 2027</div>
            ${selectedInfo ? `
              <div style="background:#F6F8FC; border:1px solid #E2E8F0; border-radius:16px; padding:18px; margin-bottom:14px;">
                <span style="display:inline-block; background:#E0F2FE; color:#0369A1; font-size:11px; font-weight:800; padding:4px 10px; border-radius:16px; margin-bottom:8px;">${escapeHtml(selectedInfo.category)}</span>
                <h4 style="font-size:17px; font-weight:800; color:#0F172A; margin-bottom:4px;">${escapeHtml(selectedInfo.title)}</h4>
                <div style="font-size:12px; font-weight:600; color:#005BAA; margin-bottom:8px;">${escapeHtml(selectedInfo.fullDate)}</div>
                <p style="font-size:13px; color:#475569; line-height:1.45;">${escapeHtml(selectedInfo.description)}</p>
                ${selectedInfo.hasFlyer ? `
                  <button class="btn-jump-flyer" style="margin-top:14px; background:linear-gradient(90deg,#005BAA,#0097D8); color:#fff; border:none; padding:10px 18px; border-radius:10px; font-size:12.5px; font-weight:700; cursor:pointer;">⚡ Create Event Flyer</button>
                ` : ''}
              </div>
            ` : matchingApiEvents.length === 0 ? `
              <div style="padding:26px 16px; text-align:center; background:#F8FAFC; border-radius:14px; color:#64748B; font-size:13px;">
                No mandatory milestone on ${selectedDay} Jan 2027. Select Jan 15, Jan 26, or Jan 31, or browse all scheduled events below.
              </div>
            ` : ''}

            ${matchingApiEvents.map(ev => `
              <div style="background:#F0FDF4; border:1px solid #BBF7D0; border-radius:14px; padding:14px; margin-top:8px;">
                <div style="font-size:11px; font-weight:800; color:#15803D;">${escapeHtml(ev.category)} • ${escapeHtml(ev.targetDate)}</div>
                <div style="font-size:15px; font-weight:800; color:#0F172A; margin:4px 0;">${escapeHtml(ev.title)}</div>
                <div style="font-size:12.5px; color:#475569;">${escapeHtml(ev.description)}</div>
              </div>
            `).join('')}
          </div>
        </div>

        <!-- Full Backend Calendar Events List -->
        <div class="card-premium">
          <h3 style="font-size:17px; font-weight:800; color:#0F172A; margin-bottom:14px;">All 2027 Compliance & National Events</h3>
          <div id="calendar-events-list" style="display:flex; flex-direction:column; gap:12px;">
            ${apiEvents.length === 0
              ? '<div style="padding:18px; color:#64748B; text-align:center;">Loading official 2027 calendar events...</div>'
              : apiEvents.map(ev => `
                <div style="background:#fff; border:1px solid #E2E8F0; border-radius:12px; padding:16px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
                  <div style="display:flex; gap:14px; align-items:center;">
                    <div style="background:${ev.mandatory ? '#fee2e2' : '#e0f2fe'}; color:${ev.mandatory ? '#b91c1c' : '#0369a1'}; border-radius:10px; padding:10px 14px; text-align:center; min-width:104px;">
                      <div style="font-size:10px; font-weight:800; text-transform:uppercase;">${escapeHtml(ev.category)}</div>
                      <div style="font-size:12.5px; font-weight:700; margin-top:3px;">${escapeHtml(ev.targetDate)}</div>
                    </div>
                    <div>
                      <div style="font-size:15px; font-weight:700; color:#0F172A;">${escapeHtml(ev.title)}</div>
                      <div style="font-size:12.5px; color:#64748B; margin-top:2px;">${escapeHtml(ev.description)}</div>
                    </div>
                  </div>
                  <button class="btn-jump-flyer" data-template="${escapeHtml(ev.templateId || '')}" style="background:#0097D8; color:#fff; border:none; padding:9px 16px; border-radius:10px; font-size:12px; font-weight:700; cursor:pointer;">⚡ Make Flyer</button>
                </div>
              `).join('')}
          </div>
        </div>
      </div>
    `;

    container.querySelectorAll('.cal-day-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedDay = Number(btn.getAttribute('data-day'));
        render();
      });
    });

    container.querySelectorAll('.btn-jump-flyer').forEach(btn => {
      btn.addEventListener('click', () => {
        if (onTriggerTemplate) onTriggerTemplate('flyers');
      });
    });
  }

  async function loadEvents() {
    try {
      const res = await fetch('/api/templates/calendar/events', {
        headers: { Authorization: `Bearer ${token}` }
      });
      const data = await res.json();
      if (data.success && Array.isArray(data.events)) {
        apiEvents = data.events;
      }
    } catch (_) {}
    render();
  }

  render();
  loadEvents();
}
