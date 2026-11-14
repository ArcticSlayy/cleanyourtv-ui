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
                status = Ui.tr("A acessibilidade está desligada. Se você escolheu não remapear botões, não é um erro.",
                        "Accessibility is off. This is not an error if you chose to leave button remapping disabled.");
                break;
            case ENROLLED_UNVERIFIED:
                status = Ui.tr("O auxiliar do controle do CleanYourTV está habilitado na acessibilidade. O funcionamento do serviço e dos botões não foi verificado.",
                        "The CleanYourTV remote helper is enabled/enrolled in Accessibility. Running status and button behavior are unverified.");
                break;
            case NOT_ENROLLED:
                status = Ui.tr("O auxiliar do controle do CleanYourTV não está habilitado na acessibilidade.",
                        "The CleanYourTV remote helper is not enrolled in Accessibility.");
                break;
            default:
                status = Ui.tr("O status de acessibilidade do auxiliar do controle está indisponível. Não foi possível confirmar a configuração.",
                        "Remote helper accessibility status is unavailable. The setting could not be confirmed.");
                break;
        }
        String guidance = Ui.tr("Confira o auxiliar do CleanYourTV nos ajustes de acessibilidade, se quiser usar o remapeamento. Depois, teste um botão físico do controle. Esta tela não altera ajustes nem confirma uma conexão com o serviço.",
                "Check the CleanYourTV helper in Accessibility settings if you want button remapping. Then test a physical remote app button. This screen does not change settings or confirm a service connection.");
        return new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Ui.tr("Ajuda do controle", "Remote help"))
                .setMessage(status + "\n\n" + guidance)
                .setPositiveButton(Ui.tr("Ajustes de acessibilidade", "Accessibility settings"), (dialog, which) -> {
                    dialog.dismiss(); // Never carry a stale snapshot across a trip to platform settings.
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    } catch (RuntimeException unavailable) {
                        Toast.makeText(activity, Ui.tr("Ajustes de acessibilidade indisponíveis. Abra os ajustes da TV e procure Acessibilidade manualmente.",
                                "Accessibility settings unavailable. Open TV Settings and find Accessibility manually."), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(Ui.tr("Fechar", "Close"), null)
                .show();
    }
}
