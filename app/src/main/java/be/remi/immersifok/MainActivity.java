package be.remi.immersifok;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView status;
    private String adbCmd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        adbCmd = "adb shell pm grant " + getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS";

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, dp(48), pad, pad);
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("Immersif OK");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("Supprime la bulle « Balayez depuis le haut pour quitter le plein écran ».\n\n"
                + "Commande exécutée :\nsettings put secure immersive_mode_confirmations confirmed");
        desc.setPadding(0, dp(8), 0, dp(16));
        root.addView(desc);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 0, 0, dp(16));
        root.addView(status);

        Button apply = new Button(this);
        apply.setText("Appliquer");
        apply.setOnClickListener(v -> {
            toast(Immersive.apply(this) ? "Réglage appliqué" : "Échec : permission manquante");
            refresh();
        });
        root.addView(apply);

        Button reset = new Button(this);
        reset.setText("Réinitialiser (remettre la bulle)");
        reset.setOnClickListener(v -> {
            toast(Immersive.reset(this) ? "Réglage réinitialisé" : "Échec : permission manquante");
            refresh();
        });
        root.addView(reset);

        Button copy = new Button(this);
        copy.setText("Copier la commande adb");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("adb", adbCmd));
            toast("Commande copiée");
        });
        root.addView(copy);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        // Applique automatiquement à l'ouverture si la permission est là.
        if (Immersive.hasPermission(this)) Immersive.apply(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean perm = Immersive.hasPermission(this);
        String val = Immersive.current(this);
        StringBuilder sb = new StringBuilder();
        sb.append("Permission WRITE_SECURE_SETTINGS : ").append(perm ? "✅ accordée" : "❌ manquante");
        sb.append("\nValeur actuelle : ").append(val == null ? "(vide)" : val);
        if (!perm) {
            sb.append("\n\nÀ faire une seule fois depuis un PC, téléphone branché en débogage USB :\n")
              .append(adbCmd);
        }
        status.setText(sb);
        status.setTextIsSelectable(true);
        status.setGravity(Gravity.START);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
