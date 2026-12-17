/* Bottom sheets (questions, menus), short messages, and the full-screen picture. */
(function () {
  'use strict';
  const T = window.T;
  let onClose = null, lastFocus = null;

  T.sheet = (html, close) => {
    T.closeSheet();
    lastFocus = document.activeElement;
    const layer = T.$('#layer');
    layer.innerHTML = '<div class="backdrop" data-act="sheetOut"><div class="sheet" role="dialog">' + html + '</div></div>';
    onClose = close || null;
    T.keys.first();
    if (document.documentElement.classList.contains('kbd')) setTimeout(() => { const b = T.$('#layer .sheet button, #layer .sheet input'); if (b) b.focus(); }, 40);
    return T.$('#layer .sheet');
  };

  /** Closes an open sheet; true if there was one. */
  T.closeSheet = () => {
    const layer = T.$('#layer');
    if (!layer || !layer.innerHTML) return false;
    layer.innerHTML = '';
    const f = onClose; onClose = null;
    if (f) f();
    if (lastFocus && document.contains(lastFocus)) lastFocus.focus();
    return true;
  };
  T.A.sheetOut = (el, e) => { if (e.target === el) T.closeSheet(); };

  T.confirm = (o) => new Promise((resolve) => {
    let done = false;
    const finish = (v) => { if (done) return; done = true; T.closeSheet(); resolve(v); };
    T.sheet('<h2>' + T.esc(o.title) + '</h2>' + (o.text ? '<p>' + T.esc(o.text) + '</p>' : '') +
      '<div class="row-btns"><button class="btn ' + (o.danger ? 'danger' : '') + '" data-act="sheetYes">' + T.esc(o.ok || 'אישור') + '</button>' +
      '<button class="btn plain" data-act="sheetNo">ביטול</button></div>', () => finish(false));
    T.A.sheetYes = () => finish(true);
    T.A.sheetNo = () => finish(false);
  });

  /** items: [{label, ic, act: fn, danger}] */
  T.menu = (title, items) => {
    T.sheet((title ? '<h2>' + T.esc(title) + '</h2>' : '') + items.map((it, i) =>
      '<button class="menu-item' + (it.danger ? ' danger' : '') + '" data-act="menuPick" data-i="' + i + '">' + T.ic(it.ic || 'info') + T.esc(it.label) + '</button>').join('') +
      '<button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.A.menuPick = (el) => { const it = items[+el.getAttribute('data-i')]; T.closeSheet(); if (it && it.act) it.act(); };
    T.A.sheetNo = () => T.closeSheet();
  };

  let toastTimer = null;
  T.toast = (text) => {
    let t = T.$('.toast');
    if (!t) { t = document.createElement('div'); t.className = 'toast'; t.setAttribute('role', 'status'); document.body.appendChild(t); }
    t.textContent = text;
    t.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove('show'), 2600);
  };

  T.viewer = (src) => {
    T.sheet('', null);
    T.$('#layer').innerHTML = '<button class="viewer" data-act="closeViewer" aria-label="סגירת התמונה"><img src="' + src + '" alt=""></button>';
  };
  T.A.closeViewer = () => T.closeSheet();
})();
