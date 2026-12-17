/* Watching statuses full screen: bars on top, 5 seconds each, tap left for the next and right for the previous. */
(function () {
  'use strict';
  const T = window.T;
  let order = [], ai = 0, ii = 0, timer = null, watched = [];
  T.ST_COLORS = ['#1F4E8C', '#2E7D5B', '#8C3B1F', '#6B3F8C', '#B5651D', '#1F7A8C', '#8C1F4E', '#3B3B3B'];

  const itemsOf = (a) => {
    if (a === T.D.view.me) return T.D.myStatuses();
    const s = T.D.otherStatuses().filter((x) => x.a === a)[0];
    return s ? s.items : [];
  };

  const show = () => {
    clearTimeout(timer);
    const a = order[ai], items = itemsOf(a), it = items[ii];
    if (!it) { T.closeSheet(); return; }
    T.D.markStatusSeen(it.k);
    const mine = a === T.D.view.me;
    if (!mine && watched.indexOf(it.k) < 0) watched.push(it.k);
    const views = mine ? (it.views || []) : null;
    const stage = it.img ? '<img id="st-img" alt="">' : '<div class="txt" dir="auto">' + T.esc(it.x) + '</div>';
    T.$('#layer').innerHTML = '<div class="viewer-st" style="background:' + (it.img ? '#000' : T.ST_COLORS[it.bg % T.ST_COLORS.length]) + '">' +
      '<div class="bars">' + items.map((x, i) => '<span class="' + (i < ii ? 'done' : i === ii ? 'now' : '') + '"><i></i></span>').join('') + '</div>' +
      '<div class="head"><button data-act="stClose" aria-label="סגירה">' + T.ic('back') + '</button>' + T.pic(T.D.person(a), 's') +
      '<span class="t"><b><bdi>' + T.esc(mine ? 'הסטטוס שלי' : T.D.name(a)) + '</bdi></b><span>' + T.esc(T.ago(it.t)) + '</span></span>' +
      (mine ? '<button data-act="stDel" aria-label="מחיקה">' + T.ic('trash') + '</button>' : '<button data-act="stReply" aria-label="תשובה בפרטי">' + T.ic('reply') + '</button>') + '</div>' +
      '<div class="stage">' + stage + '<button class="tap prev" data-act="stPrev" aria-label="הקודם"></button><button class="tap next" data-act="stNext" aria-label="הבא"></button></div>' +
      (it.img && it.x ? '<div class="cap" dir="auto">' + T.esc(it.x) + '</div>' : '') +
      (views ? '<button class="views" data-act="stViews">' + T.ic('eye') + (views.length ? T.plural(views.length, 'צפייה אחת', 'צפיות') : 'עוד אין צפיות') + '</button>' : '') + '</div>';
    T.loadPhotos(T.$('#layer'));
    if (it.img) T.D.image(it.k).then((u) => { const im = T.$('#st-img'); if (im && u) im.src = u; });
    timer = setTimeout(next, 5000);
    if (document.documentElement.classList.contains('kbd')) { const b = T.$('#layer .tap.next'); if (b) b.focus(); }
  };

  const next = () => {
    const items = itemsOf(order[ai]);
    if (ii + 1 < items.length) ii++;
    else if (ai + 1 < order.length) { ai++; ii = 0; }
    else { T.closeSheet(); return; }
    show();
  };
  const prev = () => {
    if (ii > 0) ii--;
    else if (ai > 0) { ai--; ii = Math.max(0, itemsOf(order[ai]).length - 1); }
    show();
  };

  /** list: the people whose statuses to go through; start: whom to begin with (from their first new one). */
  T.showStatuses = (list, start) => {
    order = list;
    ai = Math.max(0, list.indexOf(start));
    const items = itemsOf(order[ai]);
    ii = Math.max(0, items.findIndex ? items.findIndex((i) => !T.D.statusSeen(i.k)) : 0);
    watched = [];
    T.sheet('', () => {
      clearTimeout(timer);
      if (watched.length) T.N.call('statusSeen', { keys: watched }); // the authors see that I watched (only them)
      watched = [];
      T.R.refresh();
    });
    show();
  };

  /** Who watched my status, newest first. */
  T.A.stViews = () => {
    clearTimeout(timer);
    const it = itemsOf(order[ai])[ii];
    const vs = (it.views || []).slice().sort((x, y) => y.t - x.t);
    const list = vs.length ? vs.map((v) => '<div class="wa-row" style="cursor:default;min-height:56px">' + T.pic(T.D.person(v.u), 's') +
      '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(v.u)) + '</bdi></span><span class="sub">' + T.esc(T.ago(v.t)) + '</span></span></div>').join('')
      : '<p class="small muted">עוד אף אחד לא צפה. צפיות מגיעות בבלוטות\' כמו הודעות, אז הן יכולות להגיע באיחור.</p>';
    T.sheet('<h2>' + T.ic('eye') + ' ' + (vs.length ? T.plural(vs.length, 'צפייה אחת', 'צפיות') : 'צפיות') + '</h2><div class="wa-list" style="max-height:55vh;overflow-y:auto;border-radius:12px">' + list + '</div>' +
      '<button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.A.sheetNo = () => T.closeSheet();
  };

  T.A.stNext = next;
  T.A.stPrev = prev;
  T.A.stClose = () => T.closeSheet();
  T.A.stReply = () => { const a = order[ai]; T.closeSheet(); T.R.go('chat', { id: a }); };
  T.A.stDel = () => {
    clearTimeout(timer);
    const it = itemsOf(order[ai])[ii];
    T.closeSheet();
    T.confirm({ title: 'למחוק את הסטטוס?', text: 'הוא יימחק גם אצל מי שכבר קיבל אותו, כשהמחיקה תגיע אליו.', ok: 'מחיקה', danger: true })
      .then((y) => { if (y) T.N.call('del', { k: it.k }).then(() => T.D.loadView()).then(() => T.R.refresh()); });
  };
})();
