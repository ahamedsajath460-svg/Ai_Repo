(function () {
'use strict';
const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
const N = window.Native, ICON = 'https://appassets.androidplatform.net/icon/';
const J = s => { try { return JSON.parse(s); } catch (e) { return null; } };
let st = {}, expr = '', done = false, top = '', unlocked = false, all = [], longFired = false, tt, lp;
const isOp = c => '+−×÷'.includes(c);

function el(t, c, x) { const e = document.createElement(t); if (c) e.className = c; if (x != null) e.textContent = x; return e; }
function icon(p) { const i = el('img'); i.src = ICON + encodeURIComponent(p); i.alt = ''; return i; }
function toast(m) { const t = $('#toast'); t.textContent = m; t.classList.remove('hidden'); clearTimeout(tt); tt = setTimeout(() => t.classList.add('hidden'), 2200); }
function show(id) { $$('.view').forEach(v => v.classList.toggle('hidden', v.id !== id)); }

/* ---------- calculator ---------- */
function evaluate(s) {
  let i = 0;
  function num() {
    const m = /^[0-9]*\.?[0-9]*/.exec(s.slice(i))[0];
    if (!m || m === '.') throw 0;
    i += m.length; let v = parseFloat(m);
    while (s[i] === '%') { v /= 100; i++; }
    return v;
  }
  function un() { if (s[i] === '−') { i++; return -un(); } return num(); }
  function term() { let v = un(); while (s[i] === '×' || s[i] === '÷') { const o = s[i++], r = un(); v = o === '×' ? v * r : v / r; } return v; }
  function ex() { let v = term(); while (s[i] === '+' || s[i] === '−') { const o = s[i++], r = term(); v = o === '+' ? v + r : v - r; } return v; }
  const v = ex(); if (i !== s.length) throw 0; return v;
}
function fmt(v) {
  if (!isFinite(v) || Math.abs(v) >= 1e15) return 'Error';
  let r = String(parseFloat(v.toPrecision(12)));
  if (r.includes('e')) r = v.toFixed(12).replace(/0+$/, '').replace(/\.$/, '');
  return r.replace('-', '−');
}
function curNum() { const m = expr.match(/[0-9.]*%*$/); return m ? m[0] : ''; }
function render() {
  const m = $('#main'); m.textContent = expr || '0';
  m.className = expr.length > 14 ? 's' : expr.length > 8 ? 'm' : '';
  $('#hist-line').textContent = done ? top : '';
  let p = '';
  if (!done && /[+−×÷]/.test(expr.slice(1))) {
    try { p = fmt(evaluate(expr.replace(/[+−×÷]+$/, ''))); if (p === 'Error') p = ''; } catch (e) { }
  }
  $('#prev').textContent = p;
}
function equals() {
  if (!expr) return;
  if (/^\d{4,8}$/.test(expr)) {
    const r = J(N.verify(expr));
    if (r && r.ok) { expr = ''; done = false; openVault(); return; }
  }
  const s = expr.replace(/[+−×÷]+$/, ''); if (!s) return;
  let res; try { res = fmt(evaluate(s)); } catch (e) { res = 'Error'; }
  top = s + ' ='; done = true;
  if (res !== 'Error') N.addHistory(s, res);
  expr = res;
}
function press(k) {
  if (expr === 'Error') { expr = ''; done = false; }
  if (k === 'C') { expr = ''; done = false; }
  else if (k === 'B') { if (done) { expr = ''; done = false; } else expr = expr.slice(0, -1); }
  else if (k === '=') equals();
  else if (k === '.') {
    if (done) { expr = ''; done = false; }
    const c = curNum();
    if (!c.includes('.') && !c.endsWith('%') && expr.length < 24) expr += c === '' ? '0.' : '.';
  }
  else if (k === '%') { done = false; if (/[0-9]$/.test(expr)) expr += '%'; }
  else if (isOp(k)) {
    done = false;
    if (!expr) { if (k === '−') expr = '−'; }
    else if (isOp(expr.slice(-1))) { if (expr.length > 1) expr = expr.slice(0, -1) + k; }
    else expr += k;
  }
  else {
    if (done) { expr = ''; done = false; }
    if (expr.length < 24 && !expr.endsWith('%')) { if (curNum() === '0') expr = expr.slice(0, -1); expr += k; }
  }
  render();
}

/* ---------- history ---------- */
function openHistory() {
  const l = $('#hlist'); l.replaceChildren();
  (J(N.getHistory()) || []).forEach(h => {
    const b = el('button', 'hrow'); b.append(el('small', '', h.e + ' ='), el('b', '', h.r));
    b.onclick = () => { expr = h.r; done = false; $('#history').classList.add('hidden'); render(); };
    l.append(b);
  });
  if (!l.children.length) l.append(el('p', 'note', 'No calculations yet.'));
  $('#history').classList.remove('hidden');
}

/* ---------- vault ---------- */
function openVault() { unlocked = true; all = []; show('vault'); tab('private'); }
function closeVault() {
  unlocked = false; N.lockSession();
  $$('.sheet').forEach(s => s.classList.add('hidden'));
  show('calc'); expr = ''; done = false; render();
}
function load() { all = J(N.listApps()) || []; }
function stats() {
  $('#nInst').textContent = all.length;
  const n = all.filter(a => a.h).length; $$('.nsel').forEach(e => e.textContent = n);
}
function tab(n) {
  ['private', 'manage', 'settings'].forEach(t => {
    $('#tab-' + t).classList.toggle('hidden', t !== n); $('#nav-' + t).classList.toggle('on', t === n);
  });
  $('#vtitle').textContent = { private: 'Private', manage: 'Manage apps', settings: 'Settings' }[n];
  if (n !== 'settings' && !all.length) load();
  if (n === 'private') renderPrivate();
  if (n === 'manage') renderManage();
  if (n === 'settings') renderSettings();
}
function renderPrivate() {
  stats();
  const q = $('#psearch').value.trim().toLowerCase(), g = $('#pgrid'); g.replaceChildren();
  $('#pempty').classList.toggle('hidden', all.some(a => a.h));
  all.filter(a => a.h && a.n.toLowerCase().includes(q)).forEach(a => {
    const b = el('button', 'app'); b.append(icon(a.p), el('span', '', a.n));
    b.onclick = () => { if (!N.launch(a.p)) toast('This app could not be opened'); };
    g.append(b);
  });
}
function renderManage() {
  stats();
  const q = $('#msearch').value.trim().toLowerCase(), l = $('#mlist'); l.replaceChildren();
  all.filter(a => a.n.toLowerCase().includes(q)).forEach(a => {
    const r = el('label', 'row'), c = el('input', 'sw'); c.type = 'checkbox'; c.checked = a.h;
    c.onchange = () => {
      if (N.setPrivate(a.p, c.checked)) { a.h = c.checked; stats(); }
      else { c.checked = a.h; toast('Could not update this app'); }
    };
    r.append(icon(a.p), el('span', '', a.n), c); l.append(r);
  });
  if (!l.children.length) l.append(el('p', 'note', 'No apps found.'));
}
function renderSettings() {
  st = J(N.state()) || {};
  const b = $('#bio'); b.checked = !!st.bio; b.disabled = !st.bioAvail;
  $('#bioNote').textContent = st.bioAvail ? 'Hold = on the calculator to unlock with your fingerprint.' : 'Fingerprint unlock is not available on this device.';
  $('#homeStatus').textContent = st.isHome ? 'This app is your Home app.' : 'This app is not your Home app.';
  $('#dev').textContent = 'Android ' + st.release + ' (API ' + st.sdk + '), ' + st.mfr;
}

/* ---------- setup & PIN change ---------- */
const PIN = /^\d{4,8}$/;
function saveSetup() {
  const a = $('#s1').value, b = $('#s2').value, e = $('#serr');
  if (!PIN.test(a)) { e.textContent = 'PIN must be 4 to 8 digits'; return; }
  if (a !== b) { e.textContent = 'PINs do not match'; return; }
  if (!N.setupPin(a)) { e.textContent = 'Could not save the PIN'; return; }
  $('#s1').value = $('#s2').value = ''; e.textContent = ''; st.hasPin = true; show('calc'); render();
}
function savePin() {
  const o = $('#p0').value, a = $('#p1').value, b = $('#p2').value, e = $('#perr');
  if (!PIN.test(a)) { e.textContent = 'New PIN must be 4 to 8 digits'; return; }
  if (a !== b) { e.textContent = 'New PINs do not match'; return; }
  const r = J(N.changePin(o, a)) || {};
  if (!r.ok) { e.textContent = r.msg || 'Could not change the PIN'; return; }
  $('#p0').value = $('#p1').value = $('#p2').value = ''; e.textContent = '';
  $('#pinsheet').classList.add('hidden'); toast('PIN changed');
}

/* ---------- wiring ---------- */
$('#keys').addEventListener('click', e => {
  const b = e.target.closest('button[data-k]'); if (!b) return;
  if (b.id === 'eq' && longFired) { longFired = false; return; }
  press(b.dataset.k);
});
const eq = $('#eq');
eq.addEventListener('pointerdown', () => {
  longFired = false; clearTimeout(lp);
  lp = setTimeout(() => { if (st.bio) { longFired = true; N.requestBiometric(); } }, 700);
});
['pointerup', 'pointerleave', 'pointercancel'].forEach(t => eq.addEventListener(t, () => clearTimeout(lp)));
$('#hbtn').onclick = openHistory;
$('#hback').onclick = () => $('#history').classList.add('hidden');
$('#hclear').onclick = () => { N.clearHistory(); openHistory(); };
$('#ssave').onclick = saveSetup;
$('#vlock').onclick = closeVault;
$('#lockNow').onclick = closeVault;
['private', 'manage', 'settings'].forEach(t => $('#nav-' + t).onclick = () => tab(t));
$('#goManage').onclick = () => tab('manage');
$('#psearch').oninput = renderPrivate;
$('#msearch').oninput = renderManage;
$('#mrefresh').onclick = () => { load(); renderManage(); toast('App list refreshed'); };
$('#bio').onchange = e => {
  if (!N.setBiometric(e.target.checked)) { e.target.checked = false; toast('Fingerprint unlock is not available'); }
  st = J(N.state()) || st;
};
$('#chpin').onclick = () => { $('#perr').textContent = ''; $('#pinsheet').classList.remove('hidden'); };
$('#pback').onclick = () => $('#pinsheet').classList.add('hidden');
$('#psave').onclick = savePin;
$('#homeBtn').onclick = () => N.openHomeSettings();
$('#sysBtn').onclick = () => N.openSystemSettings();

window.App = {
  lock() { if (unlocked) closeVault(); },
  onBiometric(ok) { if (ok) { expr = ''; openVault(); } },
  back() {
    const open = $$('.sheet:not(.hidden)');
    if (open.length) { open.forEach(s => s.classList.add('hidden')); return true; }
    if (unlocked) { closeVault(); return true; }
    return false;
  }
};

st = J(N.state()) || {};
if (st.hasPin) { show('calc'); render(); } else show('setup');
})();
