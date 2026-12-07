package com.royalchess.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.royalchess.core.Fa;
import com.royalchess.core.GameConfig;
import com.royalchess.core.GameController;
import com.royalchess.core.MoveInfo;
import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Chess;
import com.royalchess.engine.Game;
import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * The game screen. It owns the {@link GameController}, shows its state and forwards touches.
 * All rules live in the controller; this class only draws, animates (one move at a time),
 * plays sounds and shows dialogs.
 */
public final class GameActivity extends Activity implements GameController.Listener, BoardView.Listener {

    static final String EXTRA_CONTINUE = "continue";
    static final String EXTRA_LEVEL = "level";
    static final String EXTRA_COLOR = "color";
    static final String EXTRA_MINUTES = "minutes";

    private static final long TICK_MS = 200;

    private Prefs prefs;
    private Theme theme;
    private final SoundFx sound = new SoundFx();
    private ThreadAiRunner runner;
    private GameController ctl;

    private BoardView board;
    private PieceViews.Captured capTop, capBottom;
    private TextView clockTop, clockBottom, advTop, advBottom, status;
    private LinearLayout cardTop, cardBottom;
    private TextView undoBtn;

    /** What the board currently shows; it can lag behind the controller while a move animates. */
    private final int[] shown = new int[64];

    private static final class Item {
        final MoveInfo info;
        final boolean instant;
        Item(MoveInfo info, boolean instant) { this.info = info; this.instant = instant; }
    }

