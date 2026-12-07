package com.royalchess.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.royalchess.core.Fa;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

import java.util.List;

/** Sound, hints, animations, coordinates, theme and saved-game management. */
public final class SettingsActivity extends Activity {

    private Prefs prefs;
    private Theme theme;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Ui.rtl(this);
        prefs = new Prefs(this);
        build();
    }

    private void build() {
        theme = Themes.byId(prefs.themeId());
        int p = Ui.dp(this, 22);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(Ui.screenBackground(theme));
        root.setPadding(p, Ui.dp(this, 28), p, p);

        TextView title = Ui.text(this, Fa.SETTINGS, 26, theme.gold, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 18));

        addSwitch(root, Fa.SOUND, prefs.sound(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { prefs.setSound(on); }
        });
        addSwitch(root, Fa.HINTS, prefs.hints(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { prefs.setHints(on); }
        });
        addSwitch(root, Fa.ANIMATIONS, prefs.animations(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { prefs.setAnimations(on); }
        });
        addSwitch(root, Fa.COORDS, prefs.coords(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { prefs.setCoords(on); }
        });

        // theme chooser: lists every registered theme (v1 ships one)
        TextView themeLabel = Ui.text(this, Fa.THEME, 15, theme.text, true);
        root.addView(themeLabel, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 14), 0, Ui.dp(this, 8)));
        final List<Theme> all = Themes.all();
        String[] names = new String[all.size()];
        int sel = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = all.get(i).nameFa;
            if (all.get(i).id.equals(theme.id)) sel = i;
        }
        root.addView(Ui.segmented(this, theme, names, sel, new Ui.OnSelect() {
            @Override public void onSelect(int i) {
                prefs.setThemeId(all.get(i).id);
                build();
            }
        }), Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(Ui.spacer(this, 18));
        TextView del = Ui.button(this, theme, Fa.DELETE_SAVE, false);
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean had = prefs.hasSavedGame();
                prefs.clearSavedGame();
                Toast.makeText(SettingsActivity.this, had ? Fa.SAVE_DELETED : Fa.NO_SAVE, Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(del, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View grow = new View(this);
        root.addView(grow, new LinearLayout.LayoutParams(0, 0, 1f));

        TextView about = Ui.text(this, Fa.ABOUT_TEXT + Fa.digits(BuildInfo.versionName(this)), 12, theme.textDim, false);
        about.setGravity(Gravity.CENTER);
        root.addView(about, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, 0, 0, Ui.dp(this, 10)));
        TextView back = Ui.button(this, theme, Fa.BACK, true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        root.addView(back, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    private void addSwitch(LinearLayout root, String label, boolean on, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setBackground(Ui.rounded(theme.panel, Ui.dp(this, 14), theme.panelBorder, Math.max(1, Ui.dp(this, 1.5f))));
        int ph = Ui.dp(this, 16), pv = Ui.dp(this, 12);
        row.setPadding(ph, pv, ph, pv);
        TextView tv = Ui.text(this, label, 16, theme.text, false);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(row, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 5), 0, Ui.dp(this, 5)));
    }
}
