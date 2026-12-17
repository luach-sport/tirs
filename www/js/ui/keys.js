/* Keypad phones (Xiaomi Qin and others): the arrows move between buttons and fields, OK/Enter presses.
   Everything that can be pressed is a real <button>, <input> or <textarea>, so it works with touch too. */
(function () {
  'use strict';
  const T = window.T;
  const SEL = 'button:not([disabled]), input:not([type=hidden]):not([type=file]), textarea, select, [tabindex="0"]';
  const visible = (el) => !!(el.offsetWidth || el.offsetHeight || el.getClientRects().length);
  const scope = () => { const s = T.$('#layer .sheet'); return s || document; };
  const all = () => T.$$(SEL, scope()).filter(visible);

  const move = (dir) => {
    const list = all();
    if (!list.length) return;
    let i = list.indexOf(document.activeElement);
    i = i < 0 ? (dir > 0 ? 0 : list.length - 1) : Math.max(0, Math.min(list.length - 1, i + dir));
    const el = list[i];
    el.focus();
    try { el.scrollIntoView({ block: 'nearest' }); } catch (e) { el.scrollIntoView(false); }
  };

  T.keys = {
    /** After a new screen: focus its first control, only when the keypad is being used. */
    first: () => {
      if (!document.documentElement.classList.contains('kbd')) return;
      setTimeout(() => {
        const list = all().filter((el) => !el.closest('#top') && !el.closest('#tabs'));
        if (list[0]) list[0].focus();
      }, 30);
    }
  };

  document.addEventListener('keydown', (e) => {
    const k = e.key;
    const arrows = { ArrowDown: 1, ArrowUp: -1, ArrowLeft: 1, ArrowRight: -1 };
    if (!(k in arrows) && k !== 'Enter' && k !== 'Escape' && k !== 'Backspace' && k !== 'GoBack') return;
    const a = document.activeElement;
    const typing = a && (a.tagName === 'INPUT' || a.tagName === 'TEXTAREA' || a.isContentEditable);
    if (typing && k === 'Backspace') return; // deleting text: always the field's own
    document.documentElement.classList.add('kbd');
    if (k === 'Escape' || k === 'GoBack' || (k === 'Backspace' && !typing)) { if (T.R.back()) e.preventDefault(); return; }
    if (k === 'Enter') {
      if (a && a.tagName === 'TEXTAREA') return; // new line
      if (a && a.tagName === 'INPUT') { const next = a.getAttribute('data-enter'); if (next && T.A[next]) { e.preventDefault(); T.A[next](a, e); } else { e.preventDefault(); move(1); } return; }
      if (a && a.getAttribute('tabindex') === '0' && a.getAttribute('data-act')) { e.preventDefault(); a.click(); }
      return; // buttons press themselves
    }
    if (typing) {
      // inside text: left/right move the cursor; up/down leave the field only at its edges
      if (k === 'ArrowLeft' || k === 'ArrowRight') return;
      if (a.tagName === 'TEXTAREA') {
        const atStart = a.selectionStart === 0, atEnd = a.selectionEnd === a.value.length;
        if ((k === 'ArrowUp' && !atStart) || (k === 'ArrowDown' && !atEnd)) return;
      }
    }
    e.preventDefault();
    move(arrows[k]);
  });
  document.addEventListener('touchstart', () => document.documentElement.classList.remove('kbd'), { passive: true });
})();
