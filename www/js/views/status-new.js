/* A new status: text on a colour (the palette button changes it), or a picture with a caption. */
(function () {
  'use strict';
  const T = window.T;
  let bg = 0, pic = null;

  const send = (x, i, color) => T.N.call('status', { x, i: i || '', bg: color }).then(() => {
    T.closeSheet();
    T.toast('הסטטוס עלה. הוא יעבור לכולם ויימחק אחרי 24 שעות');
    T.D.loadView().then(() => T.R.refresh());
  }, (e) => T.toast('לא עלה: ' + (e && e.message ? e.message : e)));

  T.A.stText = () => {
    bg = Math.floor(Math.random() * T.ST_COLORS.length);
    T.sheet('');
    T.$('#layer').innerHTML = '<div class="st-write" id="stw" style="background:' + T.ST_COLORS[bg] + '">' +
      '<div class="row-top"><button class="icon" data-act="stCancel" aria-label="ביטול">' + T.ic('x') + '</button><span class="grow"></span>' +
      '<button class="icon" data-act="stColor" aria-label="צבע אחר">' + T.ic('palette') + '</button></div>' +
      '<textarea id="st-text" maxlength="500" placeholder="מה רוצים לשתף?"></textarea>' +
      '<div class="row-bottom"><span class="small" style="opacity:.8">נעלם אחרי 24 שעות</span><button class="go" data-act="stSendText" aria-label="העלאה">' + T.ic('send') + '</button></div></div>';
    setTimeout(() => { const t = T.$('#st-text'); if (t) t.focus(); }, 60);
  };
  T.A.stColor = () => { bg = (bg + 1) % T.ST_COLORS.length; T.$('#stw').style.background = T.ST_COLORS[bg]; };
  T.A.stCancel = () => T.closeSheet();
  T.A.stSendText = () => {
    const x = T.$('#st-text').value.trim();
    if (!x) { T.toast('צריך לכתוב משהו'); return; }
    send(x, '', bg);
  };

  T.A.stPhoto = () => T.pickImage().then((p) => {
    if (!p) return;
    pic = p;
    T.sheet('');
    T.$('#layer').innerHTML = '<div class="st-write" style="background:#000">' +
      '<div class="row-top"><button class="icon" data-act="stCancel" aria-label="ביטול">' + T.ic('x') + '</button></div>' +
      '<div class="preview"><img src="' + p.url + '" alt=""></div>' +
      '<div class="row-bottom"><input id="st-cap" maxlength="300" placeholder="הוספת כיתוב…" data-enter="stSendPhoto"><button class="go" data-act="stSendPhoto" aria-label="העלאה">' + T.ic('send') + '</button></div></div>';
  });
  T.A.stSendPhoto = () => send(T.$('#st-cap').value.trim(), pic.b64, 0);
})();
