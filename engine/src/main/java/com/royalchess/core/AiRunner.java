package com.royalchess.core;

import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Game;

/**
 * Runs the computer's search somewhere (a worker thread on Android, inline in tests).
 * The callback must be delivered on the thread that owns the {@link GameController}.
 */
public interface AiRunner {
    interface Callback {
        void onMove(int move);
    }

    /** Starts a search on a private copy of the game. */
    void search(Game snapshot, AiLevel level, Callback callback);

    /** Aborts a running search; its callback must not be invoked afterwards. */
    void cancel();
}
