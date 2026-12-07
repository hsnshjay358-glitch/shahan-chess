package com.royalchess.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.royalchess.core.GameController;
import com.royalchess.core.Fa;
import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Gfx;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

/** Main menu. */
public final class MainActivity extends Activity {

    private Prefs prefs;
    private Theme theme;
    private LinearLayout root;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Ui.rtl(this);
        prefs = new Prefs(this);
    }

    @Override protected void onResume() {
        super.onResume();
        theme = Themes.byId(prefs.themeId());
        build();
    }

    private void build() {
        final int p = Ui.dp(this, 24);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(Ui.screenBackground(theme));
        root.setPadding(p, Ui.dp(this, 36), p, Ui.dp(this, 20));

        LogoView logo = new LogoView(this, theme);
        root.addView(logo, Ui.lp(Ui.dp(this, 150), Ui.dp(this, 150)));

        TextView title = Ui.text(this, Fa.APP_NAME, 34, theme.gold, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView sub = Ui.text(this, Fa.TAGLINE, 14, theme.textDim, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View grow = new View(this);
        root.addView(grow, new LinearLayout.LayoutParams(0, 0, 1f));

        GameController saved = prefs.hasSavedGame() ? GameController.restore(prefs.loadGame(), null, null) : null;
        if (saved == null && prefs.hasSavedGame()) {
            prefs.clearSavedGame(); // corrupt or finished game: drop it silently
        }
        if (saved != null) {
            TextView cont = Ui.button(this, theme, Fa.CONTINUE, true);
            root.addView(cont, buttonParams());
            cont.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(MainActivity.this, GameActivity.class);
                    i.putExtra(GameActivity.EXTRA_CONTINUE, true);
                    startActivity(i);
                }
            });
            TextView info = Ui.text(this,
                    Fa.levelName(saved.config().level.id) + " • " + Fa.num((saved.moveCount() + 1) / 2) + " " + Fa.MOVES_SUFFIX,
                    12, theme.textDim, false);
            info.setGravity(Gravity.CENTER);
            root.addView(info, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, Ui.dp(this, 6)));
        }

        TextView newGame = Ui.button(this, theme, Fa.NEW_GAME, saved == null);
        TextView settings = Ui.button(this, theme, Fa.SETTINGS, false);
        TextView help = Ui.button(this, theme, Fa.HELP, false);
        TextView exit = Ui.button(this, theme, Fa.EXIT, false);
        root.addView(newGame, buttonParams());
        root.addView(settings, buttonParams());
        root.addView(help, buttonParams());
        root.addView(exit, buttonParams());

        newGame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, NewGameActivity.class)); }
        });
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        });
        help.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, HelpActivity.class)); }
        });
        exit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });

        TextView ver = Ui.text(this, Fa.VERSION_PREFIX + Fa.digits(BuildInfo.versionName(this)), 11, theme.textDim, false);
        ver.setGravity(Gravity.CENTER);
        root.addView(ver, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 10), 0, 0));

        setContentView(root);
    }

    private LinearLayout.LayoutParams buttonParams() {
        return Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
    }

    /** Gold ring with a knight: drawn with the same vector artwork as the pieces. */
    private static final class LogoView extends View {
        private final Theme theme;

        LogoView(Context c, Theme t) {
            super(c);
            theme = t;
        }

        @Override protected void onDraw(Canvas canvas) {
            AndroidGfx g = new AndroidGfx(canvas);
            float s = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            g.fillCircle(cx, cy, s * 0.48f, theme.gold);
            g.fillCircle(cx, cy, s * 0.44f, theme.bgTop);
            g.strokeCircle(cx, cy, s * 0.39f, s * 0.012f, theme.goldDark);
            float ps = s * 0.74f;
            BoardPainter.drawPiece(g, theme, 2, cx - ps / 2f, cy - ps / 2f - s * 0.02f, ps);
        }
    }
}
