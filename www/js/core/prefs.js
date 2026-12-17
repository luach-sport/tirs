/* What this phone remembers for the screens only (theme, what was already read). The messages live in Android. */
(function () {
  'use strict';
  const T = window.T;
  const get = (k, d) => { try { const v = localStorage.getItem('tirs.' + k); return v == null ? d : JSON.parse(v); } catch (e) { return d; } };
  const set = (k, v) => { try { localStorage.setItem('tirs.' + k, JSON.stringify(v)); } catch (e) { /* full or blocked */ } };
  T.prefs = {
    get, set,
    theme: () => { try { return localStorage.getItem('tirs.theme') || 'system'; } catch (e) { return 'system'; } },
    setTheme: (t) => {
      try { localStorage.setItem('tirs.theme', t); } catch (e) { /* ignore */ }
      if (t === 'system') t = window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
      document.documentElement.setAttribute('data-theme', t);
    },
    big: () => { try { return localStorage.getItem('tirs.big') === '1'; } catch (e) { return false; } },
    setBig: (on) => {
      try { localStorage.setItem('tirs.big', on ? '1' : '0'); } catch (e) { /* ignore */ }
      document.documentElement.classList.toggle('big', !!on);
    },
    /** The time of the last message I saw in each conversation ("feed" for the feed). */
    readAt: (k) => get('read.' + k, 0),
    markRead: (k, t) => { if (t > get('read.' + k, 0)) set('read.' + k, t); }
  };
})();
