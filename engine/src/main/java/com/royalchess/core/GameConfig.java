package com.royalchess.core;

import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Chess;

import java.util.Random;

/** Immutable description of one game session (who plays which colour, difficulty, clock). */
public final class GameConfig {
    public static final int COLOR_RANDOM = -1;

    public final int playerColor; // Chess.WHITE or Chess.BLACK
    public final AiLevel level;
    /** 0 = no limit (clocks count up), otherwise each side's starting time in seconds. */
    public final int clockSeconds;

    public GameConfig(int playerColor, AiLevel level, int clockSeconds) {
        if (playerColor != Chess.WHITE && playerColor != Chess.BLACK) {
            throw new IllegalArgumentException("colour must be resolved before creating a config");
        }
        this.playerColor = playerColor;
        this.level = level;
        this.clockSeconds = Math.max(0, clockSeconds);
    }

    /** Resolves {@link #COLOR_RANDOM} using the given generator. */
    public static GameConfig of(int colorChoice, AiLevel level, int clockSeconds, Random rnd) {
        int c = colorChoice == COLOR_RANDOM ? (rnd.nextBoolean() ? Chess.WHITE : Chess.BLACK) : colorChoice;
        return new GameConfig(c, level, clockSeconds);
    }
}
