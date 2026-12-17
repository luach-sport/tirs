/* Tapping a message: reply, copy, delete for everyone. */
(function () {
  'use strict';
  const T = window.T;
  T.A.msgMenu = (el) => {
    if (T.justSwiped && T.justSwiped()) return; // that was a swipe to answer, not a tap
    const m = T.chatItem(el.getAttribute('data-k'));
    if (!m || m.del) return;
    const id = T.R.cur().p.id, items = [];
    if (T.$('#chat-text')) items.push({ label: 'תשובה', ic: 'reply', act: () => T.chatReply({ k: m.k, a: m.a, x: m.x, img: m.img }) });
    if (m.x) items.push({ label: 'העתקה', ic: 'copy', act: () => copy(m.x) });
    if (m.mine && m.x && T.$('#chat-text')) items.push({ label: 'עריכה', ic: 'pencil', act: () => T.chatEdit(m) });
    if (!m.mine && id !== m.a) items.push({ label: T.pre('הודעה פרטית ל', T.D.name(m.a)), ic: 'chat', act: () => T.R.go('chat', { id: m.a }) });
    if (m.mine || (T.D.isAdmin() && id === 'main')) {
      items.push({ label: m.mine ? 'מחיקה אצל כולם' : 'מחיקה (מנהל)', ic: 'trash', danger: true, act: () => {
        T.confirm({ title: 'למחוק את ההודעה?', text: 'היא תימחק אצל כל מי שבטווח, ואצל האחרים כשהמחיקה תגיע אליהם.', ok: 'מחיקה', danger: true })
          .then((y) => { if (y) T.N.call('del', { k: m.k }).then(() => T.R.refresh(), () => T.toast('לא הצלחתי למחוק')); });
      } });
    }
    const when = T.dayName(m.t) + ' ' + T.clock(m.t) + (m.mine && id.indexOf('g:') < 0 && id !== 'main' ? (m.read ? ' · נקרא' : m.got ? ' · נמסר' : ' · בדרך') : '');
    T.menu(when, items);
  };
  const copy = (text) => {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(text).then(() => T.toast('הועתק')); return; }
    } catch (e) { /* older WebViews */ }
    const ta = document.createElement('textarea');
    ta.value = text; document.body.appendChild(ta); ta.select();
    try { document.execCommand('copy'); T.toast('הועתק'); } catch (e) { T.toast('לא הצלחתי להעתיק'); }
    document.body.removeChild(ta);
  };
})();
