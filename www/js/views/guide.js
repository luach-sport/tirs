/* What the phone must allow so the network works in the background: Bluetooth, permission, location (old Android),
   battery and – on Xiaomi phones – "Autostart". Shown after joining, and from the network screen. */
(function () {
  'use strict';
  const T = window.T;

  const steps = () => {
    const e = T.D.env || {}, list = [];
    list.push({ id: 'perms', done: !!e.perms, title: e.sdk >= 31 ? 'אישור לחפש טלפונים בסביבה' : 'אישור "מיקום" לבלוטות\'',
      text: e.sdk >= 31 ? 'אנדרואיד שואל אם מותר לאפליקציה למצוא מכשירים קרובים ולהתחבר אליהם. בוחרים "אישור".'
        : 'בגרסה הזאת של אנדרואיד, חיפוש בלוטות\' נחשב "מיקום". טיר\'ס לא משתמשת במיקום שלך בכלל. בוחרים "אישור" או "בזמן השימוש".',
      btn: 'אישור', act: 'gPerms' });
    list.push({ id: 'bt', done: e.btOn !== false, title: 'בלוטות\' דלוק', text: 'בלי בלוטות\' הטלפון לא מקבל ולא מעביר הודעות.', btn: 'הדלקה', act: 'gBt' });
    if (e.locationNeeded) list.push({ id: 'loc', done: e.locationOn !== false, title: 'מיקום דלוק', text: 'באנדרואיד 11 ומטה, בלי "מיקום" דלוק הטלפון לא רואה טלפונים אחרים בבלוטות\'. מדליקים ב"הגדרות" או בתפריט שיורד מלמעלה.', btn: 'פתיחת ההגדרה', act: 'gLoc' });
    list.push({ id: 'bat', done: !!e.batteryFree, title: 'סוללה: בלי הגבלה', text: 'כדי שאנדרואיד לא יעצור את טיר\'ס כשהמסך כבוי. בוחרים "אפשר" או "ללא הגבלות".', btn: 'פתיחה', act: 'gBat' });
    if (e.xiaomi) {
      list.push({ id: 'auto', done: !!T.prefs.get('autostart', false), title: 'שיאומי: הפעלה אוטומטית',
        text: 'בטלפוני שיאומי חייבים לאשר "הפעלה אוטומטית" (Autostart), אחרת הטלפון סוגר את טיר\'ס ברקע. במסך שנפתח מחפשים את טיר\'ס ומדליקים את המתג. אם נפתח מסך אחר: "חיסכון בסוללה" ← "ללא הגבלות".',
        btn: 'פתיחה', act: 'gAuto', manual: true });
    }
    return list;
  };

  T.V.guide = {
    title: 'הגדרות הטלפון',
    notabs: true,
    render: (p) => {
      const list = steps(), left = list.filter((s) => !s.done).length;
      return '<div class="page">' +
        (p.first ? '<div class="banner info">כמעט סיימנו! עוד כמה אישורים, כדי שהטלפון יעביר הודעות גם כשהאפליקציה סגורה.</div>' : '') +
        '<div class="list">' + list.map((s, i) => '<div class="check' + (s.done ? ' done' : '') + '"><span class="mark">' + (s.done ? T.ic('check') : (i + 1)) + '</span>' +
          '<div class="body"><b>' + T.esc(s.title) + '</b><span class="small muted">' + T.esc(s.text) + '</span>' +
          (s.done ? '' : '<div class="row-btns"><button class="btn small" data-act="' + s.act + '">' + T.esc(s.btn) + '</button>' +
            (s.manual ? '<button class="btn small plain" data-act="gAutoDone">כבר הדלקתי</button>' : '') + '</div>') +
          '</div></div>').join('') + '</div>' +
        '<button class="btn' + (left ? ' plain' : '') + '" data-act="gDone">' + (left ? 'המשך בינתיים' : 'הכל מוכן, המשך') + '</button>' +
        '</div>';
    }
  };

  const after = () => setTimeout(() => T.D.loadEnv().then(() => T.R.refresh()), 600);
  T.A.gPerms = () => T.N.call('requestPerms').then((e) => { T.D.env = e || T.D.env; return T.N.call('run', { on: true }); }).then((s) => { T.D.state = s; T.R.refresh(); after(); });
  T.A.gBt = () => T.N.call('enableBt').then(after);
  T.A.gLoc = () => T.N.call('openLocation').then(after);
  T.A.gBat = () => T.N.call('openBattery').then(after);
  T.A.gAuto = () => T.N.call('openAutostart').then(after);
  T.A.gAutoDone = () => { T.prefs.set('autostart', true); T.R.refresh(); };
  T.A.gDone = () => {
    T.N.call('run', { on: true }).then((s) => { T.D.state = s; });
    if (T.R.cur().p.first) T.R.go('chats', {}, { root: true }); else T.R.back();
  };
})();
