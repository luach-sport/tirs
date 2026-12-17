/* My profile: photo, name, "about", shiur (goes to everyone like a message). */
(function () {
  'use strict';
  const T = window.T;
  let photo = null; // null = keep, '' = remove, else Base64

  T.V.profileEdit = {
    title: 'פרופיל',
    notabs: true,
    render: () => {
      const me = T.D.me();
      photo = null;
      return '<div class="info-top"><button data-act="pephoto" style="border:0;background:transparent;position:relative;cursor:pointer;padding:0" aria-label="החלפת תמונה">' +
        '<span id="pe-pic">' + T.pic(me, 'xl') + '</span><span class="add-badge" style="width:36px;height:36px;bottom:2px;left:2px">' + T.ic('camera') + '</span></button>' +
        '<span class="small muted">התמונה עוברת לכולם ברשת</span></div>' +
        '<div class="page">' +
        '<div class="field"><label for="pe-name">שם</label><input class="input" id="pe-name" maxlength="40" value="' + T.esc(me.n) + '"></div>' +
        '<div class="field"><label for="pe-about">אודות</label><input class="input" id="pe-about" maxlength="140" placeholder="לדוגמה: לומד בבית המדרש הגדול" value="' + T.esc(me.ab || '') + '"></div>' +
        '<div class="field"><label for="pe-shiur">שיעור / תפקיד</label><input class="input" id="pe-shiur" maxlength="40" value="' + T.esc(me.c) + '" data-enter="peSave"></div>' +
        '<button class="btn" data-act="peSave">שמירה</button></div>';
    }
  };
  T.A.pephoto = () => {
    const items = [{ label: 'בחירת תמונה', ic: 'camera', act: () => T.pickImage(true).then((p) => {
      if (!p) return;
      photo = p.b64;
      const el = T.$('#pe-pic .pic');
      el.style.backgroundImage = 'url(' + p.url + ')'; el.classList.add('has-photo');
    }) }];
    if (T.D.me().ph || photo) items.push({ label: 'הסרת התמונה', ic: 'trash', danger: true, act: () => { photo = ''; T.$('#pe-pic').innerHTML = T.pic({ id: T.D.view.me, n: T.$('#pe-name').value }, 'xl'); } });
    T.menu('תמונת פרופיל', items);
  };
  T.A.peSave = () => {
    const name = T.$('#pe-name').value.trim(), shiur = T.$('#pe-shiur').value.trim(), about = T.$('#pe-about').value.trim();
    if (!name) { T.toast('צריך לכתוב שם'); return; }
    const args = { name, shiur, about };
    if (photo !== null) args.photo = photo;
    T.N.call('profile', args).then(() => T.D.loadView()).then(() => { T.toast('נשמר'); T.R.back(); }, () => T.toast('לא נשמר'));
  };
})();
