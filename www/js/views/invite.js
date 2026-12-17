/* Bringing friends in: the app itself (sent over Bluetooth) and – from the admin – the join code. */
(function () {
  'use strict';
  const T = window.T;
  T.V.invite = {
    title: 'הזמנת חברים',
    render: () => {
      const s = T.D.state || {};
      let html = '<div class="page">';
      html += '<div class="card"><h2>1. שליחת האפליקציה</h2><p class="small muted">אין אינטרנט? שולחים את טיר\'ס ישר מהטלפון שלך בבלוטות\'. בטלפון של החבר: מאשרים לקבל את הקובץ, פותחים אותו ומאשרים "התקנה ממקור לא ידוע".</p></div>' +
        '<button class="btn" data-act="shareApp">' + T.ic('share') + 'שליחת טיר\'ס בבלוטות\'</button>';
      if (s.code) {
        html += '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">בלי הקוד אי אפשר להיכנס לרשת. נותנים אותו רק לבחורי הישיבה.</p></div>' +
          '<div class="code-box">' + T.esc(s.code) + '</div>';
      } else {
        html += '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">את הקוד החבר מקבל ממנהל הרשת. רק למנהל יש אותו.</p></div>';
      }
      return html + '</div>';
    }
  };
  T.A.shareApp = () => T.N.call('shareApp').then((r) => { if (r && r.ok === false) T.toast('לא הצלחתי לפתוח את השיתוף'); });
})();
