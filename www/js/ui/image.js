/* Choosing a picture: made small (Bluetooth is slow) – up to 720px, JPEG, under ~75KB. */
(function () {
  'use strict';
  const T = window.T;
  const MAX_B64 = 60000; // ~45KB picture: Bluetooth is slow, smaller = arrives sooner

  const shrink = (img) => {
    let side = 640, q = 0.55, out = '';
    for (let tries = 0; tries < 8; tries++) {
      const k = Math.min(1, side / Math.max(img.naturalWidth, img.naturalHeight));
      const c = document.createElement('canvas');
      c.width = Math.max(1, Math.round(img.naturalWidth * k));
      c.height = Math.max(1, Math.round(img.naturalHeight * k));
      const g = c.getContext('2d');
      g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
      g.drawImage(img, 0, 0, c.width, c.height);
      out = c.toDataURL('image/jpeg', q).split(',')[1];
      if (out.length <= MAX_B64) return out;
      if (q > 0.42) q -= 0.1; else side = Math.round(side * 0.8);
    }
    return out.length <= MAX_B64 ? out : '';
  };

  /** A profile photo: the middle square, 192px, under ~11KB (it goes to everyone). */
  const square = (img) => {
    const side = Math.min(img.naturalWidth, img.naturalHeight);
    let size = 160, q = 0.65, out = '';
    for (let t = 0; t < 6; t++) {
      const c = document.createElement('canvas');
      c.width = c.height = size;
      const g = c.getContext('2d');
      g.fillStyle = '#fff'; g.fillRect(0, 0, size, size);
      g.drawImage(img, (img.naturalWidth - side) / 2, (img.naturalHeight - side) / 2, side, side, 0, 0, size, size);
      out = c.toDataURL('image/jpeg', q).split(',')[1];
      if (out.length <= 10000) return out;
      if (q > 0.45) q -= 0.1; else size = Math.round(size * 0.8);
    }
    return out.length <= 10000 ? out : '';
  };

  /** Opens the phone's picture chooser. Resolves {b64, url} or null. */
  T.pickImage = (asPhoto) => new Promise((resolve) => {
    const inp = document.createElement('input');
    inp.type = 'file';
    inp.accept = 'image/*';
    inp.style.display = 'none';
    document.body.appendChild(inp);
    inp.onchange = () => {
      const f = inp.files && inp.files[0];
      document.body.removeChild(inp);
      if (!f) { resolve(null); return; }
      const r = new FileReader();
      r.onload = () => {
        const img = new Image();
        img.onload = () => {
          const b64 = asPhoto ? square(img) : shrink(img);
          if (!b64) { T.toast('התמונה גדולה מדי'); resolve(null); return; }
          resolve({ b64, url: 'data:image/jpeg;base64,' + b64 });
        };
        img.onerror = () => { T.toast('לא הצלחתי לפתוח את התמונה'); resolve(null); };
        img.src = r.result;
      };
      r.readAsDataURL(f);
    };
    inp.click();
  });
})();
