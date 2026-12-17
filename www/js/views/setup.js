/* Name, shiur, and the code (joining) or the yeshiva's name (opening a network). */
(function () {
  'use strict';
  const T = window.T;
  T.V.setup = {
    title: (p) => (p.mode === 'create' ? 'פתיחת רשת חדשה' : 'הצטרפות לרשת'),
    notabs: true,
    render: (p) => {
      const create = p.mode === 'create';
      return '<div class="page">' +
        (create ? '<p class="muted">מי שפותח את הרשת הוא המנהל: הוא מקבל את הקוד שמחלקים לבחורים, ויכול למחוק פוסטים ולחסום.</p>'
          : '<p class="muted">מקלידים את 12 הספרות שקיבלתם ממנהל הרשת.</p>') +
        (create ? '<div class="field"><label for="f-net">שם הישיבה</label><input class="input" id="f-net" maxlength="60" placeholder="לדוגמה: ישיבת אור התורה"></div>'
          : '<div class="field"><label for="f-code">קוד הצטרפות</label><input class="input code" id="f-code" type="tel" inputmode="numeric" maxlength="16" placeholder="0000-0000-0000" autocomplete="off"></div>') +
        '<div class="field"><label for="f-name">השם שלך</label><input class="input" id="f-name" maxlength="40" placeholder="שם ושם משפחה"></div>' +
        '<div class="field"><label for="f-shiur">שיעור / תפקיד</label><input class="input" id="f-shiur" maxlength="40" placeholder="לדוגמה: שיעור ב" data-enter="setupGo"></div>' +
        '<div class="error hidden" id="f-err" role="alert"></div>' +
        '<button class="btn" data-act="setupGo">' + (create ? 'פתיחת הרשת' : 'הצטרפות') + '</button>' +
        '</div>';
    }
  };

  const err = (t) => { const e = T.$('#f-err'); e.textContent = t; e.classList.remove('hidden'); };

  T.A.setupGo = (el) => {
    const p = T.R.cur().p, create = p.mode === 'create';
    const name = T.$('#f-name').value.trim(), shiur = T.$('#f-shiur').value.trim();
    if (!name) { err('צריך לכתוב שם'); T.$('#f-name').focus(); return; }
    let args;
    if (create) {
      const netName = T.$('#f-net').value.trim();
      if (!netName) { err('צריך לכתוב את שם הישיבה'); T.$('#f-net').focus(); return; }
      args = { netName, name, shiur };
    } else {
      const code = T.$('#f-code').value.replace(/[^0-9]/g, '');
      if (code.length !== 12) { err('הקוד צריך להיות 12 ספרות'); T.$('#f-code').focus(); return; }
      args = { code, name, shiur };
    }
    const btn = T.$('[data-act="setupGo"].btn');
    btn.disabled = true;
    T.N.call(create ? 'create' : 'join', args).then((s) => {
      T.D.state = s;
      return T.D.loadAll();
    }).then(() => {
      T.R.go('guide', { first: true }, { root: true });
    }, (e) => {
      btn.disabled = false;
      err('משהו לא הצליח: ' + (e && e.message ? e.message : e));
    });
  };
})();
