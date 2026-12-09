package io.cleanyourtv.ui;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.Map;

public final class ReduceMotionTest {
    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        Context context = new Context(new File(args[0]));
        Prefs.init(context);
        SharedPreferences prefs = context.getSharedPreferences("settings", 0);
        int reads = prefs.booleanReads;
        for (int i = 0; i < 100; i++) check(!Prefs.reduceMotion(), "off by default");
        check(prefs.booleanReads == reads + 1, "one read per Prefs.version");
        Prefs.setReduceMotion(true);
        reads = prefs.booleanReads;
        for (int i = 0; i < 100; i++) check(Prefs.reduceMotion(), "enabled live");
        check(prefs.booleanReads == reads + 1, "one read after toggle");
        Map<String,?> before = prefs.getAll();
        Prefs.init(context);
        check(Prefs.reduceMotion(), "re-init retains saved state");
        check(before.equals(prefs.getAll()), "read never writes");
        // Simulate a changed disk value observed at the existing cross-process reload boundary.
        prefs.edit().putBoolean("reduceMotion", false).apply();
        Prefs.reload();
        check(!Prefs.reduceMotion(), "reload invalidates local version cache");
        Prefs.setReduceMotion(true);
        check(Prefs.reduceMotion(), "enabled again");
        Prefs.setReduceMotion(false);
        check(!Prefs.reduceMotion(), "disabled live");
        Prefs.init(context);
        check(!Prefs.reduceMotion(), "off retained");
        check(prefs.getAll().size() == 1 && Boolean.FALSE.equals(prefs.getAll().get("reduceMotion")), "only own preference");

        Spring a = new Spring(.3f, .85f, 0), b = new Spring(.3f, .85f, 0);
        a.target = b.target = 1;
        for (int i = 0; i < 180; i++) {
            check(a.step(.016f) == b.step(.016f, false), "same moving result");
            check(Float.floatToIntBits(a.value) == Float.floatToIntBits(b.value) &&
                    Float.floatToIntBits(a.velocity) == Float.floatToIntBits(b.velocity), "off is bit-identical");
        }
        b.snap(0); b.target = 1;
        check(b.step(.016f, true) && b.value == 1 && b.velocity == 0, "snap, report redraw");
        check(!b.step(.016f, true), "rest does not redraw again");
        b.value = .9999f;
        check(b.settled() && b.step(.016f, true) && b.value == 1, "near-rest snap still redraws");
        b.target = 0;
        check(b.step(.016f, true) && b.value == 0, "deselect snap");
        System.out.println("PASS reduce motion");
    }
}
