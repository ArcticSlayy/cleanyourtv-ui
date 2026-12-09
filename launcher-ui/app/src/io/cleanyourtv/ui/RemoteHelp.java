package io.cleanyourtv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

/** Native modal, one observation per open. SettingsActivity dismisses it on pause to avoid stale status. */
final class RemoteHelp {
    private RemoteHelp() {}

    static AlertDialog show(Activity activity) {
        RemoteHealth.Snapshot snapshot = RemoteHealth.read(activity);
        String status;
        switch (snapshot.status) {
            case MASTER_OFF:
                status = Strings.get(R.string.remote_help_master_off);
                break;
            case ENROLLED_UNVERIFIED:
                status = Strings.get(R.string.remote_help_enrolled);
                break;
            case NOT_ENROLLED:
                status = Strings.get(R.string.remote_help_not_enrolled);
                break;
            default:
                status = Strings.get(R.string.remote_help_unavailable);
                break;
        }
        String guidance = Strings.get(R.string.remote_help_guidance);
        return new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Strings.get(R.string.remote_help))
                .setMessage(status + "\n\n" + guidance)
                .setPositiveButton(Strings.get(R.string.remote_help_accessibility), (dialog, which) -> {
                    dialog.dismiss(); // Never carry a stale snapshot across a trip to platform settings.
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    } catch (RuntimeException unavailable) {
                        Toast.makeText(activity, Strings.get(R.string.remote_help_settings_unavailable), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(Strings.get(R.string.close), null)
                .show();
    }
}
