package com.luachsport.tirs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Checks the mesh logic on a PC: phones meet through an in-memory "Bluetooth" that cuts messages into small pieces. */
public class TirsTests {
    static int passed = 0, failed = 0;

    static void check(boolean ok, String what) {
        if (ok) { passed++; System.out.println("  ✓ " + what); } else { failed++; System.out.println("  ✗ " + what); }
    }

    static final class Phone {
        final Node node;
        final String nodeId = U.hex(U.rnd(4), 4);
        final List<Env> got = new ArrayList<>();
        Phone(Keys k, String code) { Net n = Net.of(code); node = new Node(k, n, new Store(n)); }
    }

    /** Two phones meet once. Returns the starter's result ("done", "wrong code", …). */
    static String meet(Phone a, Phone b, int piece) {
        final ArrayDeque<Object[]> wire = new ArrayDeque<>();
        final String[] result = { "", "" };
        final Sync[] s = new Sync[2];
        final Chunks.Joiner[] join = { new Chunks.Joiner(), new Chunks.Joiner() };
        for (int i = 0; i < 2; i++) {
            final int me = i;
            Phone p = i == 0 ? a : b;
            s[i] = new Sync(p.node.store, p.node.id(), p.nodeId, i == 0, new Sync.Out() {
                public void send(byte[] m) { for (byte[] c : Chunks.split(m, piece)) wire.add(new Object[] { 1 - me, c }); }
                public void finished(boolean ok, String why) { result[me] = why; }
            }, (fresh, from) -> p.got.addAll(fresh));
        }
        s[0].start();
        int steps = 0;
        while (!wire.isEmpty() && steps++ < 2_000_000) {
            Object[] w = wire.poll();
            int to = (Integer) w[0];
            if (s[to].isOver()) continue;
            byte[] whole = join[to].feed((byte[]) w[1]);
            if (whole != null) s[to].onMessage(whole);
        }
        return result[0];
    }

