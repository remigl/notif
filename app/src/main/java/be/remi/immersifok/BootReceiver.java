package be.remi.immersifok;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Au démarrage, remet le choix de l'utilisateur si la ROM l'a perdu. Ne fait rien s'il n'a rien choisi. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Boolean hide = Immersive.savedChoice(context);
        if (hide != null && Immersive.hasPermission(context)
                && Immersive.isHidden(context) != hide) {
            Immersive.setHidden(context, hide);
        }
    }
}
