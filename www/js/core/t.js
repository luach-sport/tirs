/* טיר'ס – the app's namespace and small helpers. Every file adds itself under window.T. */
(function () {
  'use strict';
  const T = window.T = { V: {}, A: {} };

  T.esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  T.$ = (sel, root) => (root || document).querySelector(sel);
  T.$$ = (sel, root) => Array.prototype.slice.call((root || document).querySelectorAll(sel));
  T.copy = (o) => JSON.parse(JSON.stringify(o));

  // ---------- time, in Hebrew ----------
  const pad = (n) => (n < 10 ? '0' : '') + n;
  T.clock = (t) => { const d = new Date(t); return pad(d.getHours()) + ':' + pad(d.getMinutes()); };
  T.dayName = (t) => {
    const d = new Date(t), now = new Date();
    const start = (x) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
    const diff = Math.round((start(now) - start(d)) / 864e5);
    if (diff === 0) return 'היום';
    if (diff === 1) return 'אתמול';
    if (diff < 7) return 'יום ' + ['ראשון', 'שני', 'שלישי', 'רביעי', 'חמישי', 'שישי', 'שבת'][d.getDay()];
    return d.getDate() + '/' + (d.getMonth() + 1) + (d.getFullYear() !== now.getFullYear() ? '/' + String(d.getFullYear()).slice(2) : '');
  };
  T.ago = (t) => {
    if (!t) return '';
    const s = Math.max(0, (Date.now() - t) / 1000);
    if (s < 60) return 'עכשיו';
    if (s < 3600) { const m = Math.floor(s / 60); return m === 1 ? 'לפני דקה' : 'לפני ' + m + ' דק\''; }
    if (s < 86400) { const h = Math.floor(s / 3600); return h === 1 ? 'לפני שעה' : h === 2 ? 'לפני שעתיים' : 'לפני ' + h + ' שע\''; }
    return T.dayName(t) + ' ' + T.clock(t);
  };
  T.when = (t) => {
    const d = T.dayName(t);
    return (d === 'היום' ? '' : d + ' ') + T.clock(t);
  };

  // ---------- people ----------
  const colors = ['#1F4E8C', '#2E7D5B', '#8C3B1F', '#6B3F8C', '#1F7A8C', '#8C6B1F', '#3F5A8C', '#8C1F4E', '#4E8C1F', '#5A3F2E'];
  T.color = (id) => { let h = 0; for (let i = 0; i < (id || '').length; i++) h = (h * 31 + id.charCodeAt(i)) >>> 0; return colors[h % colors.length]; };
  T.initials = (name) => {
    const w = String(name || '?').trim().split(/\s+/);
    return (w[0] ? w[0].charAt(0) : '?') + (w[1] ? w[1].charAt(0) : '');
  };
  T.avatar = (p, small) => '<span class="avatar' + (small ? ' s' : '') + '" style="background:' + T.color(p && p.id) + '" aria-hidden="true">' + T.esc(T.initials(p && p.n)) + '</span>';

  /** "ל" + "Moshe" → "ל-Moshe" (a Hebrew prefix before Latin letters or digits takes a hyphen). */
  T.pre = (p, name) => p + (/^[A-Za-z0-9]/.test(name || '') ? '-' : '') + (name || '');

  T.plural = (n, one, many) => (n === 1 ? one : n + ' ' + many);
})();
