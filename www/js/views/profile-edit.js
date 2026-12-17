/* Changing my name or shiur (goes to everyone like a message). */
(function () {
  'use strict';
  const T = window.T;
  T.V.profileEdit = {
    title: 'הפרופיל שלי',
    notabs: true,
    render: () => {
      const me = T.D.me();
      return '<div class="page">' +
        '<div class="field"><label for="pe-name">שם</label><input class="input" id="pe-name" maxlength="40" value="' + T.esc(me.n) + '"></div>' +
        '<div class="field"><label for="pe-shiur">שיעור / תפקיד</label><input class="input" id="pe-shiur" maxlength="40" value="' + T.esc(me.c) + '" data-enter="peSave"></div>' +
        '<button class="btn" data-act="peSave">שמירה</button></div>';
    }
  };
  T.A.peSave = () => {
    const name = T.$('#pe-name').value.trim(), shiur = T.$('#pe-shiur').value.trim();
    if (!name) { T.toast('צריך לכתוב שם'); return; }
    T.N.call('profile', { name, shiur }).then(() => T.D.loadView()).then(() => { T.toast('נשמר'); T.R.back(); }, () => T.toast('לא נשמר'));
  };
})();
