/* One chat (the yeshiva, a group or a person): bubbles, replies, pictures and the writing bar. */
(function () {
  'use strict';
  const T = window.T;
  let items = [], sig = '', pic = null, quote = null, editing = null, tagged = [];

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

  /** The text of a message, with "@name" of tagged people highlighted (me more strongly). */
  const textHtml = (m) => {
    let h = T.esc(m.x);
    (m.mn || []).forEach((uid) => {
      const n = T.D.person(uid).n;
      if (!n) return;
      const at = T.esc('@' + n);
      h = h.split(at).join('<span class="at' + (T.D.view && uid === T.D.view.me ? ' me' : '') + '">' + at + '</span>');
    });
    return h;
  };

  const bubbles = (id) => {
    const isGroup = id === 'main' || id.indexOf('g:') === 0;
    let html = '', day = '', prev = null;
    if (id.indexOf('g:') === 0) { const g = T.D.group(id); if (g) html += '<div class="sys-chip">' + (g.by === T.D.view.me ? 'יצרת את הקבוצה' : T.esc(T.D.name(g.by)) + ' יצר את הקבוצה') + '. ההודעות מוצפנות ורק חברי הקבוצה קוראים אותן.</div>'; }
    else if (id !== 'main') html += '<div class="sys-chip">🔒 ההודעות מוצפנות. הן עוברות דרך טלפונים אחרים, אבל רק ' + T.esc(T.D.name(id)) + ' יכול לקרוא אותן.</div>';
    else html += '<div class="sys-chip">הקבוצה של כל הישיבה. כל מה שנכתב כאן מגיע לכולם.</div>';
    items.forEach((m) => {
      const d = T.dayName(m.t);
      if (d !== day) { html += '<div class="day-chip">' + T.esc(d) + '</div>'; day = d; prev = null; }
      const first = !prev || prev.a !== m.a;
      const who = isGroup && !m.mine && first ? '<span class="who" style="color:' + T.color(m.a) + '"><bdi>' + T.esc(T.D.name(m.a)) + '</bdi></span>' : '';
      const meta = '<span class="meta">' + (m.ed && !m.del ? 'נערכה · ' : '') + T.clock(m.t) + (m.mine && !isGroup && !m.del ? ' ' + T.ticks(m) : '') + '</span>';
      const body = m.del ? '<span class="deleted">🚫 ' + (m.mine ? 'מחקת את ההודעה' : 'ההודעה נמחקה') + '</span>'
        : (m.q ? quoteHtml(m.q) : '') + (m.img ? T.imgSlot(m.k) : '') + (m.x ? '<span class="txt" dir="auto">' + textHtml(m) + '</span>' : '');
      html += '<div class="msg ' + (m.mine ? 'out' : 'in') + (first ? ' first' : '') + '" tabindex="0" data-act="msgMenu" data-k="' + T.esc(m.k) + '">' + who + body + meta + '</div>';
      prev = m;
    });
    return html;
  };

  const load = (id, toBottom) => T.N.call('chat', { chat: id, max: 400 }).then((r) => {
    items = (r && r.items) || [];
    const s = JSON.stringify(items.map((m) => [m.k, m.got, m.read, m.del, m.x]));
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
    if (!quote && !pic && !editing) { box.innerHTML = ''; return; }
    if (editing) { box.innerHTML = '<div class="reply-box"><div class="q"><b>' + T.ic('pencil') + ' עריכת הודעה</b><span dir="auto">' + T.esc(editing.x) + '</span></div><button class="x" data-act="chatClear" aria-label="ביטול">' + T.ic('x') + '</button></div>'; return; }
    box.innerHTML = '<div class="reply-box">' + (quote ? '<div class="q"><b>' + T.esc(T.D.name(quote.a)) + '</b><span dir="auto">' + T.esc(quote.x || (quote.img ? '📷 תמונה' : '')) + '</span></div>' : '<div class="q"><b>תמונה מצורפת</b><span>אפשר להוסיף טקסט ולשלוח</span></div>') +
      (pic ? '<img src="' + pic.url + '" alt="">' : '') + '<button class="x" data-act="chatClear" aria-label="ביטול">' + T.ic('x') + '</button></div>';
  };

  T.V.chat = {
    notabs: true,
    fill: true,
    header: (p) => '<button class="chat-top" data-act="chatInfo">' + T.chatPic(p.id, 's') + '<span class="t"><b><bdi>' + T.esc(T.D.chatTitle(p.id)) + '</bdi></b><span>' + T.esc(T.chatSub(p.id)) + '</span></span></button>',
    render: (p) => {
      sig = ''; pic = null; quote = null;
      return '<div class="chat-wrap"><div class="msgs" id="msgs"></div><div id="mention"></div><div id="reply"></div>' +
        (canWrite(p.id) ? '<div class="bar"><div class="field-pill"><textarea id="chat-text" rows="1" maxlength="2000" placeholder="הודעה"></textarea>' +
          '<button class="ib" data-act="chatPic" aria-label="תמונה">' + T.ic('camera') + '</button></div>' +
          '<button class="go" data-act="chatSend" aria-label="שליחה">' + T.ic('send') + '</button></div>'
          : '<div class="bar-note">' + (T.D.view && T.D.view.banned ? 'החשבון חסום, אי אפשר לשלוח' : 'אתה כבר לא בקבוצה הזאת') + '</div>') + '</div>';
    },
    mount: (root, p) => {
      editing = null; tagged = [];
      load(p.id, true);
      const ta = T.$('#chat-text', root);
      if (ta) ta.addEventListener('input', () => {
        ta.style.height = 'auto'; ta.style.height = Math.min(120, ta.scrollHeight) + 'px';
        mentionCheck(p.id, ta);
      });
      swipe(T.$('#msgs', root));
    },
    refresh: (root, p) => load(p.id, false)
  };

  // ---------- @ tagging ----------
  /** Who can be tagged here: everyone in the yeshiva's chat, the members in a group, nobody in a private chat. */
  const taggable = (id) => {
    const me = T.D.view ? T.D.view.me : '';
    if (id === 'main') return T.D.people().filter((x) => !x.me && !x.ban && x.n);
    if (id.indexOf('g:') === 0) { const g = T.D.group(id); return g ? g.m.filter((u) => u !== me).map((u) => T.D.person(u)).filter((x) => x.n) : []; }
    return [];
  };
  let mentionAt = -1;
  const mentionCheck = (id, ta) => {
    const upto = ta.value.slice(0, ta.selectionStart || ta.value.length);
    const mt = /(^|\s)@([^\s@]*)$/.exec(upto);
    if (!mt) { mentionBox(null); return; }
    mentionAt = upto.length - mt[2].length - 1;
    const q = mt[2];
    const l = taggable(id).filter((x) => !q || x.n.indexOf(q) >= 0 || (x.c || '').indexOf(q) >= 0).slice(0, 6);
    mentionBox(l.length ? l : null);
  };
  const mentionBox = (l) => {
    const box = T.$('#mention');
    if (!box) return;
    box.innerHTML = l ? '<div class="mention-box">' + l.map((x) => '<button class="wa-row" data-act="mentionPick" data-id="' + x.id + '">' + T.pic(x, 's') +
      '<span class="body"><span class="name"><bdi>' + T.esc(x.n) + '</bdi></span><span class="sub">' + T.esc(x.c || '') + '</span></span></button>').join('') + '</div>' : '';
    if (l) T.loadPhotos(box);
  };
  T.A.mentionPick = (el) => {
    const ta = T.$('#chat-text'), p = T.D.person(el.getAttribute('data-id'));
    if (!ta || mentionAt < 0) return;
    const caret = ta.selectionStart || ta.value.length;
    ta.value = ta.value.slice(0, mentionAt) + '@' + p.n + ' ' + ta.value.slice(caret);
    tagged.push({ id: p.id, n: p.n });
    mentionBox(null);
    ta.focus();
    const pos = mentionAt + p.n.length + 2;
    try { ta.setSelectionRange(pos, pos); } catch (e) { /* old WebView */ }
  };

  // ---------- swipe a message to the side to answer it ----------
  const swipe = (box) => {
    if (!box) return;
    let el = null, x0 = 0, y0 = 0, dx = 0, sideways = false;
    box.addEventListener('touchstart', (e) => {
      el = e.target.closest ? e.target.closest('.msg') : null;
      if (!el) return;
      x0 = e.touches[0].clientX; y0 = e.touches[0].clientY; dx = 0; sideways = false;
      el.style.transition = 'none';
    }, { passive: true });
    box.addEventListener('touchmove', (e) => {
      if (!el) return;
      const mx = e.touches[0].clientX - x0, my = e.touches[0].clientY - y0;
      if (!sideways && Math.abs(mx) > 12 && Math.abs(mx) > Math.abs(my) * 1.5) sideways = true;
      if (!sideways) return;
      dx = Math.max(-80, Math.min(80, mx));
      el.style.transform = 'translateX(' + dx + 'px)';
      el.classList.toggle('swipe-ok', Math.abs(dx) > 55);
    }, { passive: true });
    box.addEventListener('touchend', () => {
      if (!el) return;
      const target = el;
      target.style.transition = 'transform .18s';
      target.style.transform = '';
      target.classList.remove('swipe-ok');
      if (sideways && Math.abs(dx) > 55 && T.$('#chat-text')) {
        const m = T.chatItem(target.getAttribute('data-k'));
        if (m && !m.del) { T.chatReply({ k: m.k, a: m.a, x: m.x, img: m.img }); swiped = Date.now(); }
      }
      el = null;
    }, { passive: true });
  };
  let swiped = 0;
  T.justSwiped = () => Date.now() - swiped < 400;

  T.A.chatInfo = () => {
    const id = T.R.cur().p.id;
    if (id === 'main' || id.indexOf('g:') === 0) T.R.go('groupInfo', { id }); else T.R.go('person', { id });
  };
  T.A.chatPic = () => T.pickImage().then((p) => { if (p) { pic = p; replyBox(); } });
  T.A.chatClear = () => {
    if (editing) { const ta = T.$('#chat-text'); if (ta) ta.value = ''; }
    pic = null; quote = null; editing = null; replyBox();
  };

  /** From the message menu: answer this message. */
  T.chatReply = (m) => { editing = null; quote = m; replyBox(); const ta = T.$('#chat-text'); if (ta) ta.focus(); };

  /** From the message menu: change the text of my message. */
  T.chatEdit = (m) => {
    quote = null; pic = null; editing = { k: m.k, x: m.x };
    replyBox();
    const ta = T.$('#chat-text');
    if (ta) { ta.value = m.x; ta.focus(); ta.style.height = 'auto'; ta.style.height = Math.min(120, ta.scrollHeight) + 'px'; }
  };
  T.chatItem = (k) => items.filter((m) => m.k === k)[0];

  T.A.chatSend = (el) => {
    const ta = T.$('#chat-text'), id = T.R.cur().p.id;
    const x = ta.value.trim();
    if (!x && !pic) return;
    el.disabled = true;
    const mn = tagged.filter((t) => x.indexOf('@' + t.n) >= 0).map((t) => t.id).filter((v, i, a) => a.indexOf(v) === i);
    const call = editing ? T.N.call('edit', { k: editing.k, x }) : T.N.call('send', { chat: id, x, i: pic ? pic.b64 : '', q: quote ? quote.k : '', mn });
    call.then(() => {
      el.disabled = false;
      ta.value = ''; ta.style.height = 'auto';
      pic = null; quote = null; editing = null; tagged = []; replyBox(); mentionBox(null);
      load(id, true);
      T.D.loadView();
    }, (e) => { el.disabled = false; T.toast('לא נשלח: ' + (e && e.message ? e.message : e)); });
  };
})();
