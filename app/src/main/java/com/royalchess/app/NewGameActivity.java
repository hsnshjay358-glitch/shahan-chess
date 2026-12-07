package com.royalchess.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.royalchess.core.Fa;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

/** Choose difficulty, piece colour and timer, then start. */
public final class NewGameActivity extends Activity {

    private static final int[] MINUTES = {0, 5, 10, 30};

    private int level, color, minutesIndex;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Ui.rtl(this);
        final Prefs prefs = new Prefs(this);
        final Theme t = Themes.byId(prefs.themeId());

        level = prefs.lastLevel();
        color = prefs.lastColor();
        minutesIndex = 0;
        for (int i = 0; i < MINUTES.length; i++) if (MINUTES[i] == prefs.lastMinutes()) minutesIndex = i;

        int p = Ui.dp(this, 22);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(Ui.screenBackground(t));
        root.setPadding(p, Ui.dp(this, 28), p, p);

        TextView title = Ui.text(this, Fa.NEW_GAME, 26, t.gold, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(Ui.spacer(this, 22));

        addGroup(root, t, Fa.DIFFICULTY, new String[]{Fa.EASY, Fa.MEDIUM, Fa.HARD}, level, new Ui.OnSelect() {
            @Override public void onSelect(int i) { level = i; }
        });
        addGroup(root, t, Fa.PIECE_COLOR, new String[]{Fa.WHITE, Fa.BLACK, Fa.RANDOM}, color, new Ui.OnSelect() {
            @Override public void onSelect(int i) { color = i; }
        });
        String[] timeLabels = new String[MINUTES.length];
        for (int i = 0; i < MINUTES.length; i++) {
            timeLabels[i] = Fa.clockOption(MINUTES[i] * 60);
        }
        addGroup(root, t, Fa.TIMER, timeLabels, minutesIndex, new Ui.OnSelect() {
            @Override public void onSelect(int i) { minutesIndex = i; }
        });

        View grow = new View(this);
        root.addView(grow, new LinearLayout.LayoutParams(0, 0, 1f));

        TextView start = Ui.button(this, t, Fa.START, true);
        TextView back = Ui.button(this, t, Fa.BACK, false);
        root.addView(start, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, 0, 0, Ui.dp(this, 10)));
        root.addView(back, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (prefs.hasSavedGame()) {
                    Ui.confirm(NewGameActivity.this, t, Fa.NEW_GAME, Fa.CONFIRM_REPLACE_SAVE,
                            Fa.YES, new Runnable() { @Override public void run() { launch(prefs); } },
                            Fa.NO, null).show();
                } else {
                    launch(prefs);
                }
            }
        });
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        setContentView(root);
    }

    private void launch(Prefs prefs) {
        prefs.setLastChoices(level, color, MINUTES[minutesIndex]);
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_CONTINUE, false);
        i.putExtra(GameActivity.EXTRA_LEVEL, level);
        i.putExtra(GameActivity.EXTRA_COLOR, color);
        i.putExtra(GameActivity.EXTRA_MINUTES, MINUTES[minutesIndex]);
        startActivity(i);
        finish();
    }

    private void addGroup(LinearLayout root, Theme t, String label, String[] items, int selected, Ui.OnSelect cb) {
        TextView l = Ui.text(this, label, 15, t.text, true);
        root.addView(l, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, 0, 0, Ui.dp(this, 8)));
        root.addView(Ui.segmented(this, t, items, selected, cb),
                Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        0, 0, 0, Ui.dp(this, 22)));
    }
}
