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
