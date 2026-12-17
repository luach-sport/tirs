/* Settings: my profile, the network, inviting, look, leaving, and the credit. */
(function () {
  'use strict';
  const T = window.T;
  const themeName = { system: 'כמו בטלפון', light: 'בהיר', dark: 'כהה' };
  T.V.settings = {
    title: 'הגדרות',
    tab: 'settings',
    top: () => T.netDot(),
    render: () => {
      const me = T.D.me(), s = T.D.state || {}, v = window.TIRS_VERSION || {};
      const row = (act, ic, t1, t2, extra, cls) => '<button class="row' + (cls ? ' ' + cls : '') + '" data-act="' + act + '" data-k="s-' + act + (extra && extra.v ? extra.v : '') + '"' + (extra && extra.v ? ' data-v="' + extra.v + '"' : '') + '>' +
        '<span class="ic-box">' + T.ic(ic) + '</span><span class="grow"><span class="t1">' + t1 + '</span>' + (t2 ? '<span class="t2">' + t2 + '</span>' : '') + '</span>' + (extra && extra.side ? extra.side : '') + '</button>';
      return '<div class="page">' +
        '<div class="list"><button class="row" data-act="go" data-v="profileEdit" data-k="s-me" style="min-height:76px">' + T.pic(me) + '<span class="grow"><span class="t1"><bdi>' + T.esc(me.n || 'בלי שם') + '</bdi>' +
        (T.D.isAdmin() ? ' <span class="tag gold">מנהל</span>' : '') + '</span><span class="t2" dir="auto">' + T.esc(me.ab || me.c || 'לחיצה לעריכה') + '</span></span></button></div>' +
        '<div class="section-title">הרשת' + (T.D.view && T.D.view.netName ? ' · ' + T.esc(T.D.view.netName) : '') + '</div><div class="list">' +
        row('go', 'signal', 'מצב הרשת', T.esc(T.netLine().text), { v: 'net' }) +
        row('go', 'share', 'הזמנת חברים', T.D.isAdmin() ? 'שליחת האפליקציה וקוד ההצטרפות' : 'שליחת האפליקציה בבלוטות\'', { v: 'invite' }) +
        row('go', 'shield', 'הגדרות הטלפון', 'בלוטות\', סוללה, הפעלה אוטומטית', { v: 'guide' }) +
        '</div>' +
        '<div class="list">' + row('go', 'down', 'עדכון האפליקציה' + (T.updLine().ready ? ' <span class="tag green">חדש</span>' : ''), T.esc(T.updLine().text), { v: 'update' }) + '</div>' +
        '<div class="list">' + row('go', 'info', 'איך טיר\'ס עובדת', 'הסבר מלא: איך הודעות עוברות, כמה זמן, פרטיות ועוד', { v: 'how' }) + '</div>' +
        '<div class="section-title">תצוגה</div><div class="list">' +
        row('theme', 'moon', 'מראה', themeName[T.prefs.theme()] || '') +
        row('bigText', 'text', 'טקסט גדול', 'נוח במסכים קטנים', { side: '<span class="switch' + (T.prefs.big() ? ' on' : '') + '"></span>' }) +
        '</div>' +
        '<div class="list">' + row('leave', 'out', 'יציאה מהרשת', 'מוחק את כל ההודעות מהטלפון הזה', null, 'danger') + '</div>' +
        '<p class="credit">טיר\'ס · גרסה ' + T.esc(v.version || '1.0') + (v.build && v.build !== 'dev' ? ' (בנייה ' + T.esc(v.build) + ')' : '') + '<br>פותח על ידי Itzko</p>' +
        '</div>';
    }
  };
  T.A.theme = () => T.menu('מראה', ['system', 'light', 'dark'].map((t) => ({ label: themeName[t], ic: 'moon', act: () => { T.prefs.setTheme(t); T.R.render(false); } })));
  T.A.bigText = () => { T.prefs.setBig(!T.prefs.big()); T.R.render(false); };
  T.A.leave = () => {
    T.confirm({ title: 'לצאת מהרשת?', text: 'כל ההודעות והפוסטים יימחקו מהטלפון הזה. כדי לחזור תצטרכו שוב את קוד ההצטרפות, ותופיעו כאדם חדש.' + (T.D.isAdmin() ? ' שימו לב: אתם המנהל. בלי הטלפון הזה לא יהיה מי שימחק ויחסום.' : ''), ok: 'יציאה', danger: true })
      .then((y) => y && T.confirm({ title: 'בטוח? אי אפשר לבטל את זה.', ok: 'כן, לצאת', danger: true }))
      .then((y) => {
        if (!y) return;
        T.N.call('leave').then((s) => { T.D.state = s; T.D.view = null; T.R.go('welcome', {}, { root: true }); });
      });
  };
})();
