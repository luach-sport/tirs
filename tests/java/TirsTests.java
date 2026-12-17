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
        UpdateFiles upd;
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
            }, (fresh, from) -> p.got.addAll(fresh)).withUpdates(p.upd);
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

    static String myPh(Phone p) throws Exception {
        JSONArray ppl = p.node.view().getJSONArray("people");
        for (int i = 0; i < ppl.length(); i++) if (ppl.getJSONObject(i).getBoolean("me")) return ppl.getJSONObject(i).getString("ph");
        return "";
    }

    static JSONArray main(Phone p) throws Exception { return p.node.chat(Node.MAIN, 500); }

    static boolean has(JSONArray a, String k) throws Exception {
        for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).getString("k").equals(k)) return true;
        return false;
    }

    static JSONObject find(JSONArray a, String k) throws Exception {
        for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).getString("k").equals(k)) return a.getJSONObject(i);
        return null;
    }

    static JSONObject chatRow(Phone p, String id) throws Exception {
        JSONArray c = p.node.view().getJSONArray("chats");
        for (int i = 0; i < c.length(); i++) if (c.getJSONObject(i).getString("id").equals(id)) return c.getJSONObject(i);
        return null;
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
        JSONObject benView = ben.node.view();
        check(main(ben).length() == 1 && "שלום לכולם".equals(main(ben).getJSONObject(0).getString("x")),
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
        JSONArray chat = ben.node.chat(avi.node.id(), 100);
        check(chat.length() == 1 && "סוד בינינו".equals(chat.getJSONObject(0).getString("x")), "הודעה פרטית הגיעה לבן");
        check(admin.node.decode(admin.node.byKey(dm.key())) == null && admin.node.chat(avi.node.id(), 100).length() == 0,
            "המנהל העביר את ההודעה הפרטית אבל לא יכול לקרוא אותה");
        Env rc = ben.node.receipts();
        check(rc != null && ben.node.receipts() == null, "בן שולח אישור קבלה פעם אחת");
        meet(ben, admin, 100);
        meet(admin, avi, 100);
        check(avi.node.chat(ben.node.id(), 100).getJSONObject(0).getBoolean("got"), "אבי רואה ✓✓ (נמסר)");
        check(!avi.node.chat(ben.node.id(), 100).getJSONObject(0).getBoolean("read"), "עוד לא כחול (בן לא פתח)");
        check(chatRow(ben, avi.node.id()).getInt("unread") == 1, "אצל בן: הודעה אחת שלא נקראה");
        ben.node.read(avi.node.id(), System.currentTimeMillis());
        check(chatRow(ben, avi.node.id()).getInt("unread") == 0, "אחרי שפתח: אין הודעות שלא נקראו");
        meet(ben, avi, 100);
        check(avi.node.chat(ben.node.id(), 100).getJSONObject(0).getBoolean("read"), "אבי רואה ✓✓ כחול (נקרא)");

        // pictures
        String img = U.b64(U.rnd(30_000));
        Env pic = chaim.node.post("תמונה", img);
        meet(chaim, ben, 180);
        check(img.equals(ben.node.image(pic.key())), "תמונה עוברת שלמה");
        check(find(main(ben), pic.key()).getBoolean("img"), "בצ'אט מסומן שיש תמונה (בלי לשלוח אותה למסך)");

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
        JSONObject gone = find(main(avi), benPost.key());
        check(gone != null && gone.getBoolean("del") && !gone.has("x"), "פוסט שהמנהל מחק מופיע אצל כולם כ\"הודעה נמחקה\"");

        // ban
        admin.node.ban(chaim.node.id(), true);
        meet(admin, ben, 100);
        check(ben.node.store.isBanned(chaim.node.id()), "חסימה מגיעה לכולם");
        chaim.node.post("אחרי החסימה", null);
        int c0 = ben.node.store.count();
        check("refused banned".equals(meet(chaim, ben, 100)) && ben.node.store.count() == c0, "טלפון של מי שנחסם לא מצליח להתחבר");
        boolean hidden = true;
        JSONArray bp = main(ben);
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

        // ---------- WhatsApp-like parts: groups, statuses, replies, deleting my own message, profile photo ----------
        List<String> members = new ArrayList<>();
        members.add(avi.node.id());
        members.add(ben.node.id());
        Env grp = admin.node.createGroup("שיעור ב", members);
        String gid = "g:" + new JSONObject(U.str(U.open(Net.of(code).key, U.unb64(grp.b)))).getString("g");
        Env gm = admin.node.send(gid, "שלום לקבוצה", null, null);
        meet(admin, avi, 100);
        meet(admin, chaim, 100);
        check(chatRow(avi, gid) != null && "שיעור ב".equals(chatRow(avi, gid).getString("n")), "אבי רואה את הקבוצה ברשימת הצ'אטים");
        check(avi.node.chat(gid, 100).length() == 1 && "שלום לקבוצה".equals(avi.node.chat(gid, 100).getJSONObject(0).getString("x")), "אבי קורא את ההודעה בקבוצה");
        check(chatRow(chaim, gid) == null && chaim.node.decode(chaim.node.byKey(gm.key())) == null, "חיים לא בקבוצה: לא רואה אותה ולא קורא");
        Env reply = avi.node.send(gid, "וגם לך", null, gm.key());
        meet(avi, admin, 100);
        JSONObject rep = find(admin.node.chat(gid, 100), reply.key());
        check(rep != null && rep.getJSONObject("q").getString("x").equals("שלום לקבוצה"), "תשובה (ציטוט) מראה את ההודעה שעליה עונים");
        List<String> plus = new ArrayList<>(members);
        plus.add(chaim.node.id());
        admin.node.editGroup(gid.substring(2), null, plus, null);
        meet(admin, chaim, 100);
        check(chatRow(chaim, gid) != null && chaim.node.chat(gid, 100).length() >= 1, "חיים נוסף לקבוצה ויכול לקרוא");
        admin.node.editGroup(gid.substring(2), null, members, null);
        Env secret = admin.node.send(gid, "רק אחרי שחיים יצא", null, null);
        meet(admin, chaim, 100);
        check(chaim.node.decode(chaim.node.byKey(secret.key())) == null && chatRow(chaim, gid) == null, "מי שהוצא לא קורא הודעות חדשות (מפתח חדש)");
        avi.node.leaveGroup(gid.substring(2));
        meet(avi, admin, 100);
        check(!admin.node.groups().get(gid.substring(2)).members.contains(avi.node.id()), "יציאה מקבוצה");
        boolean outsider = false;
        try { ben.node.editGroup(gid.substring(2), "שם אחר", null, null); } catch (IllegalStateException e) { outsider = true; }
        check(outsider, "רק מנהל הקבוצה משנה אותה");

        Env st = ben.node.status("יום טוב!", null, 3);
        meet(ben, admin, 100);
        JSONArray sts = admin.node.view().getJSONArray("statuses");
        boolean seenSt = false;
        for (int i = 0; i < sts.length(); i++) if (sts.getJSONObject(i).getString("a").equals(ben.node.id())) seenSt = sts.getJSONObject(i).getJSONArray("items").getJSONObject(0).getInt("bg") == 3;
        check(seenSt, "סטטוס מגיע לאחרים");
        Env oldSt = Env.make(ben.node.keys, Net.of(code), ben.node.store.max(ben.node.id()) + 1, System.currentTimeMillis() - 25L * 3600 * 1000, "st", "", Net.of(code).key, new JSONObject().put("x", "ישן").put("bg", 1));
        ben.node.store.add(oldSt, false);
        sts = ben.node.view().getJSONArray("statuses");
        int count = 0;
        for (int i = 0; i < sts.length(); i++) count += sts.getJSONObject(i).getJSONArray("items").length();
        check(count == 1, "סטטוס ישן מ-24 שעות נעלם");

        // who watched my status
        meet(ben, avi, 100);
        meet(ben, chaim, 100);
        check(avi.node.statusViewed(java.util.Arrays.asList(st.key())) == 1 && avi.node.statusViewed(java.util.Arrays.asList(st.key())) == 0, "צפייה בסטטוס נשלחת פעם אחת");
        chaim.node.statusViewed(java.util.Arrays.asList(st.key()));
        meet(avi, admin, 100); meet(chaim, admin, 100); meet(admin, ben, 100);
        JSONArray mySt = null;
        JSONArray all = ben.node.view().getJSONArray("statuses");
        for (int i = 0; i < all.length(); i++) if (all.getJSONObject(i).getString("a").equals(ben.node.id())) mySt = all.getJSONObject(i).getJSONArray("items");
        check(mySt != null && mySt.getJSONObject(0).getJSONArray("views").length() == 2, "בן רואה ש-2 צפו בסטטוס שלו, ומי");
        boolean adminSees = false;
        JSONArray adm2 = admin.node.view().getJSONArray("statuses");
        for (int i = 0; i < adm2.length(); i++) if (adm2.getJSONObject(i).getJSONArray("items").getJSONObject(0).has("views")) adminSees = true;
        check(!adminSees, "רק מי שהעלה את הסטטוס רואה מי צפה (המנהל שהעביר לא רואה)");

        // editing and tagging
        Env typo = avi.node.dm(ben.node.id(), "שלום בם", null);
        avi.node.edit(typo.key(), "שלום בן");
        meet(avi, ben, 100);
        JSONObject fixed = find(ben.node.chat(avi.node.id(), 100), typo.key());
        check(fixed != null && "שלום בן".equals(fixed.getString("x")) && fixed.getBoolean("ed"), "עריכת הודעה מגיעה לכולם ומסומנת \"נערכה\"");
        check(admin.node.decode(avi.node.store.get(avi.node.id(), avi.node.store.max(avi.node.id()))) == null, "עריכה של הודעה פרטית מוצפנת כמו ההודעה");
        boolean notMine = false;
        try { ben.node.edit(typo.key(), "זיוף"); } catch (IllegalStateException e) { notMine = true; }
        check(notMine, "אי אפשר לערוך הודעה של מישהו אחר");
        Env tag = avi.node.send(Node.MAIN, "@בן תראה את זה", null, null, java.util.Arrays.asList(ben.node.id()));
        meet(avi, ben, 100);
        check(chatRow(ben, Node.MAIN).getBoolean("at") && find(main(ben), tag.key()).getJSONArray("mn").getString(0).equals(ben.node.id()), "בן רואה שתייגו אותו");
        check(!chatRow(avi, Node.MAIN).getBoolean("at"), "מי שתייג לא מסומן כמתויג");

        Env oops = avi.node.dm(ben.node.id(), "טעות", null);
        avi.node.delete(oops.key());
        meet(avi, ben, 100);
        JSONObject del = find(ben.node.chat(avi.node.id(), 100), oops.key());
        check(del != null && del.getBoolean("del") && !del.has("x"), "מחיקת הודעה שלי אצל כולם");

        String photo = U.b64(U.rnd(6000));
        avi.node.profile("אבי", "שיעור א", "לומד בבית המדרש", photo);
        meet(avi, ben, 100);
        JSONArray ppl = ben.node.view().getJSONArray("people");
        String ph = "";
        for (int i = 0; i < ppl.length(); i++) if (ppl.getJSONObject(i).getString("id").equals(avi.node.id())) ph = ppl.getJSONObject(i).getString("ph");
        check(!ph.isEmpty() && photo.equals(ben.node.image(ph)), "תמונת פרופיל עוברת");
        avi.node.profile("אבי כהן", "שיעור א", "", null);
        check(photo.equals(avi.node.image(myPh(avi))), "שינוי שם שומר את התמונה");

        // ---------- a new version of the app passing from phone to phone ----------
        java.io.File tmp = java.nio.file.Files.createTempDirectory("tirs-upd").toFile();
        byte[] apk5 = U.rnd(1_500_000), apk3 = U.rnd(900_000);
        java.io.File f5 = new java.io.File(tmp, "v5.apk"), f3 = new java.io.File(tmp, "v3.apk");
        java.nio.file.Files.write(f5.toPath(), apk5);
        java.nio.file.Files.write(f3.toPath(), apk3);
        final int[] readyCount = { 0 };
        final boolean[] refuse = { false };
        UpdateFiles.Checker check = (f, v) -> !refuse[0] && f.length() == apk5.length && v == 5;
        Phone u1 = new Phone(Keys.create(), code), u2 = new Phone(Keys.create(), code), u3 = new Phone(Keys.create(), code);
        u1.upd = new UpdateFiles(new java.io.File(tmp, "u1"), 5, f5, check, () -> readyCount[0]++);
        u2.upd = new UpdateFiles(new java.io.File(tmp, "u2"), 3, f3, check, () -> readyCount[0]++);
        u3.upd = new UpdateFiles(new java.io.File(tmp, "u3"), 3, f3, check, () -> readyCount[0]++);
        meet(u2, u1, 180);
        JSONObject g = u2.upd.getting();
        check(g != null && g.getLong("o") >= Sync.UPDATE_PER_MEETING && g.getLong("o") < apk5.length && u2.upd.readyVersion() == 0, "מפגש אחד מעביר חלק מהעדכון");
        meet(u1, u2, 180);
        meet(u2, u1, 180);
        check(u2.upd.readyVersion() == 5 && readyCount[0] == 1, "אחרי כמה מפגשים העדכון שלם, נבדק ומוכן להתקנה");
        check(java.util.Arrays.equals(apk5, java.nio.file.Files.readAllBytes(u2.upd.readyFile().toPath())), "הקובץ שהגיע זהה למקור");
        check(u2.upd.bestVersion() == 5 && u2.upd.getting() == null, "עכשיו הוא מעביר את הגרסה החדשה הלאה");
        for (int i = 0; i < 4; i++) meet(u3, u2, 180);
        check(u3.upd.readyVersion() == 5, "העדכון עובר הלאה מטלפון שקיבל אותו (גם לפני שהתקין)");
        Phone u4 = new Phone(Keys.create(), code);
        u4.upd = new UpdateFiles(new java.io.File(tmp, "u4"), 3, f3, check, null);
        refuse[0] = true;
        for (int i = 0; i < 4; i++) meet(u4, u1, 180);
        check(u4.upd.readyVersion() == 0 && readyCount[0] == 2, "קובץ שלא עובר את בדיקת החתימה נזרק");
        refuse[0] = false;
        u4.upd.got(5, "deadbeef", 100, 0, new byte[100]);
        check(u4.upd.readyVersion() == 0, "קובץ פגום (טביעה לא נכונה) נזרק");
        int before5 = readyCount[0];
        meet(u1, u2, 180);
        check(readyCount[0] == before5 && u1.upd.getting() == null, "מי שיש לו כבר את הגרסה לא מקבל אותה שוב");

        System.out.println(passed + " עברו, " + failed + " נכשלו");
        if (failed > 0) System.exit(1);
    }
}