    private final ArrayDeque<Item> queue = new ArrayDeque<>();
    private boolean animating;
    private boolean dropInProgress;
    private boolean overPending;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Dialog dialog;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (ctl != null) ctl.tick();
            handler.postDelayed(this, TICK_MS);
        }
    };

    // ------------------------------------------------------------------
    // lifecycle
    // ------------------------------------------------------------------

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Ui.rtl(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = new Prefs(this);
        theme = Themes.byId(prefs.themeId());
        runner = new ThreadAiRunner();

        GameController.TimeSource clock = new GameController.TimeSource() {
            @Override public long nowMs() { return SystemClock.elapsedRealtime(); }
        };

        // After the system killed the process the intent still says "new game": the saved game wins.
        boolean wantSaved = getIntent().getBooleanExtra(EXTRA_CONTINUE, false) || savedInstanceState != null;
        GameController c = null;
        if (wantSaved) {
            c = GameController.restore(prefs.loadGame(), runner, clock);
            if (c == null) {
                prefs.clearSavedGame();
                runner.shutdown();
                finish();
                return;
            }
        } else {
            AiLevel level = AiLevel.fromId(getIntent().getIntExtra(EXTRA_LEVEL, 1));
            int choice = getIntent().getIntExtra(EXTRA_COLOR, 0);
            int minutes = getIntent().getIntExtra(EXTRA_MINUTES, 0);
            int colorChoice = choice == 0 ? Chess.WHITE : choice == 1 ? Chess.BLACK : GameConfig.COLOR_RANDOM;
            c = new GameController(GameConfig.of(colorChoice, level, minutes * 60, new Random()), runner, clock);
        }
        ctl = c;
        ctl.setListener(this);

        buildUi();
        syncBoard();
        if (!wantSaved) prefs.saveGame(ctl.serialize());
    }

    @Override protected void onResume() {
        super.onResume();
        if (ctl == null) return;
        sound.setEnabled(prefs.sound());
        board.setOptions(prefs.coords(), prefs.hints(), prefs.animations());
        ctl.start();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, TICK_MS);
        updateClocks();
        updateStatus();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(ticker);
        if (ctl != null) {
            ctl.pause();
            saveNow();
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (dialog != null) dialog.dismiss();
        if (ctl != null) ctl.shutdown();
        if (runner != null) runner.shutdown();
        sound.release();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (dialog != null && dialog.isShowing()) {
            super.onBackPressed();
            return;
        }
        showMenu();
    }

    private void saveNow() {
        if (ctl.isOver()) prefs.clearSavedGame();
        else prefs.saveGame(ctl.serialize());
    }

    // ------------------------------------------------------------------
    // UI construction
    // ------------------------------------------------------------------

    private void buildUi() {
        int p = Ui.dp(this, 10);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(Ui.screenBackground(theme));
        root.setPadding(p, p, p, p);

        // opponent card (top)
        capTop = new PieceViews.Captured(this, theme);
        clockTop = clockView();
        advTop = Ui.text(this, "", 12, theme.gold, true);
        cardTop = card(Fa.COMPUTER + " (" + Fa.level(ctl.config().level) + ")", capTop, advTop, clockTop);
        root.addView(cardTop, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        status = Ui.text(this, "", 15, theme.text, true);
        status.setGravity(Gravity.CENTER);
        root.addView(status, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34), 0, Ui.dp(this, 2), 0, Ui.dp(this, 2)));

        // board
        FrameLayout holder = new FrameLayout(this);
        board = new BoardView(this, theme);
        board.setListener(this);
        board.setContentDescription("صفحهٔ شطرنج");
        board.setFlipped(ctl.playerColor() == Chess.BLACK);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        holder.addView(board, bp);
        root.addView(holder, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // player card (bottom)
        capBottom = new PieceViews.Captured(this, theme);
        clockBottom = clockView();
        advBottom = Ui.text(this, "", 12, theme.gold, true);
        cardBottom = card(Fa.YOU + " (" + (ctl.playerColor() == Chess.WHITE ? Fa.WHITE : Fa.BLACK) + ")",
                capBottom, advBottom, clockBottom);
        root.addView(cardBottom, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 4), 0, 0));

        // button bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        undoBtn = barButton(Fa.UNDO, new Runnable() { @Override public void run() { onUndo(); } });
        TextView history = barButton(Fa.HISTORY, new Runnable() { @Override public void run() { showHistory(); } });
        TextView restart = barButton(Fa.RESTART, new Runnable() { @Override public void run() { confirmRestart(); } });
        TextView menu = barButton(Fa.MENU, new Runnable() { @Override public void run() { showMenu(); } });
        bar.addView(undoBtn, barParams());
        bar.addView(history, barParams());
        bar.addView(restart, barParams());
        bar.addView(menu, barParams());
        root.addView(bar, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 8), 0, 0));

        setContentView(root);
    }

    private TextView clockView() {
        TextView tv = Ui.text(this, "۰۰:۰۰", 21, theme.text, true);
        tv.setGravity(Gravity.CENTER);
        tv.setMinWidth(Ui.dp(this, 88));
        tv.setBackground(Ui.rounded(0x55000000, Ui.dp(this, 10), 0, 0));
        tv.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        return tv;
    }

    private LinearLayout card(String name, View captured, TextView adv, TextView clock) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setBackground(cardBackground(false));
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.addView(Ui.text(this, name, 14, theme.text, true),
                Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout caps = new LinearLayout(this);
        caps.setOrientation(LinearLayout.HORIZONTAL);
        caps.setGravity(Gravity.CENTER_VERTICAL);
        caps.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        caps.addView(captured, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22)));
        caps.addView(adv, Ui.lpMargins(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Ui.dp(this, 6), 0, Ui.dp(this, 6), 0));
        col.addView(caps, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24)));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(clock, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private android.graphics.drawable.GradientDrawable cardBackground(boolean active) {
        return Ui.rounded(theme.panel, Ui.dp(this, 14), active ? theme.gold : theme.panelBorder,
                Math.max(1, Ui.dp(this, active ? 2f : 1f)));
    }

    private TextView barButton(String label, final Runnable action) {
        TextView b = Ui.button(this, theme, label, false);
        b.setTextSize(13);
        b.setPadding(Ui.dp(this, 4), Ui.dp(this, 11), Ui.dp(this, 4), Ui.dp(this, 11));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    private LinearLayout.LayoutParams barParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        return lp;
    }

    // ------------------------------------------------------------------
    // syncing the view with the controller
    // ------------------------------------------------------------------

    private boolean busy() {
        return animating || !queue.isEmpty();
    }

    /** Shows exactly what the controller holds (start, undo, restart). */
    private void syncBoard() {
        queue.clear();
        animating = false;
        overPending = false;
        board.stopAnimation();
        for (int sq = 0; sq < 64; sq++) shown[sq] = ctl.pieceAt(sq);
        board.setBoard(shown);
        board.setLastMove(ctl.lastMoveFrom(), ctl.lastMoveTo());
        board.setCheckSquare(ctl.checkedKingSquare());
        board.setSelection(-1, null);
        updateCaptured();
        updateStatus();
        updateClocks();
    }

    private void updateCaptured() {
        int ai = ctl.aiColor(), me = ctl.playerColor();
        int[] byAi = ctl.capturedBy(ai);   // pieces of the player's colour
        int[] byMe = ctl.capturedBy(me);   // pieces of the computer's colour
        capTop.set(byAi, me);
        capBottom.set(byMe, ai);
        int[] value = {0, 1, 3, 3, 5, 9, 0};
        int lead = 0;
        for (int t = 1; t <= 5; t++) lead += value[t] * (byMe[t] - byAi[t]);
        advBottom.setText(lead > 0 ? "+" + Fa.num(lead) : "");
        advTop.setText(lead < 0 ? "+" + Fa.num(-lead) : "");
    }

    private void updateClocks() {
        if (ctl == null) return;
        boolean down = ctl.hasClockLimit();
        long mine = ctl.clockMs(ctl.playerColor()), theirs = ctl.clockMs(ctl.aiColor());
        clockBottom.setText(down ? Fa.clockDown(mine) : Fa.clock(mine));
        clockTop.setText(down ? Fa.clockDown(theirs) : Fa.clock(theirs));
        boolean meActive = !ctl.isOver() && ctl.sideToMove() == ctl.playerColor();
        boolean aiActive = !ctl.isOver() && !meActive;
        paintClock(clockBottom, meActive, down && mine < 30_000);
        paintClock(clockTop, aiActive, down && theirs < 30_000);
    }

    private void paintClock(TextView tv, boolean active, boolean low) {
        tv.setTextColor(active ? (low ? theme.danger : theme.gold) : theme.textDim);
    }

    private void updateStatus() {
        if (ctl == null || status == null) return;
        if (ctl.isOver()) {
            Game.Result r = ctl.result();
            String t = Fa.resultTitle(r, ctl.playerColor());
            status.setText(t);
            status.setTextColor(Fa.playerWon(r, ctl.playerColor()) ? theme.success
                    : Fa.isDraw(r) ? theme.gold : theme.danger);
        } else {
            boolean inCheck = ctl.checkedKingSquare() >= 0;
            String prefix = inCheck ? Fa.CHECK + " " : "";
            boolean mine = ctl.sideToMove() == ctl.playerColor() && !ctl.isAiThinking();
            status.setText(prefix + (mine ? Fa.YOUR_TURN : Fa.THINKING));
            status.setTextColor(inCheck ? theme.danger : theme.text);
        }
        boolean mineTurn = !ctl.isOver() && ctl.sideToMove() == ctl.playerColor();
        cardBottom.setBackground(cardBackground(mineTurn));
        cardTop.setBackground(cardBackground(!ctl.isOver() && !mineTurn));
        boolean canUndo = ctl.canUndo() && !busy();
        undoBtn.setAlpha(canUndo ? 1f : 0.45f);
    }

    // ------------------------------------------------------------------
    // GameController.Listener
    // ------------------------------------------------------------------

    @Override public void onMoveMade(MoveInfo info) {
        queue.add(new Item(info, dropInProgress && info.byPlayer));
        saveNow();
        pump();
    }

    /** Plays queued moves one after the other so a fast reply never cuts a slide short. */
    private void pump() {
        if (animating) return;
        final Item item = queue.poll();
        if (item == null) {
            updateCaptured();
            updateStatus();
            maybeShowResult();
            return;
        }
        final MoveInfo mi = item.info;
        board.setBoard(shown);
        board.setSelection(-1, null);
        if (!item.instant && board.animationsEnabled()) {
            animating = true;
            board.animateMove(mi.from, mi.to, mi.piece, mi.captureSquare, mi.captured,
                    mi.rookFrom, mi.rookTo, mi.rookPiece(), new Runnable() {
                        @Override public void run() {
                            animating = false;
                            finishMove(mi);
                            pump();
                        }
                    });
        } else {
            finishMove(mi);
            pump();
        }
    }

    private void finishMove(MoveInfo mi) {
        mi.applyTo(shown);
        board.setBoard(shown);
        board.setLastMove(mi.from, mi.to);
        int checked = -1;
        if (mi.check) {
            int king = mi.piece > 0 ? -Chess.KING : Chess.KING; // the side that was just checked
            for (int sq = 0; sq < 64; sq++) if (shown[sq] == king) { checked = sq; break; }
        }
        board.setCheckSquare(checked);
        if (mi.mate) return; // the result sound plays with the dialog
        if (mi.check) sound.play(SoundFx.CHECK);
        else if (mi.promo != 0) sound.play(SoundFx.PROMOTE);
        else if (mi.isCastle()) sound.play(SoundFx.CASTLE);
        else if (mi.isCapture()) sound.play(SoundFx.CAPTURE);
        else sound.play(SoundFx.MOVE);
    }

    @Override public void onPositionReset() {
        dismissDialog();
        syncBoard();
        saveNow();
    }

    @Override public void onSelectionChanged() {
        int s = ctl.selectedSquare();
        if (s < 0) {
            board.setSelection(-1, null);
            return;
        }
        int[] kinds = new int[64];
        for (int sq = 0; sq < 64; sq++) {
            if (ctl.isTarget(sq)) {
                kinds[sq] = ctl.isCaptureTarget(sq) ? BoardPainter.HINT_CAPTURE : BoardPainter.HINT_MOVE;
            }
        }
        board.setSelection(s, kinds);
    }

    @Override public void onStatusChanged() {
        updateStatus();
    }

    @Override public void onClockChanged() {
        updateClocks();
    }

    @Override public void onPromotionRequested(int from, int to) {
        showPromotion();
    }

    @Override public void onGameOver(Game.Result result) {
        overPending = true;
        saveNow();
        maybeShowResult();
    }

    // ------------------------------------------------------------------
    // BoardView.Listener
    // ------------------------------------------------------------------

    @Override public boolean canPickup(int sq) {
        return !busy() && ctl.canMoveFrom(sq);
    }

    @Override public void onPickup(int sq) {
        if (ctl.selectedSquare() != sq) ctl.onSquareTapped(sq);
    }

    @Override public void onSquareClick(int sq) {
        if (!busy()) ctl.onSquareTapped(sq);
    }

    @Override public boolean onDrop(int from, int to) {
        if (busy()) return false;
        if (ctl.selectedSquare() != from) ctl.onSquareTapped(from);
        if (!ctl.isTarget(to)) {
            sound.play(SoundFx.ILLEGAL);
            return false;
        }
        dropInProgress = true; // the piece is already where the finger left it: no slide
        try {
            ctl.onSquareTapped(to);
        } finally {
            dropInProgress = false;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // buttons and dialogs
    // ------------------------------------------------------------------

    private void onUndo() {
        if (busy() || !ctl.canUndo()) return;
        ctl.undo();
    }

    private void confirmRestart() {
        showDialog(Ui.confirm(this, theme, Fa.RESTART, Fa.CONFIRM_RESTART,
                Fa.YES, new Runnable() { @Override public void run() { ctl.restart(); } },
                Fa.NO, null));
    }

    private void confirmResign() {
        showDialog(Ui.confirm(this, theme, Fa.RESIGN, Fa.CONFIRM_RESIGN,
                Fa.YES, new Runnable() { @Override public void run() { ctl.resign(); } },
                Fa.NO, null));
    }

    private void showDialog(Dialog d) {
        dismissDialog();
        if (isFinishing()) return;
        dialog = d;
        d.show();
    }

    private void dismissDialog() {
        if (dialog != null) {
            dialog.setOnCancelListener(null);
            dialog.setOnDismissListener(null);
            dialog.dismiss();
            dialog = null;
        }
    }

    private LinearLayout.LayoutParams fullRow(int topDp) {
        return Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, topDp), 0, 0);
    }

    private void showMenu() {
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog d = Ui.panelDialog(this, theme, Fa.MENU, body);

        TextView resume = Ui.button(this, theme, Fa.RESUME, true);
        resume.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.addView(resume, fullRow(0));

        final TextView snd = Ui.button(this, theme, soundLabel(), false);
        snd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !prefs.sound();
                prefs.setSound(on);
                sound.setEnabled(on);
                snd.setText(soundLabel());
            }
        });
        body.addView(snd, fullRow(8));

        if (!ctl.isOver()) {
            TextView resign = Ui.button(this, theme, Fa.RESIGN, false);
            resign.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    confirmResign();
                }
            });
            body.addView(resign, fullRow(8));
        }

        TextView home = Ui.button(this, theme, Fa.MAIN_MENU, false);
        home.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                finish();
            }
        });
        body.addView(home, fullRow(8));
        showDialog(d);
    }

    private String soundLabel() {
        return Fa.SOUND + ": " + (prefs.sound() ? "روشن" : "خاموش");
    }

    private void showHistory() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int n = ctl.moveCount();
        final Dialog d;
        if (n == 0) {
            TextView t = Ui.text(this, Fa.NO_MOVES, 15, theme.textDim, false);
            t.setGravity(Gravity.CENTER);
            body.addView(t, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            final ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            for (int i = 0; i < n; i += 2) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                row.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
                if ((i / 2) % 2 == 0) row.setBackground(Ui.rounded(0x22FFFFFF, Ui.dp(this, 8), 0, 0));
                row.addView(Ui.text(this, Fa.num(i / 2 + 1) + ".", 14, theme.gold, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.45f));
                row.addView(Ui.text(this, Fa.move(ctl.sanAt(i)), 14, theme.text, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.text(this, i + 1 < n ? Fa.move(ctl.sanAt(i + 1)) : "", 14, theme.text, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                list.addView(row, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            sv.addView(list);
            int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
            body.addView(sv, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, maxH));
            sv.post(new Runnable() { @Override public void run() { sv.fullScroll(View.FOCUS_DOWN); } });
        }
        d = Ui.panelDialog(this, theme, Fa.HISTORY, body);
        TextView close = Ui.button(this, theme, Fa.CLOSE, true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.addView(close, fullRow(12));
        showDialog(d);
    }

    private void showPromotion() {
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog d = Ui.panelDialog(this, theme, Fa.CHOOSE_PROMOTION, body);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int[] types = {Chess.QUEEN, Chess.ROOK, Chess.BISHOP, Chess.KNIGHT};
        int sign = ctl.playerColor() == Chess.WHITE ? 1 : -1;
        for (final int type : types) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(new PieceViews.Icon(this, theme, sign * type), Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 70)));
            TextView name = Ui.text(this, Fa.pieceName(type), 13, theme.text, false);
            name.setGravity(Gravity.CENTER);
            cell.addView(name, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    0, Ui.dp(this, 4), 0, 0));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.setOnCancelListener(null);
                    d.dismiss();
                    ctl.choosePromotion(type);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            row.addView(cell, lp);
        }
        body.addView(row, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface di) { ctl.cancelPromotion(); }
        });
        showDialog(d);
    }

    /** Shows the result once every queued move has been drawn, after a short pause on the final position. */
    private void maybeShowResult() {
        if (!overPending || busy()) return;
        overPending = false;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (!isFinishing() && ctl.isOver()) showResult();
            }
        }, 450);
    }

    private void showResult() {
        Game.Result r = ctl.result();
        int pc = ctl.playerColor();
        boolean won = Fa.playerWon(r, pc);
        sound.play(won ? SoundFx.WIN : Fa.isDraw(r) ? SoundFx.DRAW : SoundFx.LOSE);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog d = Ui.panelDialog(this, theme, Fa.GAME_RESULT, body);

        TextView title = Ui.text(this, Fa.resultTitle(r, pc), 20, won ? theme.success : Fa.isDraw(r) ? theme.gold : theme.danger, true);
        title.setGravity(Gravity.CENTER);
        body.addView(title, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView reason = Ui.text(this, Fa.resultReason(r, pc), 15, theme.text, false);
        reason.setGravity(Gravity.CENTER);
        body.addView(reason, fullRow(6));
        TextView count = Ui.text(this, Fa.num((ctl.moveCount() + 1) / 2) + " " + Fa.MOVES_SUFFIX, 13, theme.textDim, false);
        count.setGravity(Gravity.CENTER);
        body.addView(count, fullRow(4));

        TextView again = Ui.button(this, theme, Fa.PLAY_AGAIN, true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                ctl.restart();
            }
        });
        body.addView(again, fullRow(16));
        TextView review = Ui.button(this, theme, Fa.REVIEW_BOARD, false);
        review.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.addView(review, fullRow(8));
        TextView home = Ui.button(this, theme, Fa.MAIN_MENU, false);
        home.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                finish();
            }
        });
        body.addView(home, fullRow(8));
        showDialog(d);
    }
}
