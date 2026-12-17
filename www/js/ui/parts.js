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

  /** A thin warning line on the main screens, only when something needs fixing. */
  T.netBar = () => {
    const l = T.netLine();
    if (l.cls === 'ok') return '';
    return '<button class="netbar ' + l.cls + '" data-act="go" data-v="net" data-k="netbar">' + T.ic(l.cls === 'bad' ? 'bt' : 'signal') + '<span class="grow">' + T.esc(l.text) + '</span></button>';
  };

  /** The app's update, in one line: {ready, text}. */
  T.updLine = () => {
    const u = (T.D.state && T.D.state.update) || {};
    if (u.ready > u.installed) return { ready: true, text: 'גרסה חדשה מוכנה. לחיצה להתקנה' };
    if (u.online === 'downloading') return { text: 'מוריד גרסה חדשה מהאינטרנט… ' + (u.progress || 0) + '%' };
    if (u.getting) return { text: 'מקבל גרסה חדשה בבלוטות\'… ' + u.getting.pct + '%' };
    if (u.sent && Date.now() - u.sent.t < 90000) return { text: 'שולח את הגרסה החדשה ל' + T.D.name(u.sent.u) + '… ' + u.sent.pct + '%' };
    if (u.online === 'checking') return { text: 'בודק אם יש גרסה חדשה…' };
    if (u.online === 'none') return { text: 'יש לך את הגרסה האחרונה' };
    if (u.online === 'error') return { text: 'אין חיבור לאינטרנט. העדכון יגיע גם בבלוטות\' מחברים' };
    return { text: 'בדיקה באינטרנט. עדכונים מגיעים גם בבלוטות\' מחברים' };
  };

  /** A banner on the chat list when a new version is ready. */
  T.updBanner = () => (T.updLine().ready ? '<button class="netbar" style="background:var(--green-soft);color:var(--green)" data-act="updInstall" data-k="upd">' +
    T.ic('star') + '<span class="grow"><b>גרסה חדשה של טיר\'ס מוכנה!</b> לחיצה להתקנה</span></button>' : '');

  T.A.updInstall = () => T.N.call('installUpdate').then((r) => { if (r && r.ok === false) T.toast('לא הצלחתי לפתוח את ההתקנה'); });
  T.A.updRow = () => {
    if (T.updLine().ready) { T.A.updInstall(); return; }
    T.N.call('checkUpdate').then((s) => { T.D.state = s || T.D.state; T.R.refresh(); });
  };

  /** The dot in the top bar: green = the network works on this phone. */
  T.netDot = () => '<button class="tb" data-act="go" data-v="net" aria-label="מצב הרשת: ' + T.esc(T.netLine().text) + '"><span class="top-dot ' + T.netLine().cls + '"></span></button>';

  T.imgSlot = (k) => '<button class="photo" data-act="openImg" data-img="' + T.esc(k) + '" aria-label="תמונה, לחיצה להגדלה"><span class="wait">טוען תמונה…</span></button>';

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

})();
