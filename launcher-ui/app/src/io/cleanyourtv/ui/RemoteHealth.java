package io.cleanyourtv.ui;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

/** Read-only enrollment observation; never evidence that the separate helper process is bound or working. */
final class RemoteHealth {
    private RemoteHealth() {}

    enum Status { MASTER_OFF, ENROLLED_UNVERIFIED, NOT_ENROLLED, UNAVAILABLE }

    static final class Snapshot {
        final Status status;
        private Snapshot(Status status) { this.status = status; }
    }

    private static final ComponentName OWN = new ComponentName(
            "io.cleanyourtv.ui", "io.cleanyourtv.ui.RemoteKeyService");

    static Snapshot read(Context context) {
        try {
            ContentResolver resolver = context.getContentResolver();
            String master = Settings.Secure.getString(resolver, Settings.Secure.ACCESSIBILITY_ENABLED);
            String enrollment = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return classify(master, enrollment);
        } catch (RuntimeException unavailable) {
            // Denial/provider failure is not permission to repair, nor a reason to expose provider operands.
            return new Snapshot(Status.UNAVAILABLE);
        }
    }

    static Snapshot classify(String master, String enrollment) {
        if ("0".equals(master)) return new Snapshot(Status.MASTER_OFF);
        if (!"1".equals(master) || enrollment == null) return new Snapshot(Status.UNAVAILABLE);
        if (enrollment.isEmpty()) return new Snapshot(Status.NOT_ENROLLED);
        boolean enrolled = false;
        for (String entry : enrollment.split(":", -1)) {
            ComponentName component = ComponentName.unflattenFromString(entry);
            // Android's unflattening alone accepts incomplete/invalid identifiers. Do not call that success.
            if (component == null
                    || !component.getPackageName().matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")
                    || !component.getClassName().matches("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)+")) {
                return new Snapshot(Status.UNAVAILABLE);
            }
            enrolled |= OWN.equals(component);
        }
        return new Snapshot(enrolled ? Status.ENROLLED_UNVERIFIED : Status.NOT_ENROLLED);
    }
}
