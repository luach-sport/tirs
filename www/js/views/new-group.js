/* קבוצה חדשה: pick members, then a name. */
(function () {
  'use strict';
  const T = window.T;
  let chosen = [];

  T.V.newGroup = {
    title: 'קבוצה חדשה',
    notabs: true,
    render: (p) => {
      if (!p.keep) chosen = [];
      const l = T.D.people().filter((x) => !x.me && !x.ban).sort((a, b) => a.n.localeCompare(b.n, 'he'));
      return '<div style="padding:10px;background:var(--surface);display:flex;flex-direction:column;gap:8px">' +
        '<div class="field"><label for="ng-name">שם הקבוצה</label><input class="input" id="ng-name" maxlength="50" placeholder="לדוגמה: שיעור ב, חברותא, חדר 12"></div>' +
        '<span class="small muted" id="ng-count">' + countText() + '</span></div>' +
        '<div class="wa-list list-pad">' + (l.length ? l.map((x) => '<button class="wa-row' + (chosen.indexOf(x.id) >= 0 ? ' on' : '') + '" data-act="ngToggle" data-id="' + x.id + '" data-k="ng' + x.id + '">' + T.pic(x) +
          '<span class="body"><span class="name"><bdi>' + T.esc(x.n) + '</bdi></span><span class="sub">' + T.esc(x.c || '') + '</span></span><span class="chk">' + T.ic('check') + '</span></button>').join('')
          : '<div class="empty"><span class="small">עוד אין אנשים ברשת שאפשר להוסיף.</span></div>') + '</div>' +
        '<button class="fab" style="bottom:14px" data-act="ngCreate" aria-label="יצירת הקבוצה">' + T.ic('check') + '</button>';
    }
  };
  const countText = () => (chosen.length ? T.plural(chosen.length, 'נבחר משתתף אחד', 'משתתפים נבחרו') : 'בוחרים מי בקבוצה');
  T.A.ngToggle = (el) => {
    const id = el.getAttribute('data-id'), i = chosen.indexOf(id);
    if (i >= 0) chosen.splice(i, 1); else chosen.push(id);
    el.classList.toggle('on', i < 0);
    T.$('#ng-count').textContent = countText();
  };
  T.A.ngCreate = (el) => {
    const name = T.$('#ng-name').value.trim();
    if (!name) { T.toast('צריך לתת שם לקבוצה'); T.$('#ng-name').focus(); return; }
    if (!chosen.length) { T.toast('צריך לבחור לפחות משתתף אחד'); return; }
    el.disabled = true;
    T.N.call('createGroup', { name, members: chosen }).then((r) => T.D.loadView().then(() => {
      T.toast('הקבוצה נוצרה');
      T.R.go('chat', { id: r.chat }, { replace: true });
    }), (e) => { el.disabled = false; T.toast('לא נוצרה: ' + (e && e.message ? e.message : e)); });
  };
  T.ngSetChosen = (ids) => { chosen = ids.slice(); };
})();
