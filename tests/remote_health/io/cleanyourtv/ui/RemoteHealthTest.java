package io.cleanyourtv.ui;

import android.content.Context;
import android.provider.Settings;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Actual RemoteHealth code with only the Android provider/component boundary replaced. */
public final class RemoteHealthTest {
    private static final String FULL = "io.cleanyourtv.ui/io.cleanyourtv.ui.RemoteKeyService";
    private static final String SHORT = "io.cleanyourtv.ui/.RemoteKeyService";

    private static void expect(String expected, String master, String enrollment) {
        if (!expected.equals(RemoteHealth.classify(master, enrollment).status.name()))
            throw new AssertionError("Expected " + expected + " for observation category");
    }

    private static void readOnly() {
        Context context = new Context();
        Settings.Secure.enrollment = SHORT;
        RemoteHealth.Snapshot snapshot = RemoteHealth.read(context);
        if (snapshot.status != RemoteHealth.Status.ENROLLED_UNVERIFIED || Settings.Secure.reads != 2)
            throw new AssertionError("One pair of observations per request");
        for (Field field : snapshot.getClass().getDeclaredFields()) {
            if (!Modifier.isFinal(field.getModifiers()) || !field.getType().isEnum())
                throw new AssertionError("Snapshot must contain only a category");
        }
        Settings.Secure.master = "0";
        if (RemoteHealth.read(context).status != RemoteHealth.Status.MASTER_OFF || Settings.Secure.reads != 4)
            throw new AssertionError("Reopen must read fresh status");
        for (String key : new String[]{Settings.Secure.ACCESSIBILITY_ENABLED, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES}) {
            for (RuntimeException failure : new RuntimeException[]{new SecurityException(), new IllegalStateException()}) {
                Settings.Secure.failKey = key;
                Settings.Secure.failure = failure;
                if (RemoteHealth.read(context).status != RemoteHealth.Status.UNAVAILABLE)
                    throw new AssertionError("Provider failures must be unavailable");
            }
        }
        if (Settings.Secure.writes != 0) throw new AssertionError("Read-only provider");
    }

    public static void main(String[] args) {
        expect("ENROLLED_UNVERIFIED", "1", FULL);
        expect("ENROLLED_UNVERIFIED", "1", SHORT);
        expect("ENROLLED_UNVERIFIED", "1", "other.pkg/.Service:" + SHORT + ":" + FULL);
        for (String other : new String[]{"", "other.pkg/io.cleanyourtv.ui.RemoteKeyService", FULL + "Other",
                "io.cleanyourtv.ui.extra/.RemoteKeyService", "io.cleanyourtv.ui/.OtherService", "another.pkg/.Service"})
            expect("NOT_ENROLLED", "1", other);
        expect("MASTER_OFF", "0", FULL);
        expect("MASTER_OFF", "0", null);
        expect("UNAVAILABLE", "1", null);
        for (String bad : new String[]{null, "", "true", "2", "-1", "01", " 1", "1x", "2147483648"})
            expect("UNAVAILABLE", bad, FULL);
        for (String bad : new String[]{"bad", ":" + SHORT, SHORT + ":", SHORT + "::other.pkg/.Service",
                SHORT + ":bad", "/Service", "pkg/", "pkg/.A/B", "pkg/with space", "pkg/..Service", "pkg/Service"})
            expect("UNAVAILABLE", "1", bad);
        readOnly();
        System.out.println("PASS remote health");
    }
}
