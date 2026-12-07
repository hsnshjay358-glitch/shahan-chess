package com.royalchess.app;

import android.os.Handler;
import android.os.Looper;

import com.royalchess.core.AiRunner;
import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Game;
import com.royalchess.engine.Searcher;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Runs the computer's search on one low-priority worker thread and delivers the move on the UI thread. */
final class ThreadAiRunner implements AiRunner {

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final ExecutorService exec = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable r) {
            Thread t = new Thread(null, r, "chess-ai", 2L * 1024 * 1024);
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        }
    });

    private volatile Searcher searcher; // created lazily on the worker thread
    private int searcherBits = -1;
    private volatile int token;         // bumped on the UI thread to invalidate older searches

    @Override public void search(final Game snapshot, final AiLevel level, final Callback callback) {
        final int mine = ++token;
        exec.execute(new Runnable() {
            @Override public void run() {
                if (mine != token) return; // cancelled while still queued
                int move = 0;
                try {
                    Searcher s = searcher;
                    if (s == null || searcherBits != level.ttBits) {
                        s = new Searcher(level.ttBits);
                        searcherBits = level.ttBits;
                        searcher = s;
                    }
                    move = snapshot.computeAiMove(s, level, rnd, 1.0);
                } catch (RuntimeException | OutOfMemoryError e) {
                    move = 0; // the controller falls back to the first legal move
                }
                final int result = move;
                main.post(new Runnable() {
                    @Override public void run() {
                        if (mine == token) callback.onMove(result);
                    }
                });
            }
        });
    }

    @Override public void cancel() {
        token++;
        Searcher s = searcher;
        if (s != null) s.cancel();
    }

    /** Stops the worker for good (screen closed). */
    void shutdown() {
        cancel();
        exec.shutdownNow();
    }
}
