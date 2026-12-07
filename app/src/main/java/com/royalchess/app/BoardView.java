package com.royalchess.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Theme;

/**
 * The chess board: draws the themed board, highlights, hints and pieces, animates moves and
 * turns touches (tap, tap-tap and drag-and-drop) into callbacks. It never decides game rules.
 */
final class BoardView extends View {

    interface Listener {
        /** May a drag start from this square? (the user's own piece, user's turn) */
        boolean canPickup(int sq);
        /** A drag started from {@code sq}; the host should select it and show hints. */
        void onPickup(int sq);
        void onSquareClick(int sq);
        /** @return true if the host accepted the move */
        boolean onDrop(int from, int to);
    }

    private Theme theme;
    private Listener listener;

    private final int[] board = new int[64];
    private boolean flipped;
    private boolean showCoords = true;
    private boolean showHints = true;
    private boolean animate = true;

    private int selected = -1, lastFrom = -1, lastTo = -1, checkSq = -1;
    private final int[] hints = new int[64];

    private Bitmap baseBitmap;
    private PieceBitmaps pieces;
    private PieceBitmaps bigPieces;
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint fadePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private float size;
    private final AndroidGfx gfx = new AndroidGfx(null);

    // move animation
    private ValueAnimator animator;
    private float animT;
    private int animFrom = -1, animTo = -1, animPiece, animCapSq = -1, animCapPiece;
    private int animRookFrom = -1, animRookTo = -1, animRookPiece;

    // touch
    private int downSq = -1;
    private float downX, downY;
    private boolean dragging;
    private int dragFrom = -1;
    private float dragX, dragY;
    private final int touchSlop;

