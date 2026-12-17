/* How the network is doing on this phone, and the switch to run it. */
(function () {
  'use strict';
  const T = window.T;
  T.V.net = {
    title: 'מצב הרשת',
    render: () => {
      const s = T.D.state || {}, l = T.netLine();
      const fix = l.cls === 'bad' || l.cls === 'warn';
      let html = '<div class="page">' +
        '<div class="status ' + l.cls + '" style="cursor:default"><span class="dot"></span><span class="txt">' + T.esc(l.text) + '</span></div>';
      if (fix) html += '<button class="btn" data-act="netFix">' + T.ic('gear') + 'תיקון</button>';
      html += '<div class="list">' +
        '<button class="row" data-act="netRun" data-k="run"><span class="ic-box">' + T.ic('power') + '</span><span class="grow"><span class="t1">הרשת פעילה בטלפון הזה</span>' +
        '<span class="t2">מקבל ומעביר הודעות גם כשהאפליקציה סגורה</span></span><span class="switch' + (s.run ? ' on' : '') + '"></span></button>' +
        '<div class="row" style="cursor:default"><span class="ic-box">' + T.ic('signal') + '</span><span class="grow"><span class="t1">טלפונים בסביבה עכשיו</span><span class="t2">בשתי הדקות האחרונות</span></span><b>' + (s.near || 0) + '</b></div>' +
        '<div class="row" style="cursor:default"><span class="ic-box">' + T.ic('checks') + '</span><span class="grow"><span class="t1">עדכון אחרון</span><span class="t2">' + T.esc(s.lastSync ? T.ago(s.lastSync) : 'עוד לא') + '</span></span><b>' + (s.syncs || 0) + '</b></div>' +
        '<div class="row" style="cursor:default"><span class="ic-box">' + T.ic('feed') + '</span><span class="grow"><span class="t1">הודעות שהטלפון שומר ומעביר</span></span><b>' + (s.count || 0) + '</b></div>' +
        '</div>';
      if (s.canAdvertise === false) html += '<div class="banner info">הטלפון הזה ישן מכדי להכריז על עצמו בבלוטות\'. הוא עדיין מוצא טלפונים אחרים ומחליף איתם הודעות, אבל רק כשהוא מתחיל את החיבור.</div>';
      html += '<button class="btn plain" data-act="go" data-v="guide">' + T.ic('shield') + 'בדיקת הגדרות הטלפון</button>' +
        '<button class="btn plain" data-act="netRestart">' + T.ic('power') + 'הפעלה מחדש של הרשת</button>' +
        '<button class="btn plain" data-act="go" data-v="how">' + T.ic('info') + 'איך זה עובד?</button></div>';
      return html;
    }
  };
  T.A.netFix = () => {
    const s = T.D.state || {}, e = T.D.env || {};
    if (!s.run) { T.A.netRun(); return; }
    if (e.btOn === false || s.status === 'btoff') { T.N.call('enableBt'); return; }
    T.R.go('guide');
  };
  T.A.netRun = () => {
    const on = !(T.D.state && T.D.state.run);
    const go = () => T.N.call(on ? 'requestPerms' : 'state').then(() => T.N.call('run', { on })).then((s) => { T.D.state = s; T.R.refresh(); });
    if (on) { go(); return; }
    T.confirm({ title: 'לכבות את הרשת בטלפון הזה?', text: 'הטלפון יפסיק לקבל ולהעביר הודעות עד שתדליקו שוב.', ok: 'כיבוי', danger: true }).then((y) => { if (y) go(); });
  };
  T.A.netRestart = () => T.N.call('restart').then(() => T.toast('הרשת מופעלת מחדש'));
})();
