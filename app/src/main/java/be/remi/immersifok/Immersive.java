package be.remi.immersifok;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;

/**
 * Masquer la bulle  = settings put secure immersive_mode_confirmations confirmed
 * Afficher la bulle = settings delete secure immersive_mode_confirmations
 */
final class Immersive {
    static final String KEY = "immersive_mode_confirmations";
    static final String VALUE = "confirmed";
    private static final String PREFS = "immersif";
    private static final String PREF_HIDE = "hide_bubble";

    private Immersive() {}

    static boolean hasPermission(Context c) {
        return c.checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** true si la bulle est actuellement masquée par le système. */
    static boolean isHidden(Context c) {
        return VALUE.equals(Settings.Secure.getString(c.getContentResolver(), KEY));
    }

    /** Applique le choix et le mémorise. Renvoie false si la permission manque. */
    static boolean setHidden(Context c, boolean hide) {
        try {
            boolean ok = Settings.Secure.putString(c.getContentResolver(), KEY, hide ? VALUE : null);
            if (ok) prefs(c).edit().putBoolean(PREF_HIDE, hide).apply();
            return ok;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Le choix mémorisé (null si l'utilisateur n'a encore rien choisi). */
    static Boolean savedChoice(Context c) {
        SharedPreferences p = prefs(c);
        return p.contains(PREF_HIDE) ? p.getBoolean(PREF_HIDE, false) : null;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
