/* Round pictures: a person's photo (loaded when shown) or initials; the yeshiva; a group. */
(function () {
  'use strict';
  const T = window.T;

  /** p: a person {id, n, ph}. size: '', 's' or 'xl'. */
  T.pic = (p, size) => {
    p = p || {};
    return '<span class="pic' + (size ? ' ' + size : '') + '" style="background-color:' + T.color(p.id) + '"' + (p.ph ? ' data-ph="' + T.esc(p.ph) + '"' : '') +
      ' aria-hidden="true">' + T.esc(T.initials(p.n)) + '</span>';
  };

  /** The picture of a chat: the yeshiva's icon, a group icon, or the person. */
  T.chatPic = (id, size) => {
    if (id === 'main') return '<span class="pic' + (size ? ' ' + size : '') + '" style="background:#1F4E8C url(icon.png) center/cover" aria-hidden="true"></span>';
    if (id.indexOf('g:') === 0) return '<span class="pic' + (size ? ' ' + size : '') + '" style="background-color:' + T.color(id) + '" aria-hidden="true">' + T.ic('group') + '</span>';
    return T.pic(T.D.person(id), size);
  };

  /** Fills in the photos of the pictures on the screen. */
  T.loadPhotos = (root) => {
    T.$$('[data-ph]', root).forEach((el) => {
      const k = el.getAttribute('data-ph');
      if (el.getAttribute('data-ph-done') === k) return;
      T.D.image(k).then((url) => {
        if (!url) return;
        el.style.backgroundImage = 'url(' + url + ')';
        el.classList.add('has-photo');
        el.setAttribute('data-ph-done', k);
      });
    });
  };
})();
