package be.remi.immersifok;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;

/** Équivalent de : settings put secure immersive_mode_confirmations confirmed */
final class Immersive {
    static final String KEY = "immersive_mode_confirmations";
    static final String VALUE = "confirmed";

    private Immersive() {}

    static boolean hasPermission(Context c) {
        return c.checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    static String current(Context c) {
        return Settings.Secure.getString(c.getContentResolver(), KEY);
    }

    static boolean apply(Context c) {
        try {
            return Settings.Secure.putString(c.getContentResolver(), KEY, VALUE);
        } catch (SecurityException e) {
            return false;
        }
    }

    static boolean reset(Context c) {
        try {
            return Settings.Secure.putString(c.getContentResolver(), KEY, null);
        } catch (SecurityException e) {
            return false;
        }
    }
}
