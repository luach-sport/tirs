/* A group's page (also the yeshiva's chat): members, adding/removing, admins, name, leaving. */
(function () {
  'use strict';
  const T = window.T;

  T.V.groupInfo = {
    title: 'פרטי הקבוצה',
    notabs: true,
    render: (p) => {
      if (p.id === 'main') {
        const ppl = T.D.people().slice().sort((a, b) => (b.me - a.me) || (b.adm - a.adm) || a.n.localeCompare(b.n, 'he'));
        return '<div class="info-top">' + T.chatPic('main', 'xl') + '<h2><bdi>' + T.esc(T.D.netName()) + '</bdi></h2><span class="muted">הקבוצה של כל הישיבה · ' + T.plural(ppl.length, 'משתתף אחד', 'משתתפים') + '</span></div>' +
          '<div class="info-block"><div class="lbl">מה זה</div>כל מי שנמצא ברשת נמצא בקבוצה הזאת. מנהל הרשת יכול למחוק הודעות ולחסום.</div>' +
          '<div class="info-block" style="padding:0"><div class="wa-head">משתתפים</div>' + ppl.map((x) => member(x, false, x.adm)).join('') + '</div>';
      }
      const g = T.D.group(p.id);
      if (!g) return '<div class="empty">הקבוצה לא נמצאה</div>';
      const iAdmin = g.ad.indexOf(T.D.view.me) >= 0;
      const members = g.m.map((id) => T.D.person(id)).sort((a, b) => (b.me - a.me) || ((g.ad.indexOf(b.id) >= 0) - (g.ad.indexOf(a.id) >= 0)));
      return '<div class="info-top">' + T.chatPic(p.id, 'xl') + '<h2><bdi>' + T.esc(g.n) + '</bdi></h2><span class="muted">קבוצה · ' + T.plural(g.m.length, 'משתתף אחד', 'משתתפים') + '</span>' +
        '<span class="small faint">' + (g.by === T.D.view.me ? 'יצרת את הקבוצה' : 'נוצרה על ידי ' + T.esc(T.D.name(g.by))) + ', ' + T.esc(T.dayName(g.created)) + '</span>' +
        (iAdmin ? '<div class="info-actions"><button class="btn soft" data-act="giRename">' + T.ic('pencil') + 'שינוי שם</button><button class="btn soft" data-act="giAdd">' + T.ic('plus') + 'הוספה</button></div>' : '') + '</div>' +
        '<div class="info-block"><div class="lbl">🔒 הצפנה</div>רק חברי הקבוצה יכולים לקרוא את ההודעות, גם כשהן עוברות דרך טלפונים של אחרים.</div>' +
        '<div class="info-block" style="padding:0"><div class="wa-head">' + T.plural(g.m.length, 'משתתף אחד', 'משתתפים') + '</div>' +
        members.map((x) => member(x, iAdmin, g.ad.indexOf(x.id) >= 0)).join('') + '</div>' +
        '<div style="padding:10px"><button class="btn danger" data-act="giLeave">' + T.ic('door') + 'יציאה מהקבוצה</button></div>';
    }
  };

  const member = (x, canManage, isAdmin) => '<button class="wa-row" data-act="giMember" data-id="' + x.id + '"' + (canManage ? ' data-manage="1"' : '') + '>' + T.pic(x, 's') +
    '<span class="body"><span class="line1"><span class="name"><bdi>' + T.esc(x.me ? 'אני' : x.n || '…') + '</bdi></span>' + (isAdmin ? '<span class="tag green">מנהל</span>' : '') + '</span>' +
    '<span class="sub" dir="auto">' + T.esc(x.ab || x.c || '') + '</span></span></button>';

  const edit = (args, ok) => T.N.call('editGroup', Object.assign({ g: T.R.cur().p.id }, args)).then(() => T.D.loadView()).then(() => { T.toast(ok); T.R.refresh(); },
    (e) => T.toast('לא הצליח: ' + (e && e.message ? e.message : e)));

  T.A.giMember = (el) => {
    const id = el.getAttribute('data-id'), g = T.D.group(T.R.cur().p.id);
    if (id === T.D.view.me) { T.R.go('person', { id }); return; }
    const items = [{ label: T.pre('הודעה ל', T.D.name(id)), ic: 'chat', act: () => T.R.go('chat', { id }) }, { label: 'פרטים', ic: 'user', act: () => T.R.go('person', { id }) }];
    if (el.getAttribute('data-manage') && g) {
      const isAd = g.ad.indexOf(id) >= 0;
      items.push({ label: isAd ? 'הסרת הרשאת מנהל' : 'מינוי למנהל הקבוצה', ic: 'crown', act: () => {
        const ad = isAd ? g.ad.filter((a) => a !== id) : g.ad.concat([id]);
        edit({ admins: ad }, isAd ? 'כבר לא מנהל' : 'מונה למנהל');
      } });
      items.push({ label: 'הוצאה מהקבוצה', ic: 'door', danger: true, act: () => T.confirm({ title: 'להוציא את ' + T.D.name(id) + '?', text: 'הוא לא יוכל לקרוא הודעות חדשות בקבוצה.', ok: 'הוצאה', danger: true })
        .then((y) => { if (y) edit({ members: g.m.filter((m) => m !== id) }, 'הוצא מהקבוצה'); }) });
    }
    T.menu(T.D.name(id), items);
  };

  T.A.giRename = () => {
    const g = T.D.group(T.R.cur().p.id);
    T.sheet('<h2>שם הקבוצה</h2><input class="input" id="gi-name" maxlength="50" value="' + T.esc(g.n) + '" data-enter="giRenameOk"><div class="row-btns"><button class="btn" data-act="giRenameOk">שמירה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
  };
  T.A.giRenameOk = () => { const n = T.$('#gi-name').value.trim(); if (!n) return; T.closeSheet(); edit({ name: n }, 'השם שונה'); };

  T.A.giAdd = () => {
    const g = T.D.group(T.R.cur().p.id);
    const l = T.D.people().filter((x) => !x.ban && g.m.indexOf(x.id) < 0);
    if (!l.length) { T.toast('כל מי שברשת כבר בקבוצה'); return; }
    T.menu('הוספה לקבוצה', l.map((x) => ({ label: x.n + (x.c ? ' · ' + x.c : ''), ic: 'plus', act: () => edit({ members: g.m.concat([x.id]) }, x.n + ' נוסף') })));
  };

  T.A.giLeave = () => T.confirm({ title: 'לצאת מהקבוצה?', text: 'לא תקבל יותר הודעות מהקבוצה הזאת.', ok: 'יציאה', danger: true }).then((y) => {
    if (!y) return;
    T.N.call('leaveGroup', { g: T.R.cur().p.id }).then(() => T.D.loadView()).then(() => { T.toast('יצאת מהקבוצה'); T.R.go('chats', {}, { root: true }); });
  });
})();
