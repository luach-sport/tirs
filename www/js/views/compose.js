/* Writing a post for everyone: text, and a picture if wanted. */
(function () {
  'use strict';
  const T = window.T;
  let pic = null;
  T.V.compose = {
    title: 'פוסט חדש',
    notabs: true,
    render: () => {
      pic = null;
      return '<div class="page">' +
        '<div class="field"><label for="c-text">מה רוצים להגיד לכולם?</label><textarea class="input" id="c-text" maxlength="2000" rows="5" placeholder="כותבים כאן…"></textarea></div>' +
        '<div id="c-pic"></div>' +
        '<button class="btn plain" data-act="cPic">' + T.ic('image') + 'הוספת תמונה</button>' +
        '<button class="btn" data-act="cSend">' + T.ic('send') + 'פרסום</button>' +
        '<p class="hint">הפוסט יעבור לכל מי שבסביבה, ומהם הלאה לשאר הישיבה. תמונות עוברות לאט יותר מטקסט.</p>' +
        '</div>';
    },
    mount: () => { if (!document.documentElement.classList.contains('kbd')) setTimeout(() => { const t = T.$('#c-text'); if (t) t.focus(); }, 80); }
  };

  const showPic = () => {
    const box = T.$('#c-pic');
    box.innerHTML = pic ? '<div class="compose-img"><img src="' + pic.url + '" alt="התמונה שנבחרה"><button class="btn small danger x" data-act="cNoPic">' + T.ic('x') + 'הסרה</button></div>' : '';
  };
  T.A.cPic = () => T.pickImage().then((p) => { if (p) { pic = p; showPic(); } });
  T.A.cNoPic = () => { pic = null; showPic(); };
  T.A.cSend = (el) => {
    const x = T.$('#c-text').value.trim();
    if (!x && !pic) { T.toast('צריך לכתוב משהו או לבחור תמונה'); return; }
    el.disabled = true;
    T.N.call('post', { x, i: pic ? pic.b64 : '' }).then(() => {
      T.toast('פורסם! יעבור לכולם דרך הטלפונים בסביבה');
      T.D.loadView().then(() => T.R.back());
    }, (e) => { el.disabled = false; T.toast('לא הצלחתי לפרסם: ' + (e && e.message ? e.message : e)); });
  };
})();
