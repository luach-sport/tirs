/* צ'אטים: the yeshiva's chat (pinned), groups and private chats, newest first – like any chat app. */
(function () {
  'use strict';
  const T = window.T;

  T.tabTop = () => T.netDot() + '<button class="tb" data-act="topMenu" aria-label="תפריט">' + T.ic('more') + '</button>';
  T.A.topMenu = () => T.menu('', [
    { label: 'קבוצה חדשה', ic: 'group', act: () => T.R.go('newGroup') },
    { label: 'הזמנת חברים', ic: 'share', act: () => T.R.go('invite') },
    { label: 'מצב הרשת', ic: 'signal', act: () => T.R.go('net') },
    { label: 'הגדרות', ic: 'gear', act: () => T.R.go('settings', {}, { root: true }) }
  ]);

  /** "אני: ✓✓ טקסט" / "משה: טקסט" / "📷 תמונה" / "🚫 ההודעה נמחקה" */
  T.preview = (c, isGroup) => {
    if (!c.t) return '<span>' + (isGroup ? 'קבוצה חדשה. אפשר לכתוב' : 'עוד אין הודעות') + '</span>';
    let who = '';
    if (c.mine) who = isGroup ? 'אני: ' : '';
    else if (isGroup) who = T.D.name(c.from) + ': ';
    const ticks = c.mine && !isGroup ? T.ticks(c) : '';
    const body = c.del ? '🚫 ההודעה נמחקה' : (c.img ? '📷 ' : '') + (c.x || (c.img ? 'תמונה' : ''));
    return ticks + '<span dir="auto" style="overflow:hidden;text-overflow:ellipsis">' + T.esc(who + body) + '</span>';
  };

  T.chatTime = (t) => {
    if (!t) return '';
    const d = T.dayName(t);
    return d === 'היום' ? T.clock(t) : d;
  };

  T.V.chats = {
    title: "טיר'ס",
    tab: 'chats',
    top: () => T.tabTop(),
    render: () => {
      const v = T.D.view;
      let html = T.updBanner() + T.netBar();
      if (v && v.banned) html += '<div class="banner" style="margin:8px">מנהל הרשת חסם את החשבון הזה. אפשר לקרוא, אבל לא לשלוח.</div>';
      html += '<div class="wa-list list-pad">' + T.D.chats().map((c) => {
        const group = !!c.group || !!c.main;
        return '<button class="wa-row' + (c.unread ? ' unread' : '') + '" data-act="openChat" data-id="' + T.esc(c.id) + '" data-k="c' + T.esc(c.id) + '">' +
          T.chatPic(c.id) + '<span class="body"><span class="line1"><span class="name"><bdi>' + T.esc(T.D.chatTitle(c.id)) + '</bdi></span><span class="time">' + T.esc(T.chatTime(c.t)) + '</span></span>' +
          '<span class="line2"><span class="prev">' + T.preview(c, group) + '</span>' +
          (c.main ? T.ic('pin', 'pin') : '') + (c.at && c.unread ? '<span class="count" title="תייגו אותך">@</span>' : '') + (c.unread ? '<span class="count">' + (c.unread > 99 ? '99+' : c.unread) + '</span>' : '') + '</span></span></button>';
      }).join('') + '</div>';
      if (!(v && v.banned)) html += '<button class="fab" data-act="go" data-v="contacts" data-p=\'{"pick":true}\' aria-label="צ\'אט חדש">' + T.ic('chat') + '</button>';
      return html;
    }
  };
  T.A.openChat = (el) => T.R.go('chat', { id: el.getAttribute('data-id') });
})();
