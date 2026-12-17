/* The first screen: join the yeshiva's network with a code, or open a new one (the admin). */
(function () {
  'use strict';
  const T = window.T;
  T.V.welcome = {
    title: "טיר'ס",
    notabs: true,
    render: () => '<div class="page">' +
      '<div class="center" style="padding:14px 0 4px"><img src="icon.png" alt="" style="width:84px;height:84px;margin:0 auto 10px;border-radius:20px"></div>' +
      '<h2 class="center" style="font-size:1.3em">ברוכים הבאים לטיר\'ס</h2>' +
      '<p class="center muted">הרשת החברתית של הישיבה, בלי אינטרנט. כל טלפון מעביר את ההודעות הלאה לטלפונים שלידו בבלוטות\', עד שהן מגיעות לכולם.</p>' +
      '<button class="btn" data-act="go" data-v="setup" data-p=\'{"mode":"join"}\'>' + T.ic('key') + 'יש לי קוד הצטרפות</button>' +
      '<button class="btn soft" data-act="go" data-v="setup" data-p=\'{"mode":"create"}\'>' + T.ic('building') + 'פתיחת רשת חדשה לישיבה</button>' +
      '<p class="hint center">את הקוד מקבלים ממי שפתח את הרשת של הישיבה (המנהל).</p>' +
      '<button class="btn plain" data-act="go" data-v="how">' + T.ic('info') + 'איך זה עובד?</button>' +
      '</div>'
  };

  T.A.howItWorks = () => T.sheet('<h2>איך טיר\'ס עובדת</h2>' +
    '<p>כל טלפון שומר את ההודעות ומחפש כל הזמן טלפונים קרובים (עד 10–30 מטר). כשהוא מוצא אחד, הם מחליפים ביניהם את מה שחסר לכל אחד.</p>' +
    '<p>כך הודעה עוברת מטלפון לטלפון עד שהיא מגיעה לכולם. גם מי שהולך מבית המדרש לפנימייה "נושא" איתו את ההודעות ומעביר אותן הלאה.</p>' +
    '<p>כשיש הרבה טלפונים בסביבה זה לוקח שניות. כשאין, זה יכול לקחת דקות ואפילו שעות.</p>' +
    '<p>הודעות פרטיות מוצפנות: הן עוברות דרך טלפונים של אחרים, אבל רק מי שקיבל אותן יכול לקרוא.</p>' +
    '<button class="btn" data-act="sheetClose">הבנתי</button>');
  T.A.sheetClose = () => T.closeSheet();
})();
