package be.remi.immersifok;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private Switch toggle;
    private TextView state;
    private LinearLayout setupBox;
    private boolean updating;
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
        title.setText("Bulle plein écran");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("La bulle « Balayez depuis le haut pour quitter le plein écran » "
                + "qui apparaît quand une app passe en plein écran.");
        desc.setPadding(0, dp(8), 0, dp(24));
        root.addView(desc);

        toggle = new Switch(this);
        toggle.setText("Afficher la bulle");
        toggle.setTextSize(18);
        toggle.setPadding(0, dp(8), 0, dp(8));
        toggle.setOnCheckedChangeListener((b, show) -> {
            if (updating) return;
            if (Immersive.setHidden(this, !show)) {
                toast(show ? "Bulle activée" : "Bulle désactivée");
            } else {
                toast("Échec : permission manquante");
            }
            refresh();
        });
        root.addView(toggle);

        state = new TextView(this);
        state.setPadding(0, dp(4), 0, dp(24));
        root.addView(state);

        // Bloc affiché seulement tant que la permission n'est pas accordée.
        setupBox = new LinearLayout(this);
        setupBox.setOrientation(LinearLayout.VERTICAL);

        TextView setupTitle = new TextView(this);
        setupTitle.setText("Une étape avant de pouvoir choisir");
        setupTitle.setTypeface(Typeface.DEFAULT_BOLD);
        setupTitle.setTextSize(16);
        setupBox.addView(setupTitle);

        TextView setup = new TextView(this);
        setup.setText("Android exige une autorisation spéciale pour modifier ce réglage. "
                + "Elle se donne une seule fois depuis un ordinateur, téléphone branché en débogage USB :\n\n"
                + adbCmd + "\n\nPuis reviens dans l'app.");
        setup.setTextIsSelectable(true);
        setup.setPadding(0, dp(8), 0, dp(8));
        setupBox.addView(setup);

        Button copy = new Button(this);
        copy.setText("Copier la commande");
        copy.setOnClickListener(v -> {
            getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("adb", adbCmd));
            toast("Commande copiée");
        });
        setupBox.addView(copy);
        root.addView(setupBox);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean perm = Immersive.hasPermission(this);
        boolean hidden = Immersive.isHidden(this);
        updating = true;
        toggle.setChecked(!hidden);
        toggle.setEnabled(perm);
        updating = false;
        state.setText(hidden
                ? "La bulle ne s'affiche plus."
                : "La bulle s'affiche normalement (réglage d'origine).");
        setupBox.setVisibility(perm ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
