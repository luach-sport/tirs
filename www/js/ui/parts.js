/* Pieces used by several screens: the network strip, a post, pictures that load when shown. */
(function () {
  'use strict';
  const T = window.T;

  /** {cls, text}: how the network is doing on this phone, in one line. */
  T.netLine = () => {
    const s = T.D.state || {}, e = T.D.env || {};
    if (s.banned || s.refused === 'refused banned') return { cls: 'bad', text: 'מנהל הרשת חסם את החשבון הזה' };
    if (!s.run) return { cls: 'warn', text: 'הרשת כבויה בטלפון הזה. לחצו להפעלה' };
    if (s.status === 'nobt' || e.bt === false) return { cls: 'bad', text: 'לטלפון הזה אין בלוטות\'' };
    if (s.status === 'btoff' || e.btOn === false) return { cls: 'bad', text: 'הבלוטות\' כבוי. לחצו כדי להדליק' };
    if (s.status === 'perms' || e.perms === false) return { cls: 'bad', text: 'חסר אישור לבלוטות\'. לחצו לתיקון' };
    if (e.locationNeeded && e.locationOn === false) return { cls: 'warn', text: 'צריך להדליק "מיקום" כדי למצוא טלפונים. לחצו' };
    const when = s.lastSync ? ' · עדכון אחרון ' + T.ago(s.lastSync) : '';
    if (s.near > 0) return { cls: 'ok', text: (s.near === 1 ? 'טלפון אחד בסביבה' : s.near + ' טלפונים בסביבה') + when };
    if (s.status !== 'on') return { cls: 'warn', text: 'הרשת מתחילה לפעול…' };
    return { cls: 'ok', text: 'מחפש טלפונים בסביבה…' + when };
  };

  T.statusStrip = () => {
    const l = T.netLine();
    return '<button class="status ' + l.cls + '" data-act="go" data-v="net" data-k="status"><span class="dot"></span><span class="txt">' + T.esc(l.text) + '</span>' + T.ic('signal') + '</button>';
  };

  T.imgSlot = (k) => '<button class="post-img" data-act="openImg" data-img="' + T.esc(k) + '" aria-label="תמונה, לחיצה להגדלה"><span class="wait">טוען תמונה…</span></button>';

  /** Fills the picture slots on the screen, one after another. */
  T.loadImages = (root) => {
    const slots = T.$$('[data-img]', root).filter((s) => !s.getAttribute('data-done'));
    const next = () => {
      const s = slots.shift();
      if (!s) return;
      s.setAttribute('data-done', '1');
      T.D.image(s.getAttribute('data-img')).then((url) => {
        s.innerHTML = url ? '<img alt="" src="' + url + '">' : '<span class="wait">התמונה לא זמינה</span>';
        next();
      }, next);
    };
    next();
  };
  T.A.openImg = (el) => { const img = T.$('img', el); if (img) T.viewer(img.src); };

  T.postCard = (p) => {
    const who = T.D.person(p.a);
    const tags = (who.adm ? ' <span class="tag gold">מנהל</span>' : '') + (p.del ? ' <span class="tag red">נמחק</span>' : '') + (p.ban ? ' <span class="tag red">חסום</span>' : '');
    return '<article class="card post' + (p.del ? ' deleted' : '') + '">' +
      '<div class="post-head">' + T.avatar(who) +
      '<div class="who"><span class="name"><bdi>' + T.esc(T.D.name(p.a)) + '</bdi>' + tags + '</span>' +
      '<span class="meta">' + T.esc(who.c ? who.c + ' · ' : '') + T.ago(p.t) + '</span></div>' +
      '<button class="more-btn" data-act="postMenu" data-k="' + T.esc(p.k) + '" aria-label="אפשרויות">' + T.ic('more') + '</button></div>' +
      (p.x ? '<div class="post-text" dir="auto">' + T.esc(p.x) + '</div>' : '') +
      (p.img ? T.imgSlot(p.k) : '') +
      '</article>';
  };

  T.A.postMenu = (el) => {
    const k = el.getAttribute('data-k');
    const p = (T.D.view ? T.D.view.posts : []).filter((x) => x.k === k)[0];
    if (!p) return;
    const mine = p.a === T.D.view.me, items = [];
    if (!mine) items.push({ label: T.pre('הודעה פרטית ל', T.D.name(p.a)), ic: 'chat', act: () => T.R.go('chat', { with: p.a }) });
    items.push({ label: 'הפרופיל של ' + T.D.name(p.a), ic: 'user', act: () => T.R.go('person', { id: p.a }) });
    if ((mine || T.D.isAdmin()) && !p.del) {
      items.push({ label: mine ? 'מחיקת הפוסט' : 'מחיקה (מנהל)', ic: 'trash', danger: true, act: () => {
        T.confirm({ title: 'למחוק את הפוסט?', text: 'הוא יימחק אצל כל מי שבטווח, וגם אצל האחרים כשהמחיקה תגיע אליהם.', ok: 'מחיקה', danger: true })
          .then((yes) => { if (yes) T.N.call('del', { k }).then(() => T.toast('נמחק'), () => T.toast('לא הצלחתי למחוק')); });
      } });
    }
    T.menu('', items);
  };
})();
