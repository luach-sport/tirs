/* The yeshiva's feed: what everyone posted, newest first. */
(function () {
  'use strict';
  const T = window.T;
  T.V.feed = {
    title: () => (T.D.view && T.D.view.netName) || "טיר'ס",
    tab: 'feed',
    render: () => {
      const v = T.D.view;
      let html = '<div class="page">' + T.statusStrip();
      if (v && v.banned) html += '<div class="banner">מנהל הרשת חסם את החשבון הזה. אפשר לקרוא, אבל לא לפרסם.</div>';
      else html += '<button class="btn gold" data-act="go" data-v="compose" data-k="compose">' + T.ic('plus') + 'פוסט חדש לכולם</button>';
      const posts = v ? v.posts : [];
      if (!posts.length) {
        html += '<div class="empty">' + T.ic('feed', 'big-i') + '<b>עוד אין פוסטים</b><span class="small">פוסטים של אחרים יופיעו כאן כשהטלפון שלך יפגוש טלפונים אחרים מהרשת.</span></div>';
      } else html += posts.map(T.postCard).join('');
      return html + '</div>';
    },
    mount: (root) => {
      T.loadImages(root);
      const v = T.D.view;
      if (v && v.posts.length) { T.prefs.markRead('feed', v.posts[0].t); T.R.chrome(); }
    }
  };
})();
