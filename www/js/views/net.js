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
      const peers = (s.peers || []).slice().sort((a, b) => b.seen - a.seen);
      if (peers.length) {
        html += '<div class="section-title">טלפונים שנראו בחצי השעה האחרונה</div><div class="list">' + peers.map((p) => {
          const who = p.u ? T.D.name(p.u) : 'טלפון ' + p.node.replace('?', '').slice(-5);
          const fresh = Date.now() - p.seen < 120000;
          const line = (p.ok ? 'החלפנו הודעות ' + T.ago(p.ok) : 'עוד לא החלפנו הודעות') + (p.err && (!p.ok || p.err) ? ' · ' + errText(p.err) : '');
          return '<div class="row" style="cursor:default"><span class="ic-box" style="' + (fresh ? 'background:var(--green-soft);color:var(--green)' : '') + '">' + T.ic('signal') + '</span>' +
            '<span class="grow"><span class="t1"><bdi>' + T.esc(who) + '</bdi></span><span class="t2">' + T.esc(line) + '</span></span>' +
            '<span class="side">' + T.esc(fresh ? 'בסביבה' : T.ago(p.seen)) + (p.rssi ? '<span>' + signal(p.rssi) + '</span>' : '') + '</span></div>';
        }).join('') + '</div>';
      }
      if (s.canAdvertise === false) html += '<div class="banner info">הטלפון הזה ישן מכדי להכריז על עצמו בבלוטות\'. הוא עדיין מוצא טלפונים אחרים ומחליף איתם הודעות, אבל רק כשהוא מתחיל את החיבור.</div>';
      html += '<button class="btn plain" data-act="go" data-v="guide">' + T.ic('shield') + 'בדיקת הגדרות הטלפון</button>' +
        '<button class="btn plain" data-act="netRestart">' + T.ic('power') + 'הפעלה מחדש של הרשת</button>' +
        '<button class="btn plain" data-act="go" data-v="how">' + T.ic('info') + 'איך זה עובד?</button></div>';
      return html;
    }
  };
  /** Bluetooth signal strength in words (dBm). */
  const signal = (r) => (r > -65 ? 'קליטה חזקה' : r > -80 ? 'קליטה בינונית' : 'קליטה חלשה');
  /** The technical reason of a failed meeting, in simple words. */
  const errText = (e) => {
    if (!e) return '';
    if (e.indexOf('wrong code') >= 0) return 'קוד רשת אחר';
    if (e.indexOf('banned') >= 0) return 'חסום';
    if (e.indexOf('slow connect') >= 0 || e.indexOf('disconnected') >= 0 || e.indexOf('connect') >= 0) return 'החיבור נקטע, ננסה שוב';
    if (e.indexOf('timeout') >= 0) return 'לקח יותר מדי זמן, ממשיכים בפעם הבאה';
    if (e.indexOf('service') >= 0 || e.indexOf('chars') >= 0) return 'הטלפון השני לא מוכן, ננסה שוב';
    return 'ננסה שוב';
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