    BoardView(Context c, Theme theme) {
        super(c);
        this.theme = theme;
        this.touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    void setListener(Listener l) { listener = l; }

    void setTheme(Theme t) {
        theme = t;
        rebuildCaches();
        invalidate();
    }

    void setOptions(boolean coords, boolean hintsOn, boolean animations) {
        boolean coordsChanged = coords != showCoords;
        showCoords = coords;
        showHints = hintsOn;
        animate = animations;
        if (coordsChanged) {
            rebuildBase();
        }
        invalidate();
    }

    boolean animationsEnabled() { return animate; }

    void setFlipped(boolean f) {
        if (flipped != f) {
            flipped = f;
            rebuildBase();
            invalidate();
        }
    }

    void setBoard(int[] b) {
        System.arraycopy(b, 0, board, 0, 64);
        invalidate();
    }

    void setLastMove(int from, int to) {
        lastFrom = from;
        lastTo = to;
        invalidate();
    }

    void setCheckSquare(int sq) {
        checkSq = sq;
        invalidate();
    }

    /** @param kinds per-square {@link BoardPainter#HINT_NONE}/MOVE/CAPTURE, or null for none */
    void setSelection(int sq, int[] kinds) {
        selected = sq;
        if (kinds == null) java.util.Arrays.fill(hints, 0);
        else System.arraycopy(kinds, 0, hints, 0, 64);
        invalidate();
    }

    boolean isAnimating() { return animator != null && animator.isRunning(); }

    /** Stops a running slide without calling its end callback. */
    void stopAnimation() {
        cancelAnimation();
        invalidate();
    }

    /**
     * Slides a piece from one square to another. The board passed to {@link #setBoard} must be
     * the position BEFORE the move; the host sets the new position in {@code onEnd}.
     */
    void animateMove(int from, int to, int piece, int capSq, int capPiece,
                     int rookFrom, int rookTo, int rookPiece, final Runnable onEnd) {
        cancelAnimation();
        animFrom = from;
        animTo = to;
        animPiece = piece;
        animCapSq = capSq;
        animCapPiece = capPiece;
        animRookFrom = rookFrom;
        animRookTo = rookTo;
        animRookPiece = rookPiece;
        animT = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(230);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                animT = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean done;
            @Override public void onAnimationEnd(Animator a) {
                if (done) return;
                done = true;
                clearAnimState();
                if (onEnd != null) onEnd.run();
            }
        });
        animator.start();
    }

    private void cancelAnimation() {
        if (animator != null) {
            animator.removeAllListeners();
            animator.cancel();
            animator = null;
        }
        clearAnimState();
    }

    private void clearAnimState() {
        animFrom = animTo = animCapSq = animRookFrom = animRookTo = -1;
        animT = 0f;
    }

    @Override protected void onDetachedFromWindow() {
        cancelAnimation();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------
    // layout and caches
    // ------------------------------------------------------------------

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        int s = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? w : Math.min(w, h);
        setMeasuredDimension(s, s);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        size = Math.min(w, h);
        rebuildCaches();
    }

    private void rebuildCaches() {
        if (size <= 0) return;
        if (pieces != null) pieces.release();
        if (bigPieces != null) bigPieces.release();
        int cell = Math.max(8, (int) Math.ceil(BoardPainter.cell(size)));
        pieces = new PieceBitmaps(theme, cell);
        bigPieces = new PieceBitmaps(theme, Math.round(cell * 1.18f));
        rebuildBase();
    }

    private void rebuildBase() {
        if (size <= 0) return;
        if (baseBitmap != null) baseBitmap.recycle();
        int s = (int) size;
        baseBitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        BoardPainter.drawBase(new AndroidGfx(new Canvas(baseBitmap)), theme, size, flipped, showCoords);
    }

    // ------------------------------------------------------------------
    // drawing
    // ------------------------------------------------------------------

    private float sqX(int sq) { return BoardPainter.squareX(size, sq & 7, flipped); }
    private float sqY(int sq) { return BoardPainter.squareY(size, sq >> 3, flipped); }

    private void fillSquare(int sq, int color) {
        gfx.fillRect(sqX(sq), sqY(sq), BoardPainter.cell(size), BoardPainter.cell(size), color);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (baseBitmap == null || pieces == null) return;
        float cell = BoardPainter.cell(size);
        gfx.setCanvas(canvas);
        canvas.drawBitmap(baseBitmap, 0, 0, null);

        if (lastFrom >= 0) fillSquare(lastFrom, theme.lastMove);
        if (lastTo >= 0) fillSquare(lastTo, theme.lastMove);
        if (checkSq >= 0) fillSquare(checkSq, theme.check);
        if (selected >= 0) fillSquare(selected, theme.selected);

        if (showHints && selected >= 0) {
            for (int sq = 0; sq < 64; sq++) {
                if (hints[sq] != BoardPainter.HINT_NONE) {
                    boolean light = BoardPainter.isLight(sq & 7, sq >> 3);
                    BoardPainter.drawHint(gfx, theme, hints[sq], light, sqX(sq), sqY(sq), cell);
                }
            }
        }

        boolean animating = animFrom >= 0;
        for (int sq = 0; sq < 64; sq++) {
            int p = board[sq];
            if (p == 0) continue;
            if (animating && (sq == animFrom || sq == animRookFrom)) continue;
            if (dragging && sq == dragFrom) continue;
            if (animating && sq == animCapSq) {
                fadePaint.setAlpha((int) (255 * (1f - animT)));
                canvas.drawBitmap(pieces.get(p), sqX(sq), sqY(sq), fadePaint);
                continue;
            }
            canvas.drawBitmap(pieces.get(p), sqX(sq), sqY(sq), bmpPaint);
        }
        if (animating) {
            drawSliding(canvas, animPiece, animFrom, animTo);
            if (animRookFrom >= 0) drawSliding(canvas, animRookPiece, animRookFrom, animRookTo);
        }
        if (dragging && dragFrom >= 0 && board[dragFrom] != 0) {
            Bitmap big = bigPieces.get(board[dragFrom]);
            canvas.drawBitmap(big, dragX - big.getWidth() / 2f, dragY - big.getHeight() / 2f - cell * 0.35f, bmpPaint);
        }
    }

    private void drawSliding(Canvas canvas, int piece, int from, int to) {
        float x = sqX(from) + (sqX(to) - sqX(from)) * animT;
        float y = sqY(from) + (sqY(to) - sqY(from)) * animT;
        canvas.drawBitmap(pieces.get(piece), x, y, bmpPaint);
    }

    // ------------------------------------------------------------------
    // touch
    // ------------------------------------------------------------------

    private int hit(MotionEvent e) {
        return BoardPainter.hitTest(size, e.getX(), e.getY(), flipped);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (listener == null || isAnimating()) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downSq = hit(e);
                downX = e.getX();
                downY = e.getY();
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (downSq >= 0 && !dragging) {
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (dx * dx + dy * dy > touchSlop * touchSlop && listener.canPickup(downSq)) {
                        dragging = true;
                        dragFrom = downSq;
                        listener.onPickup(downSq);
                    }
                }
                if (dragging) {
                    dragX = e.getX();
                    dragY = e.getY();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    int to = hit(e);
                    int from = dragFrom;
                    dragging = false;
                    dragFrom = -1;
                    invalidate();
                    if (to >= 0 && to != from) listener.onDrop(from, to);
                } else if (downSq >= 0 && hit(e) == downSq) {
                    listener.onSquareClick(downSq);
                }
                downSq = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                dragFrom = -1;
                downSq = -1;
                invalidate();
                return true;
            default:
                return true;
        }
    }
}
