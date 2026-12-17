/* One chat (the yeshiva, a group or a person): bubbles, replies, pictures and the writing bar. */
(function () {
  'use strict';
  const T = window.T;
  let items = [], sig = '', pic = null, quote = null;

  T.chatSub = (id) => {
    if (id === 'main') return T.plural((T.D.people() || []).length, 'משתתף אחד', 'משתתפים') + ' · כל הישיבה';
    if (id.indexOf('g:') === 0) {
      const g = T.D.group(id);
      return g ? g.m.map((m) => (m === T.D.view.me ? 'אני' : T.D.person(m).n || '…')).join(', ') : '';
    }
    const p = T.D.person(id);
    return p.t ? 'פעילות אחרונה ' + T.ago(p.t) : (p.c || '');
  };

  const canWrite = (id) => {
    const v = T.D.view;
    if (!v || v.banned) return false;
    if (id.indexOf('g:') === 0) return !!T.D.group(id);
    return true;
  };

  const quoteHtml = (q) => '<span class="quote"><b>' + T.esc(T.D.name(q.a)) + '</b><span dir="auto">' + T.esc((q.img ? '📷 ' : '') + (q.x || (q.img ? 'תמונה' : ''))) + '</span></span>';

  const bubbles = (id) => {
    const isGroup = id === 'main' || id.indexOf('g:') === 0;
    let html = '', day = '', prev = null;
    if (id.indexOf('g:') === 0) { const g = T.D.group(id); if (g) html += '<div class="sys-chip">' + T.esc(T.D.name(g.by)) + ' יצר את הקבוצה. ההודעות מוצפנות ורק חברי הקבוצה קוראים אותן.</div>'; }
    else if (id !== 'main') html += '<div class="sys-chip">🔒 ההודעות מוצפנות. הן עוברות דרך טלפונים אחרים, אבל רק ' + T.esc(T.D.name(id)) + ' יכול לקרוא אותן.</div>';
    else html += '<div class="sys-chip">הקבוצה של כל הישיבה. כל מה שנכתב כאן מגיע לכולם.</div>';
    items.forEach((m) => {
      const d = T.dayName(m.t);
      if (d !== day) { html += '<div class="day-chip">' + T.esc(d) + '</div>'; day = d; prev = null; }
      const first = !prev || prev.a !== m.a;
      const who = isGroup && !m.mine && first ? '<span class="who" style="color:' + T.color(m.a) + '"><bdi>' + T.esc(T.D.name(m.a)) + '</bdi></span>' : '';
      const meta = '<span class="meta">' + T.clock(m.t) + (m.mine && !isGroup && !m.del ? ' ' + T.ticks(m) : '') + '</span>';
      const body = m.del ? '<span class="deleted">🚫 ' + (m.mine ? 'מחקת את ההודעה' : 'ההודעה נמחקה') + '</span>'
        : (m.q ? quoteHtml(m.q) : '') + (m.img ? T.imgSlot(m.k) : '') + (m.x ? '<span class="txt" dir="auto">' + T.esc(m.x) + '</span>' : '');
      html += '<div class="msg ' + (m.mine ? 'out' : 'in') + (first ? ' first' : '') + '" tabindex="0" data-act="msgMenu" data-k="' + T.esc(m.k) + '">' + who + body + meta + '</div>';
      prev = m;
    });
    return html;
  };

  const load = (id, toBottom) => T.N.call('chat', { chat: id, max: 400 }).then((r) => {
    items = (r && r.items) || [];
    const s = JSON.stringify(items.map((m) => [m.k, m.got, m.read, m.del]));
    const box = T.$('#msgs');
    if (!box) return;
    if (s !== sig || toBottom) {
      const atEnd = box.scrollHeight - box.scrollTop - box.clientHeight < 80;
      sig = s;
      box.innerHTML = bubbles(id);
      T.loadImages(box);
      if (toBottom || atEnd) box.scrollTop = box.scrollHeight;
    }
    const lastIn = items.filter((m) => !m.mine).pop();
    const row = T.D.chatRow(id);
    if (lastIn && (!row || row.unread)) T.N.call('read', { chat: id, upTo: lastIn.t }).then(() => T.D.loadView()).then(() => T.R.chrome());
  });

  const replyBox = () => {
    const box = T.$('#reply');
    if (!box) return;
    if (!quote && !pic) { box.innerHTML = ''; return; }
    box.innerHTML = '<div class="reply-box">' + (quote ? '<div class="q"><b>' + T.esc(T.D.name(quote.a)) + '</b><span dir="auto">' + T.esc(quote.x || (quote.img ? '📷 תמונה' : '')) + '</span></div>' : '<div class="q"><b>תמונה מצורפת</b><span>אפשר להוסיף טקסט ולשלוח</span></div>') +
      (pic ? '<img src="' + pic.url + '" alt="">' : '') + '<button class="x" data-act="chatClear" aria-label="ביטול">' + T.ic('x') + '</button></div>';
  };

  T.V.chat = {
    notabs: true,
    fill: true,
    header: (p) => '<button class="chat-top" data-act="chatInfo">' + T.chatPic(p.id, 's') + '<span class="t"><b><bdi>' + T.esc(T.D.chatTitle(p.id)) + '</bdi></b><span>' + T.esc(T.chatSub(p.id)) + '</span></span></button>',
    render: (p) => {
      sig = ''; pic = null; quote = null;
      return '<div class="chat-wrap"><div class="msgs" id="msgs"></div><div id="reply"></div>' +
        (canWrite(p.id) ? '<div class="bar"><div class="field-pill"><textarea id="chat-text" rows="1" maxlength="2000" placeholder="הודעה"></textarea>' +
          '<button class="ib" data-act="chatPic" aria-label="תמונה">' + T.ic('camera') + '</button></div>' +
          '<button class="go" data-act="chatSend" aria-label="שליחה">' + T.ic('send') + '</button></div>'
          : '<div class="bar-note">' + (T.D.view && T.D.view.banned ? 'החשבון חסום, אי אפשר לשלוח' : 'אתה כבר לא בקבוצה הזאת') + '</div>') + '</div>';
    },
    mount: (root, p) => {
      load(p.id, true);
      const ta = T.$('#chat-text', root);
      if (ta) ta.addEventListener('input', () => { ta.style.height = 'auto'; ta.style.height = Math.min(120, ta.scrollHeight) + 'px'; });
    },
    refresh: (root, p) => load(p.id, false)
  };

  T.A.chatInfo = () => {
    const id = T.R.cur().p.id;
    if (id === 'main' || id.indexOf('g:') === 0) T.R.go('groupInfo', { id }); else T.R.go('person', { id });
  };
  T.A.chatPic = () => T.pickImage().then((p) => { if (p) { pic = p; replyBox(); } });
  T.A.chatClear = () => { pic = null; quote = null; replyBox(); };

  /** From the message menu: answer this message. */
  T.chatReply = (m) => { quote = m; replyBox(); const ta = T.$('#chat-text'); if (ta) ta.focus(); };
  T.chatItem = (k) => items.filter((m) => m.k === k)[0];

  T.A.chatSend = (el) => {
    const ta = T.$('#chat-text'), id = T.R.cur().p.id;
    const x = ta.value.trim();
    if (!x && !pic) return;
    el.disabled = true;
    T.N.call('send', { chat: id, x, i: pic ? pic.b64 : '', q: quote ? quote.k : '' }).then(() => {
      el.disabled = false;
      ta.value = ''; ta.style.height = 'auto';
      pic = null; quote = null; replyBox();
      load(id, true);
      T.D.loadView();
    }, (e) => { el.disabled = false; T.toast('לא נשלח: ' + (e && e.message ? e.message : e)); });
  };
})();
