/* סטטוס: my status and the others' from the last 24 hours (new ones first, with a coloured ring). */
(function () {
  'use strict';
  const T = window.T;
  const ago = (items) => T.ago(items[items.length - 1].t);

  T.V.updates = {
    title: 'סטטוס',
    tab: 'updates',
    top: () => T.tabTop(),
    render: () => {
      const me = T.D.me(), mine = T.D.myStatuses();
      const others = T.D.otherStatuses().slice().sort((a, b) => b.items[b.items.length - 1].t - a.items[a.items.length - 1].t);
      const fresh = others.filter((s) => s.items.some((i) => !T.D.statusSeen(i.k)));
      const seen = others.filter((s) => fresh.indexOf(s) < 0);
      const row = (s, isSeen) => '<button class="wa-row" data-act="stOpen" data-a="' + s.a + '" data-k="st' + s.a + '"><span class="ring' + (isSeen ? ' seen' : '') + '">' + T.pic(T.D.person(s.a)) + '</span>' +
        '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(s.a)) + '</bdi></span><span class="sub">' + T.esc(ago(s.items)) + '</span></span></button>';
      let html = T.netBar() + '<div class="wa-list list-pad">' +
        '<button class="wa-row" data-act="' + (mine.length ? 'stMine' : 'stNewMenu') + '" data-k="st-me"><span style="position:relative;display:flex">' +
        (mine.length ? '<span class="ring">' + T.pic(me) + '</span>' : T.pic(me)) + '<span class="add-badge">' + T.ic('plus') + '</span></span>' +
        '<span class="body"><span class="name">הסטטוס שלי</span><span class="sub">' + (mine.length ? T.esc(T.plural(mine.length, 'עדכון אחד', 'עדכונים') + ' · ' + ago(mine)) : 'לחיצה להוספה. נעלם אחרי 24 שעות') + '</span></span></button>';
      if (fresh.length) html += '<div class="wa-head">עדכונים אחרונים</div>' + fresh.map((s) => row(s, false)).join('');
      if (seen.length) html += '<div class="wa-head">עדכונים שנצפו</div>' + seen.map((s) => row(s, true)).join('');
      if (!others.length) html += '<div class="empty">' + T.ic('status', 'big-i') + '<span class="small">כשבחורים יעלו סטטוס, הוא יופיע כאן ל-24 שעות.</span></div>';
      html += '</div>';
      if (!(T.D.view && T.D.view.banned)) {
        html += '<button class="fab second" data-act="stText" aria-label="סטטוס טקסט">' + T.ic('pencil') + '</button>' +
          '<button class="fab" data-act="stPhoto" aria-label="סטטוס עם תמונה">' + T.ic('camera') + '</button>';
      }
      return html;
    }
  };

  T.A.stOpen = (el) => {
    const a = el.getAttribute('data-a');
    const list = T.D.otherStatuses().map((s) => s.a);
    T.showStatuses(list, a);
  };
  T.A.stMine = () => T.showStatuses([T.D.view.me], T.D.view.me);
  T.A.stNewMenu = () => T.menu('סטטוס חדש', [
    { label: 'טקסט על רקע צבעוני', ic: 'pencil', act: () => T.A.stText() },
    { label: 'תמונה', ic: 'camera', act: () => T.A.stPhoto() }
  ]);
})();
