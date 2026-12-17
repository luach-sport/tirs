/* One private conversation: bubbles and a writing bar at the bottom. Updates in place (no jumps while typing). */
(function () {
  'use strict';
  const T = window.T;
  let items = [], pic = null, sig = '';

  const bubbles = (withId) => {
    if (!items.length) return '<div class="empty">' + T.ic('shield', 'big-i') + '<span class="small">ההודעות ביניכם מוצפנות. רק ' + T.esc(T.D.name(withId)) + ' יוכל לקרוא אותן.</span></div>';
    let day = '', html = '';
    items.forEach((m) => {
      const d = T.dayName(m.t);
      if (d !== day) { html += '<div class="day">' + T.esc(d) + '</div>'; day = d; }
      html += '<div class="bubble' + (m.mine ? ' me' : '') + '">' + (m.img ? T.imgSlot(m.k) : '') + (m.x ? '<div dir="auto">' + T.esc(m.x) + '</div>' : '') +
        '<div class="meta">' + T.clock(m.t) + (m.mine ? ' <span title="' + (m.got ? 'נמסר' : 'בדרך') + '">' + (m.got ? '✓✓' : '✓') + '</span>' : '') + '</div></div>';
    });
    return html;
  };

  const load = (withId, root, toBottom) => T.N.call('chat', { with: withId }).then((r) => {
    items = (r && r.items) || [];
    const s = JSON.stringify(items.map((m) => [m.k, m.got]));
    const box = T.$('#chat-box', root);
    if (!box) return;
    if (s !== sig || toBottom) {
      const atEnd = box.scrollHeight - box.scrollTop - box.clientHeight < 60;
      sig = s;
      box.innerHTML = bubbles(withId);
      T.loadImages(box);
      if (toBottom || atEnd) box.scrollTop = box.scrollHeight;
    }
    if (items.length) T.prefs.markRead(withId, items[items.length - 1].t);
    T.R.chrome();
  });

  T.V.chat = {
    title: (p) => T.D.name(p.with),
    notabs: true,
    fill: true,
    top: (p) => '<button class="tb" data-act="go" data-v="person" data-p=\'' + JSON.stringify({ id: p.with }) + '\' aria-label="פרופיל">' + T.ic('user') + '</button>',
    render: (p) => {
      pic = null; sig = '';
      const banned = T.D.view && T.D.view.banned;
      return '<div class="chat" id="chat-box"></div>' +
        '<div id="chat-pic"></div>' +
        (banned ? '<div class="banner" style="margin:6px">החשבון חסום, אי אפשר לשלוח.</div>' :
          '<div class="writer"><button class="pic" data-act="chatPic" aria-label="הוספת תמונה">' + T.ic('image') + '</button>' +
          '<textarea class="input" id="chat-text" rows="1" maxlength="2000" placeholder="הודעה ל' + T.esc(T.D.name(p.with)) + '…"></textarea>' +
          '<button class="send" data-act="chatSend" aria-label="שליחה">' + T.ic('send') + '</button></div>');
    },
    mount: (root, p) => {
      load(p.with, root, true);
      const ta = T.$('#chat-text', root);
      if (ta) ta.addEventListener('input', () => { ta.style.height = 'auto'; ta.style.height = Math.min(110, ta.scrollHeight) + 'px'; });
    },
    refresh: (root, p) => { load(p.with, root, false); }
  };

  const showPic = () => {
    const box = T.$('#chat-pic');
    if (box) box.innerHTML = pic ? '<div class="writer-img"><img src="' + pic.url + '" alt=""><span class="grow">תמונה מצורפת</span><button class="btn small plain" data-act="chatNoPic">הסרה</button></div>' : '';
  };
  T.A.chatPic = () => T.pickImage().then((p) => { if (p) { pic = p; showPic(); } });
  T.A.chatNoPic = () => { pic = null; showPic(); };
  T.A.chatSend = (el) => {
    const ta = T.$('#chat-text'), to = T.R.cur().p.with;
    const x = ta.value.trim();
    if (!x && !pic) return;
    el.disabled = true;
    T.N.call('dm', { to, x, i: pic ? pic.b64 : '' }).then(() => {
      el.disabled = false;
      ta.value = '';
      ta.style.height = 'auto';
      pic = null; showPic();
      load(to, T.$('#screen'), true);
      T.D.loadView();
    }, (e) => { el.disabled = false; T.toast('לא נשלח: ' + (e && e.message ? e.message : e)); });
  };
})();
