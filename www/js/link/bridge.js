/* The door to the Android side (MeshPlugin.java). In a browser (tests, screenshots) T.sim plays Android's part. */
(function () {
  'use strict';
  const T = window.T;
  const cap = window.TirsCap;
  T.isNative = () => !!(cap && cap.Capacitor && cap.Capacitor.isNativePlatform && cap.Capacitor.isNativePlatform());
  const plugin = T.isNative() ? cap.registerPlugin('Tirs') : null;
  const listeners = {};

  T.N = {
    call: (method, args) => {
      if (plugin) return plugin[method](args || {});
      return new Promise((resolve, reject) => {
        setTimeout(() => { try { resolve(T.sim.call(method, args || {})); } catch (e) { reject(e); } }, 30);
      });
    },
    on: (event, cb) => {
      if (plugin) { plugin.addListener(event, cb); return; }
      (listeners[event] = listeners[event] || []).push(cb);
    },
    emit: (event, data) => (listeners[event] || []).forEach((cb) => { try { cb(data); } catch (e) { console.warn(e); } })
  };

  /** The phone's back button and coming back to the app. */
  T.onBack = (cb) => { if (cap && cap.App && T.isNative()) cap.App.addListener('backButton', cb); };
  T.onResume = (cb) => {
    if (cap && cap.App && T.isNative()) cap.App.addListener('resume', cb);
    document.addEventListener('visibilitychange', () => { if (!document.hidden) cb(); });
  };
  T.exitApp = () => { if (cap && cap.App && T.isNative()) cap.App.minimizeApp ? cap.App.minimizeApp() : cap.App.exitApp(); };
})();
