/* =====================================================================
   MediCare - single page frontend (vanilla JS, talks to the Spring REST API)
   ===================================================================== */
'use strict';

const state = { user: null, route: 'dashboard', departments: [], doctorFilter: null, apptTab: 'upcoming' };

/* ---------------------------- helpers ---------------------------- */
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

function esc(value) {
    return String(value ?? '').replace(/[&<>"']/g, c =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

/** yyyy-mm-dd in the browser's local timezone (toISOString would shift to UTC). */
function localISO(d = new Date()) {
    const p = n => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}
function parseDate(iso) { const [y, m, d] = iso.split('-').map(Number); return new Date(y, m - 1, d); }
function fmtDate(iso) { const d = parseDate(iso); return `${DAYS[d.getDay()]}, ${d.getDate()} ${MONTHS[d.getMonth()]} ${d.getFullYear()}`; }
function fmtTime(t) {
    if (!t) return '';
    let [h, m] = t.split(':').map(Number);
    const ap = h >= 12 ? 'PM' : 'AM';
    h = h % 12 || 12;
    return `${h}:${String(m).padStart(2, '0')} ${ap}`;
}
const hhmm = t => (t || '').slice(0, 5);
const money = v => '₹' + Number(v || 0).toLocaleString('en-IN');
const initials = name => (name || '?').replace(/^Dr\.?\s*/i, '').split(/\s+/).map(w => w[0]).slice(0, 2).join('').toUpperCase();
const apptDateTime = a => new Date(`${a.appointmentDate}T${hhmm(a.appointmentTime)}:00`);
const isUpcoming = a => apptDateTime(a) > new Date();
const isActive = a => a.status === 'BOOKED' || a.status === 'CONFIRMED';
const badge = s => `<span class="badge badge-${s}">${s.charAt(0) + s.slice(1).toLowerCase()}</span>`;

function toast(message, type = 'success') {
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    el.textContent = message;
    $('#toasts').appendChild(el);
    setTimeout(() => el.remove(), 3800);
}

function emptyState(icon, text) {
    return `<div class="empty"><div class="big">${icon}</div>${esc(text)}</div>`;
}

/* ---------------------------- API client ---------------------------- */
class ApiError extends Error {
    constructor(status, message) { super(message); this.status = status; }
}

async function api(method, url, body) {
    const opts = { method, headers: { Accept: 'application/json' }, credentials: 'same-origin' };
    if (body !== undefined) {
        opts.headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(body);
    }
    const res = await fetch(url, opts);
    if (res.status === 204) return null;
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
        if (res.status === 401 && state.user && !url.includes('/auth/')) {
            state.user = null;
            showAuth();
            toast('Your session expired. Please sign in again.', 'error');
        }
        throw new ApiError(res.status, data?.message || `Request failed (${res.status})`);
    }
    return data;
}

/** Runs an async action, showing any error as a toast; disables the button while running. */
async function run(btn, fn) {
    if (btn) btn.disabled = true;
    try { return await fn(); }
    catch (e) { toast(e.message, 'error'); }
    finally { if (btn) btn.disabled = false; }
}

/* ---------------------------- modal ---------------------------- */
function openModal(title, html) {
    $('#modal-title').textContent = title;
    $('#modal-body').innerHTML = html;
    $('#modal').classList.remove('hidden');
    return $('#modal-body');
}
function closeModal() { $('#modal').classList.add('hidden'); $('#modal-body').innerHTML = ''; }
$('#modal-close').addEventListener('click', closeModal);
$('#modal').addEventListener('click', e => { if (e.target.id === 'modal') closeModal(); });
document.addEventListener('keydown', e => { if (e.key === 'Escape') closeModal(); });

/* ---------------------------- auth ---------------------------- */
const DEMO = {
    patient: ['patient@medicare.com', 'patient123'],
    doctor: ['priya.sharma@medicare.com', 'doctor123'],
    admin: ['admin@medicare.com', 'admin123'],
};

$$('.tab').forEach(tab => tab.addEventListener('click', () => {
    $$('.tab').forEach(t => t.classList.toggle('active', t === tab));
    $('#login-form').classList.toggle('hidden', tab.dataset.tab !== 'login');
    $('#register-form').classList.toggle('hidden', tab.dataset.tab !== 'register');
}));

$$('[data-demo]').forEach(b => b.addEventListener('click', () => {
    const [email, password] = DEMO[b.dataset.demo];
    const f = $('#login-form');
    f.email.value = email;
    f.password.value = password;
    f.requestSubmit();
}));

$('#login-form').addEventListener('submit', e => {
    e.preventDefault();
    const f = e.target;
    run(f.querySelector('button[type=submit]'), async () => {
        state.user = await api('POST', '/api/auth/login', { email: f.email.value, password: f.password.value });
        f.reset();
        toast(`Welcome, ${state.user.fullName.split(' ')[0]}!`);
        showApp();
    });
});

$('#register-form').addEventListener('submit', e => {
    e.preventDefault();
    const f = e.target;
    run(f.querySelector('button[type=submit]'), async () => {
        const body = {
            fullName: f.fullName.value, email: f.email.value, password: f.password.value,
            phone: f.phone.value.trim() || null,
        };
        await api('POST', '/api/auth/register', body);
        state.user = await api('POST', '/api/auth/login', { email: body.email, password: body.password });
        f.reset();
        toast('Account created. You are now signed in.');
        showApp();
    });
});

$('#logout-btn').addEventListener('click', async () => {
    try { await api('POST', '/api/auth/logout'); } catch (_) { /* ignore */ }
    state.user = null;
    showAuth();
});

$('#menu-btn').addEventListener('click', () => $('.sidebar').classList.toggle('open'));

function showAuth() {
    $('#app-screen').classList.add('hidden');
    $('#auth-screen').classList.remove('hidden');
    closeModal();
}

/* ---------------------------- navigation ---------------------------- */
const NAV = {
    PATIENT: [
        ['dashboard', '🏠', 'Dashboard'],
        ['doctors', '🩺', 'Find a Doctor'],
        ['appointments', '📅', 'My Appointments'],
    ],
    DOCTOR: [
        ['dashboard', '🏠', 'Dashboard'],
        ['appointments', '📅', 'My Schedule'],
    ],
    ADMIN: [
        ['dashboard', '📊', 'Dashboard'],
        ['appointments', '📅', 'Appointments'],
        ['doctors', '🩺', 'Doctors'],
        ['departments', '🏥', 'Departments'],
    ],
};

function showApp() {
    $('#auth-screen').classList.add('hidden');
    $('#app-screen').classList.remove('hidden');
    $('#me-name').textContent = state.user.fullName;
    $('#me-role').textContent = state.user.role.toLowerCase();
    $('#me-avatar').textContent = initials(state.user.fullName);
    $('#nav').innerHTML = NAV[state.user.role].map(([key, ico, label]) =>
        `<button class="nav-item" data-route="${key}"><span class="ico">${ico}</span>${label}</button>`).join('');
    $$('#nav .nav-item').forEach(b => b.addEventListener('click', () => navigate(b.dataset.route)));
    navigate('dashboard');
}

function setHeader(title, sub = '') {
    $('#page-title').textContent = title;
    $('#page-sub').textContent = sub;
}

async function navigate(route) {
    state.route = route;
    $$('#nav .nav-item').forEach(b => b.classList.toggle('active', b.dataset.route === route));
    $('.sidebar').classList.remove('open');
    const view = $('#view');
    view.innerHTML = '<div class="loading">Loading…</div>';
    const routes = VIEWS[state.user.role];
    try {
        await routes[route](view);
    } catch (e) {
        if (e.status !== 401) view.innerHTML = `<div class="card">${emptyState('⚠️', e.message)}</div>`;
    }
}

const refresh = () => navigate(state.route);

/* =====================================================================
   PATIENT
   ===================================================================== */
async function patientDashboard(view) {
    setHeader(`Hello, ${state.user.fullName.split(' ')[0]} 👋`, 'Here is an overview of your health appointments.');
    const appts = await api('GET', '/api/appointments/my');
    const upcoming = appts.filter(a => isActive(a) && isUpcoming(a))
        .sort((a, b) => apptDateTime(a) - apptDateTime(b));
    const completed = appts.filter(a => a.status === 'COMPLETED').length;

    view.innerHTML = `
      <div class="card welcome">
        <div><h2>Need to see a doctor?</h2><p>Pick a specialist and book an open slot in under a minute.</p></div>
        <button class="btn" id="go-book">Book an appointment →</button>
      </div>
      <div class="stats">
        ${stat('Upcoming visits', upcoming.length)}
        ${stat('Completed visits', completed, 'blue')}
        ${stat('Total bookings', appts.length, 'violet')}
      </div>
      <div class="card">
        <div class="card-head"><h3>Upcoming appointments</h3>
          <button class="btn btn-ghost btn-sm" id="see-all">View all</button></div>
        <div class="appt-list">${upcoming.length
            ? upcoming.slice(0, 4).map(patientApptRow).join('')
            : emptyState('📭', 'No upcoming appointments. Book one from "Find a Doctor".')}</div>
      </div>`;
    $('#go-book').onclick = () => navigate('doctors');
    $('#see-all').onclick = () => navigate('appointments');
    bindCancelButtons(view);
}

function stat(label, value, color = '') {
    return `<div class="stat ${color}"><div class="label">${esc(label)}</div><div class="value">${esc(value)}</div></div>`;
}

function patientApptRow(a) {
    const d = parseDate(a.appointmentDate);
    const canCancel = isActive(a) && isUpcoming(a);
    return `
      <div class="appt">
        <div class="appt-date"><div class="d">${d.getDate()}</div><div class="m">${MONTHS[d.getMonth()]}</div></div>
        <div class="appt-body">
          <div class="title">${esc(a.doctorName)} · <span class="muted">${esc(a.departmentName)}</span></div>
          <div class="sub">${fmtDate(a.appointmentDate)} at ${fmtTime(a.appointmentTime)} · ${esc(a.reason)}</div>
          ${a.doctorNotes ? `<div class="notes"><b>Doctor's notes:</b> ${esc(a.doctorNotes)}</div>` : ''}
        </div>
        <div class="actions">
          ${badge(a.status)}
          ${canCancel ? `<button class="btn btn-danger btn-sm" data-cancel="${a.id}">Cancel</button>` : ''}
        </div>
      </div>`;
}

function bindCancelButtons(root) {
    $$('[data-cancel]', root).forEach(b => b.addEventListener('click', () => {
        if (!confirm('Cancel this appointment?')) return;
        run(b, async () => {
            await api('PATCH', `/api/appointments/${b.dataset.cancel}/cancel`);
            toast('Appointment cancelled');
            refresh();
        });
    }));
}

async function patientDoctors(view) {
    setHeader('Find a Doctor', 'Browse our specialists and book an available slot.');
    const [departments, doctors] = await Promise.all([
        api('GET', '/api/departments'),
        api('GET', '/api/doctors' + (state.doctorFilter ? `?departmentId=${state.doctorFilter}` : '')),
    ]);
    view.innerHTML = `
      <div class="filters">
        <button class="filter-pill ${!state.doctorFilter ? 'active' : ''}" data-dept="">All departments</button>
        ${departments.map(d => `<button class="filter-pill ${state.doctorFilter == d.id ? 'active' : ''}" data-dept="${d.id}">${esc(d.name)}</button>`).join('')}
      </div>
      <div class="doctor-grid">
        ${doctors.length ? doctors.map(doctorCard).join('') : `<div class="card">${emptyState('🩺', 'No doctors in this department yet.')}</div>`}
      </div>`;
    $$('[data-dept]', view).forEach(b => b.addEventListener('click', () => {
        state.doctorFilter = b.dataset.dept || null;
        refresh();
    }));
    $$('[data-book]', view).forEach(b => b.addEventListener('click', () =>
        bookingModal(doctors.find(d => d.id == b.dataset.book))));
}

function doctorCard(d) {
    return `
      <div class="doctor-card">
        <div class="doctor-top">
          <div class="avatar">${initials(d.fullName)}</div>
          <div><div class="doctor-name">${esc(d.fullName)}</div><div class="doctor-spec">${esc(d.specialization)}</div></div>
        </div>
        <div class="doctor-meta">
          <span class="tag">🏥 ${esc(d.departmentName)}</span>
          <span class="tag">⭐ ${d.experienceYears} yrs</span>
          <span class="tag">💳 ${money(d.consultationFee)}</span>
          <span class="tag">🕘 ${fmtTime(d.availableFrom)} – ${fmtTime(d.availableTo)}</span>
        </div>
        <div class="doctor-bio">${esc(d.bio || '')}</div>
        <button class="btn btn-primary" data-book="${d.id}">Book appointment</button>
      </div>`;
}

function bookingModal(doctor) {
    const today = localISO();
    const max = new Date(); max.setDate(max.getDate() + 60);
    const body = openModal(`Book with ${doctor.fullName}`, `
      <form class="form" id="book-form">
        <div class="summary">
          <div><b>${esc(doctor.specialization)}</b> · ${esc(doctor.departmentName)}</div>
          <div class="muted">Consultation fee ${money(doctor.consultationFee)} · ${doctor.slotMinutes}-minute slots · OPD closed on Sundays</div>
        </div>
        <label>Date<input type="date" name="date" min="${today}" max="${localISO(max)}" value="${today}" required></label>
        <div><div style="font-weight:600;font-size:13px;margin-bottom:8px">Available slots</div>
          <div id="slot-box" class="slots"></div></div>
        <label>Reason for visit<textarea name="reason" maxlength="500" required placeholder="Briefly describe your symptoms or purpose of visit"></textarea></label>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" id="book-cancel">Cancel</button>
          <button type="submit" class="btn btn-primary" id="book-submit" disabled>Confirm booking</button>
        </div>
      </form>`);

    let selected = null;
    const form = $('#book-form', body);
    const box = $('#slot-box', body);

    async function loadSlots() {
        selected = null;
        $('#book-submit', body).disabled = true;
        box.innerHTML = '<span class="muted">Loading slots…</span>';
        try {
            const slots = await api('GET', `/api/doctors/${doctor.id}/slots?date=${form.date.value}`);
            box.innerHTML = slots.length
                ? slots.map(s => `<button type="button" class="slot" data-slot="${hhmm(s)}">${fmtTime(s)}</button>`).join('')
                : '<span class="muted" style="grid-column:1/-1">No free slots on this day. Try another date.</span>';
            $$('.slot', box).forEach(s => s.addEventListener('click', () => {
                $$('.slot', box).forEach(x => x.classList.remove('selected'));
                s.classList.add('selected');
                selected = s.dataset.slot;
                $('#book-submit', body).disabled = false;
            }));
        } catch (e) { box.innerHTML = `<span class="muted">${esc(e.message)}</span>`; }
    }

    form.date.addEventListener('change', () => form.date.value && loadSlots());
    $('#book-cancel', body).onclick = closeModal;
    form.addEventListener('submit', e => {
        e.preventDefault();
        if (!selected) return toast('Please choose a time slot', 'error');
        run($('#book-submit', body), async () => {
            const a = await api('POST', '/api/appointments', {
                doctorId: doctor.id, appointmentDate: form.date.value,
                appointmentTime: selected, reason: form.reason.value,
            });
            closeModal();
            toast(`Booked for ${fmtDate(a.appointmentDate)} at ${fmtTime(a.appointmentTime)}`);
            navigate('appointments');
        }).then(() => { if (!$('#modal').classList.contains('hidden')) loadSlots(); });
    });
    loadSlots();
}

async function patientAppointments(view) {
    setHeader('My Appointments', 'Track, review and cancel your bookings.');
    const appts = await api('GET', '/api/appointments/my');
    const groups = {
        upcoming: appts.filter(a => isActive(a) && isUpcoming(a)).sort((a, b) => apptDateTime(a) - apptDateTime(b)),
        past: appts.filter(a => !(isActive(a) && isUpcoming(a))),
        all: appts,
    };
    const list = groups[state.apptTab];
    view.innerHTML = `
      <div class="card">
        <div class="card-head">
          <div class="filters">
            ${['upcoming', 'past', 'all'].map(t => `<button class="filter-pill ${state.apptTab === t ? 'active' : ''}" data-tab="${t}">${t[0].toUpperCase() + t.slice(1)} (${groups[t].length})</button>`).join('')}
          </div>
          <button class="btn btn-primary btn-sm" id="new-appt">+ New appointment</button>
        </div>
        <div class="appt-list">${list.length ? list.map(patientApptRow).join('') : emptyState('📭', 'Nothing here yet.')}</div>
      </div>`;
    $$('[data-tab]', view).forEach(b => b.addEventListener('click', () => { state.apptTab = b.dataset.tab; refresh(); }));
    $('#new-appt').onclick = () => navigate('doctors');
    bindCancelButtons(view);
}

/* =====================================================================
   DOCTOR
   ===================================================================== */
async function doctorDashboard(view) {
    setHeader(`Good day, ${state.user.fullName}`, fmtDate(localISO()));
    const appts = await api('GET', '/api/appointments/my');
    const today = localISO();
    const todays = appts.filter(a => a.appointmentDate === today && a.status !== 'CANCELLED')
        .sort((a, b) => apptDateTime(a) - apptDateTime(b));
    const upcoming = appts.filter(a => isActive(a) && isUpcoming(a));
    const pending = appts.filter(a => a.status === 'BOOKED' && isUpcoming(a));

    view.innerHTML = `
      <div class="stats">
        ${stat("Today's patients", todays.length)}
        ${stat('Upcoming', upcoming.length, 'blue')}
        ${stat('Awaiting confirmation', pending.length, 'amber')}
        ${stat('Completed (all time)', appts.filter(a => a.status === 'COMPLETED').length, 'violet')}
      </div>
      <div class="card">
        <div class="card-head"><h3>Today's schedule</h3></div>
        ${todays.length ? apptTable(todays, 'doctor') : emptyState('☕', 'No appointments scheduled for today.')}
      </div>
      <div class="card">
        <div class="card-head"><h3>Awaiting your confirmation</h3>
          <button class="btn btn-ghost btn-sm" id="see-sched">Full schedule</button></div>
        ${pending.length ? apptTable(pending.sort((a, b) => apptDateTime(a) - apptDateTime(b)), 'doctor') : emptyState('✅', 'All caught up!')}
      </div>`;
    $('#see-sched').onclick = () => navigate('appointments');
    bindApptActions(view);
}

async function doctorAppointments(view) {
    setHeader('My Schedule', 'Confirm, complete and annotate patient visits.');
    const appts = await api('GET', '/api/appointments/my');
    renderFilterableTable(view, appts, 'doctor');
}

/* =====================================================================
   SHARED appointment table (doctor + admin)
   ===================================================================== */
function apptTable(list, mode) {
    return `<div class="table-wrap"><table>
      <thead><tr>
        <th>Date &amp; time</th><th>Patient</th>${mode === 'admin' ? '<th>Doctor</th>' : ''}
        <th>Reason</th><th>Status</th><th>Actions</th>
      </tr></thead>
      <tbody>${list.map(a => `
        <tr>
          <td><b>${fmtDate(a.appointmentDate)}</b><div class="sub">${fmtTime(a.appointmentTime)}</div></td>
          <td>${esc(a.patientName)}<div class="sub">${esc(a.patientPhone || a.patientEmail)}</div></td>
          ${mode === 'admin' ? `<td>${esc(a.doctorName)}<div class="sub">${esc(a.departmentName)}</div></td>` : ''}
          <td style="max-width:260px">${esc(a.reason)}${a.doctorNotes ? `<div class="sub">📝 ${esc(a.doctorNotes)}</div>` : ''}</td>
          <td>${badge(a.status)}</td>
          <td><div class="actions">
            ${a.status === 'BOOKED' ? `<button class="btn btn-ghost btn-sm" data-confirm="${a.id}">Confirm</button>` : ''}
            ${isActive(a) ? `<button class="btn btn-success btn-sm" data-complete="${a.id}">Complete</button>` : ''}
            ${isActive(a) ? `<button class="btn btn-danger btn-sm" data-dcancel="${a.id}">Cancel</button>` : ''}
            ${!isActive(a) ? '<span class="muted">—</span>' : ''}
          </div></td>
        </tr>`).join('')}
      </tbody></table></div>`;
}

function bindApptActions(root) {
    const setStatus = (btn, id, status, notes) => run(btn, async () => {
        await api('PATCH', `/api/appointments/${id}/status`, { status, notes });
        toast(`Appointment ${status.toLowerCase()}`);
        closeModal();
        refresh();
    });
    $$('[data-confirm]', root).forEach(b => b.addEventListener('click', () => setStatus(b, b.dataset.confirm, 'CONFIRMED')));
    $$('[data-dcancel]', root).forEach(b => b.addEventListener('click', () => {
        if (confirm('Cancel this appointment?')) setStatus(b, b.dataset.dcancel, 'CANCELLED');
    }));
    $$('[data-complete]', root).forEach(b => b.addEventListener('click', () => {
        const body = openModal('Complete appointment', `
          <form class="form" id="complete-form">
            <label>Consultation notes / prescription
              <textarea name="notes" maxlength="1000" placeholder="Diagnosis, advice, medicines, follow-up…"></textarea></label>
            <div class="modal-actions">
              <button type="button" class="btn btn-ghost" id="cf-cancel">Back</button>
              <button class="btn btn-success" type="submit">Mark as completed</button>
            </div>
          </form>`);
        $('#cf-cancel', body).onclick = closeModal;
        $('#complete-form', body).addEventListener('submit', e => {
            e.preventDefault();
            setStatus(e.submitter, b.dataset.complete, 'COMPLETED', e.target.notes.value);
        });
    }));
}

function renderFilterableTable(view, appts, mode, extraFilters = '') {
    view.innerHTML = `
      <div class="card">
        <div class="card-head">
          <div class="filters">
            <select id="f-status">
              <option value="">All statuses</option>
              ${['BOOKED', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].map(s => `<option>${s}</option>`).join('')}
            </select>
            <input type="date" id="f-date">
            ${extraFilters}
            <button class="btn btn-ghost btn-sm" id="f-clear">Clear</button>
          </div>
          <span class="muted" id="f-count"></span>
        </div>
        <div id="table-box"></div>
      </div>`;
    const draw = () => {
        const s = $('#f-status').value, d = $('#f-date').value, doc = $('#f-doctor')?.value;
        const list = appts.filter(a => (!s || a.status === s) && (!d || a.appointmentDate === d)
            && (!doc || String(a.doctorId) === doc));
        $('#f-count').textContent = `${list.length} appointment${list.length === 1 ? '' : 's'}`;
        $('#table-box').innerHTML = list.length ? apptTable(list, mode) : emptyState('🔍', 'No appointments match these filters.');
        bindApptActions($('#table-box'));
    };
    ['#f-status', '#f-date', '#f-doctor'].forEach(sel => $(sel)?.addEventListener('change', draw));
    $('#f-clear').onclick = () => { $$('select, input', view).forEach(i => i.value = ''); draw(); };
    draw();
}

/* =====================================================================
   ADMIN
   ===================================================================== */
async function adminDashboard(view) {
    setHeader('Hospital Overview', fmtDate(localISO()));
    const [s, recent] = await Promise.all([api('GET', '/api/admin/stats'), api('GET', '/api/admin/appointments')]);
    const maxStatus = Math.max(1, ...Object.values(s.appointmentsByStatus));
    const maxDept = Math.max(1, ...Object.values(s.appointmentsByDepartment));
    const bars = (obj, max) => Object.entries(obj).map(([k, v]) => `
        <div class="bar-row"><span>${esc(k.charAt(0) + k.slice(1).toLowerCase())}</span>
          <div class="bar-track"><div class="bar-fill" style="width:${(v / max) * 100}%"></div></div><b>${v}</b></div>`).join('');

    view.innerHTML = `
      <div class="stats">
        ${stat('Registered patients', s.totalPatients)}
        ${stat('Active doctors', s.totalDoctors, 'blue')}
        ${stat('Departments', s.totalDepartments, 'violet')}
        ${stat('Total appointments', s.totalAppointments, 'amber')}
        ${stat("Today's appointments", s.todayAppointments)}
      </div>
      <div class="grid-2">
        <div class="card"><div class="card-head"><h3>Appointments by status</h3></div>
          <div class="bars">${bars(s.appointmentsByStatus, maxStatus)}</div></div>
        <div class="card"><div class="card-head"><h3>Appointments by department</h3></div>
          <div class="bars">${Object.keys(s.appointmentsByDepartment).length ? bars(s.appointmentsByDepartment, maxDept) : emptyState('📊', 'No data yet')}</div></div>
      </div>
      <div class="card">
        <div class="card-head"><h3>Latest appointments</h3>
          <button class="btn btn-ghost btn-sm" id="all-appts">Manage all</button></div>
        ${recent.length ? apptTable(recent.slice(0, 6), 'admin') : emptyState('📭', 'No appointments yet.')}
      </div>`;
    $('#all-appts').onclick = () => navigate('appointments');
    bindApptActions(view);
}

async function adminAppointments(view) {
    setHeader('All Appointments', 'Search and manage every booking in the hospital.');
    const [appts, doctors] = await Promise.all([api('GET', '/api/admin/appointments'), api('GET', '/api/admin/doctors')]);
    const doctorSelect = `<select id="f-doctor"><option value="">All doctors</option>
        ${doctors.map(d => `<option value="${d.id}">${esc(d.fullName)}</option>`).join('')}</select>`;
    renderFilterableTable(view, appts, 'admin', doctorSelect);
}

async function adminDoctors(view) {
    setHeader('Doctors', 'Add specialists, edit schedules and manage availability.');
    const [doctors, departments] = await Promise.all([api('GET', '/api/admin/doctors'), api('GET', '/api/departments')]);
    state.departments = departments;
    view.innerHTML = `
      <div class="card">
        <div class="card-head"><h3>${doctors.length} doctors</h3>
          <button class="btn btn-primary btn-sm" id="add-doc" ${departments.length ? '' : 'disabled title="Create a department first"'}>+ Add doctor</button></div>
        <div class="table-wrap"><table>
          <thead><tr><th>Doctor</th><th>Department</th><th>Hours</th><th>Fee</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>${doctors.map(d => `
            <tr>
              <td><b>${esc(d.fullName)}</b><div class="sub">${esc(d.specialization)} · ${d.experienceYears} yrs · ${esc(d.email)}</div></td>
              <td>${esc(d.departmentName)}</td>
              <td>${fmtTime(d.availableFrom)} – ${fmtTime(d.availableTo)}<div class="sub">${d.slotMinutes}-min slots</div></td>
              <td>${money(d.consultationFee)}</td>
              <td><span class="badge ${d.active ? 'badge-on' : 'badge-off'}">${d.active ? 'Active' : 'Inactive'}</span></td>
              <td><div class="actions">
                <button class="btn btn-ghost btn-sm" data-edit="${d.id}">Edit</button>
                <button class="btn ${d.active ? 'btn-danger' : 'btn-success'} btn-sm" data-toggle="${d.id}">${d.active ? 'Deactivate' : 'Activate'}</button>
              </div></td>
            </tr>`).join('')}</tbody>
        </table></div>
      </div>`;
    $('#add-doc').onclick = () => doctorForm();
    $$('[data-edit]', view).forEach(b => b.addEventListener('click', () => doctorForm(doctors.find(d => d.id == b.dataset.edit))));
    $$('[data-toggle]', view).forEach(b => b.addEventListener('click', () => run(b, async () => {
        const d = await api('PATCH', `/api/doctors/${b.dataset.toggle}/toggle-active`);
        toast(`${d.fullName} is now ${d.active ? 'active' : 'inactive'}`);
        refresh();
    })));
}

function doctorForm(doc) {
    const editing = !!doc;
    const v = doc || { availableFrom: '09:00', availableTo: '17:00', slotMinutes: 30, experienceYears: 1, consultationFee: 500 };
    const body = openModal(editing ? `Edit ${doc.fullName}` : 'Add a new doctor', `
      <form class="form" id="doc-form">
        <div class="grid-2">
          <label>Full name<input name="fullName" required value="${esc(v.fullName)}" placeholder="Dr. Full Name"></label>
          <label>Email (login)<input type="email" name="email" required value="${esc(v.email)}"></label>
        </div>
        <div class="grid-2">
          <label>${editing ? 'New password <span class="muted">(leave blank to keep)</span>' : 'Password'}
            <input type="password" name="password" minlength="6" ${editing ? '' : 'required'}></label>
          <label>Phone<input name="phone" value="${esc(v.phone)}"></label>
        </div>
        <div class="grid-2">
          <label>Department<select name="departmentId" required>
            ${state.departments.map(d => `<option value="${d.id}" ${d.id === v.departmentId ? 'selected' : ''}>${esc(d.name)}</option>`).join('')}
          </select></label>
          <label>Specialization<input name="specialization" required value="${esc(v.specialization)}"></label>
        </div>
        <div class="grid-3">
          <label>Experience (yrs)<input type="number" name="experienceYears" min="0" max="60" required value="${v.experienceYears}"></label>
          <label>Fee (₹)<input type="number" name="consultationFee" min="0" step="50" required value="${v.consultationFee}"></label>
          <label>Slot (min)<select name="slotMinutes">
            ${[10, 15, 20, 30, 45, 60].map(m => `<option ${m === v.slotMinutes ? 'selected' : ''}>${m}</option>`).join('')}
          </select></label>
        </div>
        <div class="grid-2">
          <label>Available from<input type="time" name="availableFrom" required value="${hhmm(v.availableFrom)}"></label>
          <label>Available to<input type="time" name="availableTo" required value="${hhmm(v.availableTo)}"></label>
        </div>
        <label>Short bio<textarea name="bio" maxlength="500">${esc(v.bio)}</textarea></label>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" id="df-cancel">Cancel</button>
          <button class="btn btn-primary" type="submit">${editing ? 'Save changes' : 'Create doctor'}</button>
        </div>
      </form>`);
    $('#df-cancel', body).onclick = closeModal;
    $('#doc-form', body).addEventListener('submit', e => {
        e.preventDefault();
        const f = e.target;
        const payload = {
            fullName: f.fullName.value, email: f.email.value, password: f.password.value || null,
            phone: f.phone.value.trim() || null, departmentId: Number(f.departmentId.value),
            specialization: f.specialization.value, experienceYears: Number(f.experienceYears.value),
            consultationFee: Number(f.consultationFee.value), slotMinutes: Number(f.slotMinutes.value),
            availableFrom: f.availableFrom.value, availableTo: f.availableTo.value, bio: f.bio.value,
        };
        run(e.submitter, async () => {
            await api(editing ? 'PUT' : 'POST', editing ? `/api/doctors/${doc.id}` : '/api/doctors', payload);
            closeModal();
            toast(editing ? 'Doctor updated' : 'Doctor added');
            refresh();
        });
    });
}

async function adminDepartments(view) {
    setHeader('Departments', 'Organise the hospital into specialities.');
    const departments = await api('GET', '/api/departments');
    view.innerHTML = `
      <div class="card">
        <div class="card-head"><h3>${departments.length} departments</h3>
          <button class="btn btn-primary btn-sm" id="add-dept">+ Add department</button></div>
        <div class="doctor-grid">
          ${departments.map(d => `
            <div class="dept-card">
              <div class="card-head" style="margin-bottom:8px"><h3>${esc(d.name)}</h3><span class="tag">${d.doctorCount} doctor${d.doctorCount === 1 ? '' : 's'}</span></div>
              <p class="muted" style="font-size:14px;line-height:1.5;margin:0 0 14px">${esc(d.description || 'No description')}</p>
              <div class="actions">
                <button class="btn btn-ghost btn-sm" data-edit="${d.id}">Edit</button>
                <button class="btn btn-danger btn-sm" data-del="${d.id}">Delete</button>
              </div>
            </div>`).join('') || emptyState('🏥', 'No departments yet.')}
        </div>
      </div>`;
    $('#add-dept').onclick = () => deptForm();
    $$('[data-edit]', view).forEach(b => b.addEventListener('click', () => deptForm(departments.find(d => d.id == b.dataset.edit))));
    $$('[data-del]', view).forEach(b => b.addEventListener('click', () => {
        if (!confirm('Delete this department?')) return;
        run(b, async () => {
            await api('DELETE', `/api/departments/${b.dataset.del}`);
            toast('Department deleted');
            refresh();
        });
    }));
}

function deptForm(dept) {
    const body = openModal(dept ? 'Edit department' : 'New department', `
      <form class="form" id="dept-form">
        <label>Name<input name="name" required maxlength="80" value="${esc(dept?.name)}"></label>
        <label>Description<textarea name="description" maxlength="500">${esc(dept?.description)}</textarea></label>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" id="dp-cancel">Cancel</button>
          <button class="btn btn-primary" type="submit">${dept ? 'Save' : 'Create'}</button>
        </div>
      </form>`);
    $('#dp-cancel', body).onclick = closeModal;
    $('#dept-form', body).addEventListener('submit', e => {
        e.preventDefault();
        const els = e.target.elements;
        const payload = { name: els.namedItem("name").value, description: els.namedItem("description").value };
        run(e.submitter, async () => {
            await api(dept ? 'PUT' : 'POST', dept ? `/api/departments/${dept.id}` : '/api/departments', payload);
            closeModal();
            toast(dept ? 'Department updated' : 'Department created');
            refresh();
        });
    });
}

/* ---------------------------- routing table ---------------------------- */
const VIEWS = {
    PATIENT: { dashboard: patientDashboard, doctors: patientDoctors, appointments: patientAppointments },
    DOCTOR: { dashboard: doctorDashboard, appointments: doctorAppointments },
    ADMIN: { dashboard: adminDashboard, appointments: adminAppointments, doctors: adminDoctors, departments: adminDepartments },
};

/* ---------------------------- bootstrap ---------------------------- */
(async function init() {
    try {
        state.user = await api('GET', '/api/auth/me');
        showApp();
    } catch (_) {
        showAuth();
    }
})();