    public static void main(String[] args) throws Exception {
        System.out.println("טיר'ס – בדיקות לב הרשת");

        // base64 / chunks
        byte[] r = U.rnd(1000);
        check(java.util.Arrays.equals(r, U.unb64(U.b64(r))), "Base64 הלוך וחזור");
        check(U.unb64("@@@") == null, "Base64 פגום נדחה");
        Chunks.Joiner j = new Chunks.Joiner();
        byte[] whole = null;
        for (byte[] c : Chunks.split(r, 20)) { byte[] w = j.feed(c); if (w != null) whole = w; }
        check(java.util.Arrays.equals(r, whole), "חיתוך לחתיכות של 20 בייט וחיבור מחדש");

        // the network and its admin
        Keys adminK = Keys.create();
        String code = Net.newCode(adminK.pubDer);
        check(code.length() == 12 && Net.of(Net.pretty(code)) != null, "קוד הצטרפות של 12 ספרות (גם עם מקפים)");
        check(Net.of("12345") == null && Net.of("abcd12345678") == null, "קוד לא תקין נדחה");
        Phone admin = new Phone(adminK, code);
        admin.node.open("ישיבת הדוגמה");
        admin.node.profile("המנהל", "צוות");
        check(admin.node.amAdmin() && admin.node.id().equals(admin.node.store.adminId()), "פותח הרשת הוא המנהל");

        Phone avi = new Phone(Keys.create(), code), ben = new Phone(Keys.create(), code), chaim = new Phone(Keys.create(), code);
        check(!avi.node.amAdmin(), "משתמש רגיל הוא לא מנהל");
        avi.node.profile("אבי", "שיעור א");
        ben.node.profile("בן", "שיעור ב");
        chaim.node.profile("חיים", "שיעור ג");
        avi.node.post("שלום לכולם", null);

        // A meets admin, admin meets B (A and B never meet)
        check("done".equals(meet(avi, admin, 20)), "שני טלפונים מסתנכרנים (חתיכות של 20 בייט)");
        check("done".equals(meet(admin, ben, 185)), "המנהל פוגש את בן");
        JSONObject benView = ben.node.view(100);
        check(benView.getJSONArray("posts").length() == 1 && "שלום לכולם".equals(benView.getJSONArray("posts").getJSONObject(0).getString("x")),
            "ההודעה של אבי הגיעה לבן דרך טלפון אחר");
        check("ישיבת הדוגמה".equals(benView.getString("netName")) && benView.getString("admin").equals(admin.node.id()), "בן יודע מי המנהל ומה שם הרשת");
        check(java.util.Arrays.equals(admin.node.store.digest(), ben.node.store.digest()), "אחרי המפגש יש להם אותו מצב (אין צורך להתחבר שוב)");
        int before = ben.node.store.count();
        check("done".equals(meet(ben, admin, 100)) && ben.node.store.count() == before, "מפגש חוזר לא מעביר כלום פעמיים");

        // private message A → B through the admin, who can't read it
        meet(ben, avi, 100);
        Env dm = avi.node.dm(ben.node.id(), "סוד בינינו", null);
        meet(avi, admin, 60);
        meet(admin, ben, 60);
        JSONArray chat = ben.node.chat(avi.node.id());
        check(chat.length() == 1 && "סוד בינינו".equals(chat.getJSONObject(0).getString("x")), "הודעה פרטית הגיעה לבן");
        check(admin.node.decode(admin.node.byKey(dm.key())) == null && admin.node.chat(avi.node.id()).length() == 0,
            "המנהל העביר את ההודעה הפרטית אבל לא יכול לקרוא אותה");
        Env rc = ben.node.receipts();
        check(rc != null && ben.node.receipts() == null, "בן שולח אישור קבלה פעם אחת");
        meet(ben, admin, 100);
        meet(admin, avi, 100);
        check(avi.node.chat(ben.node.id()).getJSONObject(0).getBoolean("got"), "אבי רואה ✓✓ (נמסר)");

        // pictures
        String img = U.b64(U.rnd(30_000));
        Env pic = chaim.node.post("תמונה", img);
        meet(chaim, ben, 180);
        check(img.equals(ben.node.image(pic.key())), "תמונה עוברת שלמה");
        check(ben.node.view(100).getJSONArray("posts").getJSONObject(0).getBoolean("img"), "בפיד מסומן שיש תמונה (בלי לשלוח אותה למסך)");

        // wrong code
        Phone stranger = new Phone(Keys.create(), "111111111111");
        stranger.node.profile("זר", "");
        check("wrong code".equals(meet(stranger, admin, 100)) && admin.node.store.max(stranger.node.id()) == 0, "טלפון בלי הקוד הנכון לא נכנס");
        check("wrong code".equals(meet(admin, stranger, 100)) && stranger.node.store.count() == 1, "וגם לא מקבל כלום");

        // forged envelope (someone signs as avi)
        Env fake = Env.make(Keys.create(), Net.of(code), 1, 0, "post", "", Net.of(code).key, new JSONObject().put("x", "מזויף"));
        fake.a = avi.node.id();
        fake.s = avi.node.store.max(avi.node.id()) + 1;
        check(admin.node.store.add(fake, false) == Store.BAD_SIG, "הודעה מזויפת בשם מישהו אחר נדחית");
        Env changed = Env.from(avi.node.store.get(avi.node.id(), 2).json());
        changed.t += 1;
        Phone fresh = new Phone(Keys.create(), code);
        fresh.node.store.add(avi.node.store.get(avi.node.id(), 1), false);
        check(fresh.node.store.add(changed, false) == Store.BAD_SIG, "הודעה ששונתה בדרך נדחית");

        // only the admin key can be admin
        Phone fakeAdmin = new Phone(Keys.create(), code);
        boolean refused = false;
        try { fakeAdmin.node.open("רשת מזויפת"); } catch (IllegalStateException e) { refused = true; }
        try { fakeAdmin.node.ban(avi.node.id(), true); } catch (IllegalStateException e) { refused = refused && true; }
        check(refused, "מי שלא מחזיק במפתח של הקוד לא יכול להיות מנהל");

        // delete: own post, admin deletes any, others can't
        Env benPost = ben.node.post("פוסט של בן", null);
        boolean blocked = false;
        meet(ben, avi, 100);
        try { avi.node.delete(benPost.key()); } catch (IllegalStateException e) { blocked = true; }
        check(blocked, "אי אפשר למחוק פוסט של מישהו אחר");
        meet(ben, admin, 100);
        admin.node.delete(benPost.key());
        meet(admin, avi, 100);
        boolean shown = false;
        JSONArray ap = avi.node.view(100).getJSONArray("posts");
        for (int i = 0; i < ap.length(); i++) if (ap.getJSONObject(i).getString("k").equals(benPost.key())) shown = true;
        check(!shown, "פוסט שהמנהל מחק נעלם אצל כולם");
        JSONArray adm = admin.node.view(100).getJSONArray("posts");
        boolean marked = false;
        for (int i = 0; i < adm.length(); i++) { JSONObject p = adm.getJSONObject(i); if (p.getString("k").equals(benPost.key())) marked = p.getBoolean("del"); }
        check(marked, "המנהל עדיין רואה אותו, מסומן כנמחק");

        // ban
        admin.node.ban(chaim.node.id(), true);
        meet(admin, ben, 100);
        check(ben.node.store.isBanned(chaim.node.id()), "חסימה מגיעה לכולם");
        chaim.node.post("אחרי החסימה", null);
        int c0 = ben.node.store.count();
        check("refused banned".equals(meet(chaim, ben, 100)) && ben.node.store.count() == c0, "טלפון של מי שנחסם לא מצליח להתחבר");
        boolean hidden = true;
        JSONArray bp = ben.node.view(100).getJSONArray("posts");
        for (int i = 0; i < bp.length(); i++) if (bp.getJSONObject(i).getString("a").equals(chaim.node.id())) hidden = false;
        check(hidden, "ההודעות של מי שנחסם מוסתרות");
        admin.node.ban(chaim.node.id(), false);
        meet(admin, ben, 100);
        check(!ben.node.store.isBanned(chaim.node.id()) && "done".equals(meet(chaim, ben, 100)), "ביטול חסימה מחזיר אותו לרשת");

        // a chain with a hole is refused, and the rest still syncs in order
        Phone late = new Phone(Keys.create(), code);
        Env a3 = avi.node.store.get(avi.node.id(), 3);
        check(late.node.store.add(a3, false) == Store.GAP, "הודעה בלי אלה שלפניה מחכה (אין חורים)");
        check("done".equals(meet(late, avi, 100)) && late.node.store.count() == avi.node.store.count(), "טלפון חדש מקבל את כל ההיסטוריה");

        // many phones in a line: 1-2-3-4-5-6 each meets only its neighbours
        List<Phone> line = new ArrayList<>();
        for (int i = 0; i < 6; i++) { Phone p = new Phone(Keys.create(), code); p.node.profile("בחור " + i, ""); line.add(p); }
        Env last = line.get(0).node.post("מתחילת השורה", null);
        for (int i = 0; i < 5; i++) meet(line.get(i), line.get(i + 1), 100);
        check(line.get(5).node.byKey(last.key()) != null, "הודעה עוברת שרשרת של 6 טלפונים");

        System.out.println(passed + " עברו, " + failed + " נכשלו");
        if (failed > 0) System.exit(1);
    }
}
