/* Everyone in the network (as far as this phone knows). Also the "who to write to" picker. */
(function () {
  'use strict';
  const T = window.T;
  let filter = '';
  const list = (p) => {
    const v = T.D.view;
    if (!v) return [];
    const admin = v.amAdmin;
    return v.people.filter((x) => (admin || !x.ban) && !(p.pick && x.me) && (!filter || (x.n + ' ' + x.c).indexOf(filter) >= 0))
      .sort((a, b) => (b.me - a.me) || (b.adm - a.adm) || a.n.localeCompare(b.n, 'he'));
  };
  const rows = (p) => {
    const l = list(p);
    if (!l.length) return '<div class="empty">' + T.ic('people', 'big-i') + '<span class="small">' + (filter ? 'לא נמצא אף אחד' : 'עוד לא פגשת אף אחד מהרשת. כשהטלפון יפגוש טלפונים אחרים, הבחורים יופיעו כאן.') + '</span></div>';
    return '<div class="list">' + l.map((x) => '<button class="row" data-act="' + (p.pick ? 'pickPerson' : 'go') + '" data-v="person" data-p=\'' + JSON.stringify({ id: x.id }) + '\' data-id="' + x.id + '" data-k="p' + x.id + '">' +
      T.avatar(x) + '<span class="grow"><span class="t1"><bdi>' + T.esc(x.n || 'בלי שם') + '</bdi>' + (x.me ? ' <span class="tag">אני</span>' : '') +
      (x.adm ? ' <span class="tag gold">מנהל</span>' : '') + (x.ban ? ' <span class="tag red">חסום</span>' : '') + '</span>' +
      '<span class="t2">' + T.esc(x.c || '') + '</span></span><span class="side">' + T.esc(x.me ? '' : T.ago(x.t)) + '</span></button>').join('') + '</div>';
  };
  T.V.people = {
    title: (p) => (p.pick ? 'למי לשלוח?' : 'אנשים ברשת'),
    tab: 'people',
    render: (p) => {
      const n = T.D.view ? T.D.view.people.filter((x) => !x.ban).length : 0;
      return '<div class="page"><input class="input search" id="ppl-q" type="search" placeholder="חיפוש לפי שם או שיעור" value="' + T.esc(filter) + '">' +
        (p.pick ? '' : '<p class="small muted">' + n + ' בחורים שהטלפון שלך מכיר</p>') +
        '<div id="ppl-list">' + rows(p) + '</div></div>';
    },
    mount: (root, p) => {
      const q = T.$('#ppl-q', root);
      q.addEventListener('input', () => { filter = q.value.trim(); T.$('#ppl-list', root).innerHTML = rows(p); });
    }
  };
  T.A.pickPerson = (el) => T.R.go('chat', { with: el.getAttribute('data-id') }, { replace: true });
})();
