/* עדכון האפליקציה: the version here, a new one arriving (progress), sending it on to others, the internet check. */
(function () {
  'use strict';
  const T = window.T;
  const mb = (b) => (b / 1048576).toFixed(1) + 'MB';
  const bar = (pct, color) => '<div class="pbar"><i style="width:' + Math.max(2, Math.min(100, pct)) + '%;' + (color ? 'background:' + color : '') + '"></i></div>';

  T.V.update = {
    title: 'עדכון האפליקציה',
    notabs: true,
    render: () => {
      const u = (T.D.state && T.D.state.update) || {}, v = window.TIRS_VERSION || {};
      let html = '<div class="page">';
      html += '<div class="card"><h2>' + T.ic('star') + ' הגרסה בטלפון שלך</h2><p class="small muted" style="margin-top:4px">טיר\'ס ' + T.esc(v.version || '1.0') + ' · בנייה ' + (u.installed || T.esc(v.build)) + '</p></div>';
      if (u.ready > u.installed) {
        html += '<div class="card" style="border-color:var(--green)"><h2 style="color:var(--green)">🎉 גרסה חדשה מוכנה להתקנה</h2>' +
          '<p class="small muted" style="margin:4px 0 10px">בנייה ' + u.ready + '. הקובץ הגיע במלואו ונבדק שהוא טיר\'ס החתומה שלנו.</p>' +
          '<button class="btn" data-act="updInstall">' + T.ic('down') + 'התקנה עכשיו</button></div>';
      }
      if (u.getting) {
        html += '<div class="card"><h2>' + T.ic('bt') + ' מקבל גרסה חדשה בבלוטות\'</h2>' +
          '<p class="small muted" style="margin:4px 0 8px">בנייה ' + u.getting.v + ' · ' + u.getting.pct + '%' + (u.getting.size ? ' (' + mb(u.getting.have) + ' מתוך ' + mb(u.getting.size) + ')' : '') + '</p>' + bar(u.getting.pct) +
          '<p class="small muted" style="margin-top:8px">הגרסה עוברת בחתיכות מטלפונים שכבר יש להם אותה. מה שהגיע נשמר, וממשיכים בכל מפגש עד הסוף. בסיום תקבל התראה.</p></div>';
      }
      if (u.online === 'downloading') {
        html += '<div class="card"><h2>' + T.ic('down') + ' מוריד מהאינטרנט</h2><p class="small muted" style="margin:4px 0 8px">' + (u.progress || 0) + '%</p>' + bar(u.progress || 0) + '</div>';
      }
      if (u.sent && u.sent.t) {
        const live = Date.now() - u.sent.t < 90000;
        html += '<div class="card"><h2>' + T.ic('share') + (live ? ' שולח עכשיו את הגרסה החדשה' : ' שליחה אחרונה של הגרסה') + '</h2>' +
          '<p class="small muted" style="margin:4px 0 8px">אל ' + T.esc(u.sent.u ? T.D.name(u.sent.u) : 'טלפון בסביבה') + ' · בנייה ' + u.sent.v + ' · ' + (u.sent.pct >= 100 ? 'נשלחה כולה' : 'הגיע עד ' + u.sent.pct + '%') + (live ? '' : ' · ' + T.ago(u.sent.t)) + '</p>' +
          bar(u.sent.pct, 'var(--gold)') + '</div>';
      }
      if (!(u.ready > u.installed) && !u.getting) {
        html += '<div class="card"><h2>' + T.ic('signal') + ' העברה לאחרים</h2><p class="small muted" style="margin-top:4px">כשאתה פוגש טלפון עם גרסה ישנה יותר, הטלפון שלך שולח לו את הגרסה שלך בבלוטות\', עד ' +
          '640KB בכל מפגש' + (u.size ? ' (הגרסה כולה ' + mb(u.size) + ')' : '') + '. זה קורה לבד, גם כשהאפליקציה סגורה.</p></div>';
      }
      html += '<button class="btn plain" data-act="updCheck">' + T.ic('down') + (u.online === 'checking' ? 'בודק…' : 'בדיקת עדכון באינטרנט') + '</button>' +
        '<p class="small muted center">' + T.esc(T.updLine().text) + '</p></div>';
      return html;
    }
  };
  T.A.updCheck = () => T.N.call('checkUpdate').then((s) => { T.D.state = s || T.D.state; T.R.refresh(); });
})();
