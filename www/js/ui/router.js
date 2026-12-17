/* Screens: T.V.<name> = { title, tab, render(p) → html, mount(root, p), refresh(root, p), fill, notabs, top(p) }.
   T.R.go('chat', {with: id}) opens a screen; the phone's back button goes back. */
(function () {
  'use strict';
  const T = window.T;
  const R = T.R = { stack: [] };
  const TABS = [
    { v: 'chats', label: 'צ\'אטים', ic: 'chat' },
    { v: 'updates', label: 'סטטוס', ic: 'status' },
    { v: 'contacts', label: 'אנשי קשר', ic: 'people' },
    { v: 'settings', label: 'הגדרות', ic: 'gear' }
  ];

  R.cur = () => R.stack[R.stack.length - 1] || { v: 'chats', p: {} };

  R.go = (v, p, opts) => {
    opts = opts || {};
    const entry = { v, p: p || {} };
    if (opts.root) R.stack = [entry];
    else if (opts.replace && R.stack.length) R.stack[R.stack.length - 1] = entry;
    else R.stack.push(entry);
    R.render(true);
  };

  R.back = () => {
    if (T.closeSheet && T.closeSheet()) return true;
    if (R.stack.length > 1) { R.stack.pop(); R.render(true); return true; }
    const c = R.cur();
    if (T.V[c.v] && T.V[c.v].tab && c.v !== 'chats') { R.go('chats', {}, { root: true }); return true; }
    return false;
  };

  const topBar = (c, view) => {
    const back = R.stack.length > 1 ? '<button class="tb" data-act="back" aria-label="חזרה">' + T.ic('back') + '</button>' : '';
    const extra = view.top ? view.top(c.p) : '';
    if (view.header) return back + view.header(c.p) + extra;
    const title = typeof view.title === 'function' ? view.title(c.p) : (view.title || "טיר'ס");
    return back + '<h1>' + T.esc(title) + '</h1>' + extra;
  };

  const tabsHtml = (active) => TABS.map((t) => {
    const n = t.v === 'chats' ? T.D.unreadChats() : 0;
    const dot = t.v === 'updates' && T.D.newStatuses() > 0;
    return '<button type="button" data-act="tab" data-v="' + t.v + '"' + (t.v === active ? ' aria-current="page"' : '') + '>' + T.ic(t.ic) +
      (n ? '<span class="badge">' + (n > 99 ? '99+' : n) + '</span>' : dot ? '<span class="badge" style="min-width:10px;height:10px;padding:0"></span>' : '') + t.label + '</button>';
  }).join('');

  R.chrome = () => {
    const c = R.cur(), view = T.V[c.v];
    if (!view) return;
    T.$('#top').innerHTML = topBar(c, view);
    const tab = view.tab || (R.stack[0] && T.V[R.stack[0].v] && T.V[R.stack[0].v].tab ? R.stack[0].v : '');
    T.$('#tabs').innerHTML = tabsHtml(tab);
    document.body.classList.toggle('notabs', !!view.notabs);
    document.body.classList.toggle('fill', !!view.fill);
  };

  R.render = (fresh) => {
    const c = R.cur(), view = T.V[c.v];
    if (!view) return;
    R.chrome();
    const root = T.$('#screen');
    const scroll = fresh ? 0 : root.scrollTop;
    root.innerHTML = view.render(c.p);
    if (view.mount) view.mount(root, c.p);
    T.loadPhotos(document.body);
    root.scrollTop = scroll;
    if (fresh) { root.scrollTop = 0; T.keys.first(); }
  };

  /** New data from the mesh: the screen updates itself, or is drawn again unless someone is typing in it. */
  R.refresh = () => {
    const c = R.cur(), view = T.V[c.v];
    if (!view) return;
    R.chrome();
    const root = T.$('#screen');
    T.loadPhotos(T.$('#top'));
    if (view.refresh) { view.refresh(root, c.p); return; }
    const a = document.activeElement;
    if (a && (a.tagName === 'INPUT' || a.tagName === 'TEXTAREA') && root.contains(a)) return;
    const focusKey = a && a.getAttribute && a.getAttribute('data-k');
    R.render(false);
    T.loadPhotos(root);
    if (focusKey) { const el = T.$('[data-k="' + focusKey + '"]', root); if (el) el.focus(); }
  };

  // ---------- every tap goes through here: data-act="name" → T.A[name](el, event) ----------
  T.A.back = () => R.back();
  T.A.tab = (el) => R.go(el.getAttribute('data-v'), {}, { root: true });
  T.A.go = (el) => {
    let p = {};
    try { p = JSON.parse(el.getAttribute('data-p') || '{}'); } catch (e) { /* none */ }
    R.go(el.getAttribute('data-v'), p);
  };
  document.addEventListener('click', (e) => {
    const el = e.target.closest ? e.target.closest('[data-act]') : null;
    if (!el || el.disabled) return;
    const f = T.A[el.getAttribute('data-act')];
    if (f) { e.preventDefault(); f(el, e); }
  });
})();
