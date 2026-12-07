package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

import java.util.Random;

/**
 * Alpha-beta searcher: iterative deepening, transposition table, quiescence,
 * killer/history ordering, null-move pruning and late move reductions.
 * One instance is meant to be used from a single thread at a time.
 */
public final class Searcher {
    static final int INF = 32000;
    static final int MATE = 30000;
    private static final int MAX_PLY = 96;

    private static final int FLAG_EXACT = 0, FLAG_LOWER = 1, FLAG_UPPER = 2;

    private final int ttMask;
    private final long[] ttKey;
    private final int[] ttMove;
    private final short[] ttScore;
    private final byte[] ttDepth;
    private final byte[] ttFlag;

    private final int[][] killers = new int[MAX_PLY + 2][2];
    private final int[][][] history = new int[2][64][64];
    private final int[][] moveBuf = new int[MAX_PLY + 2][256];
    private final int[][] scoreBuf = new int[MAX_PLY + 2][256];

    private Position pos;
    private long nodes;
    private long deadline;
    private volatile boolean cancelled;
    private boolean stop;
    private boolean useQuiesce;
    private boolean useNull;

    public long lastNodes;
    public int lastDepth;
    public int lastScore;

    public Searcher(int ttBits) {
        int size = 1 << ttBits;
        ttMask = size - 1;
        ttKey = new long[size];
        ttMove = new int[size];
        ttScore = new short[size];
        ttDepth = new byte[size];
        ttFlag = new byte[size];
    }

    public void clear() {
        java.util.Arrays.fill(ttKey, 0L);
        for (int[] k : killers) java.util.Arrays.fill(k, 0);
        for (int[][] h : history) for (int[] r : h) java.util.Arrays.fill(r, 0);
    }

    /** Asks a running search to stop as soon as possible (thread safe). */
    public void cancel() {
        cancelled = true;
    }

    /**
     * Searches the position and returns the chosen move (0 if there is none).
     * @param timeScale multiplier for the level's time budget (tests use small values)
     */
    public int findBestMove(Position root, AiLevel level, Random rnd, double timeScale) {
        pos = root.copy();
        cancelled = false;
        stop = false;
        nodes = 0;
        useQuiesce = level.quiesce;
        useNull = level.nullMove;
        deadline = System.nanoTime() + (long) (level.timeMs * timeScale * 1_000_000L);
        for (int[] k : killers) java.util.Arrays.fill(k, 0);

        int[] legal = pos.legalMoves();
        if (legal.length == 0) return 0;
        if (legal.length == 1) {
            lastDepth = 0;
            return legal[0];
        }
        int n = legal.length;
        int[] scores = new int[n];
        int[] ordered = legal.clone();
        orderRoot(ordered, 0);

        int bestMove = ordered[0];
        int[] lastScores = null;
        int[] lastMoves = null;
        int completedDepth = 0;

        for (int depth = 1; depth <= level.maxDepth; depth++) {
            if (level.noise > 0) {
                // exact score for every root move so that noise can be applied fairly
                boolean complete = true;
                for (int i = 0; i < n; i++) {
                    pos.makeMove(ordered[i]);
                    scores[i] = -negamax(depth - 1, -INF, INF, 1, true);
                    pos.unmakeMove();
                    if (stop) { complete = false; break; }
                }
                if (!complete && depth > 1) break;
                lastScores = scores.clone();
                lastMoves = ordered.clone();
                completedDepth = depth;
                sortByScore(ordered, scores);
            } else {
                int alpha = -INF;
                int iterBest = 0;
                int iterBestScore = -INF;
                boolean searchedOne = false;
                for (int i = 0; i < n; i++) {
                    int m = ordered[i];
                    pos.makeMove(m);
                    int score;
                    if (i == 0) {
                        score = -negamax(depth - 1, -INF, -alpha, 1, true);
                    } else {
                        score = -negamax(depth - 1, -alpha - 1, -alpha, 1, true);
                        if (score > alpha && !stop) score = -negamax(depth - 1, -INF, -alpha, 1, true);
                    }
                    pos.unmakeMove();
                    if (stop) break;
                    searchedOne = true;
                    if (score > iterBestScore) {
                        iterBestScore = score;
                        iterBest = m;
                        if (score > alpha) alpha = score;
                    }
                }
                if (searchedOne && iterBest != 0) {
                    bestMove = iterBest;
                    lastScore = iterBestScore;
                    if (!stop) completedDepth = depth;
                    // move best to the front for the next iteration
                    for (int i = 0; i < n; i++) {
                        if (ordered[i] == iterBest) {
                            System.arraycopy(ordered, 0, ordered, 1, i);
                            ordered[0] = iterBest;
                            break;
                        }
                    }
                }
                if (stop) break;
                if (iterBestScore >= MATE - MAX_PLY) break; // found forced mate
            }
            if (nanoExpired()) break;
        }
        lastNodes = nodes;
        lastDepth = completedDepth;

        if (level.noise > 0 && lastScores != null) {
            return pickWithNoise(lastMoves, lastScores, level.noise, rnd);
        }
        return bestMove;
    }

    private boolean nanoExpired() {
        return cancelled || System.nanoTime() >= deadline;
    }

    private int pickWithNoise(int[] moves, int[] scores, int noise, Random rnd) {
        int best = -INF * 2;
        int bestMove = moves[0];
        int top = -INF;
        for (int s : scores) top = Math.max(top, s);
        for (int i = 0; i < moves.length; i++) {
            int s = scores[i];
            // never randomise away a forced mate, never walk into a forced mate if avoidable
            if (top >= MATE - MAX_PLY) {
                if (s != top) continue;
            } else if (s <= -MATE + MAX_PLY) {
                continue;
            }
            int noisy = s + rnd.nextInt(2 * noise + 1) - noise;
            if (noisy > best) {
                best = noisy;
                bestMove = moves[i];
            }
        }
        lastScore = top;
        return bestMove;
    }

    private void orderRoot(int[] moves, int ttm) {
        int[] sc = new int[moves.length];
        for (int i = 0; i < moves.length; i++) sc[i] = moveScore(moves[i], ttm, 0);
        sortByScore(moves, sc);
    }

    /** Sorts moves descending by score (small arrays, insertion sort). */
    private static void sortByScore(int[] moves, int[] scores) {
        for (int i = 1; i < moves.length; i++) {
            int m = moves[i], s = scores[i];
            int j = i - 1;
            while (j >= 0 && scores[j] < s) {
                moves[j + 1] = moves[j];
                scores[j + 1] = scores[j];
                j--;
            }
            moves[j + 1] = m;
            scores[j + 1] = s;
        }
    }

    // ------------------------------------------------------------------

    private int moveScore(int m, int ttm, int ply) {
        if (m == ttm) return 2_000_000;
        int from = from(m), to = to(m);
        int victim = pos.b[to];
        if (flag(m) == FLAG_EP) victim = PAWN;
        int promo = promo(m);
        if (victim != 0 || promo != 0) {
            int s = 100_000;
            if (victim != 0) {
                int attacker = Math.abs(pos.b[from]);
                s += 10 * Evaluator.VALUE[Math.abs(victim)] - attacker;
            }
            if (promo != 0) s += 8 * Evaluator.VALUE[promo];
            return s;
        }
        if (ply < MAX_PLY) {
            if (m == killers[ply][0]) return 90_000;
            if (m == killers[ply][1]) return 89_000;
        }
        return history[pos.side][from][to];
    }

    private int negamax(int depth, int alpha, int beta, int ply, boolean allowNull) {
        if ((++nodes & 1023) == 0 && nanoExpired()) stop = true;
        if (stop) return 0;
        if (ply >= MAX_PLY) return Evaluator.evaluate(pos);

        if (pos.halfmove >= 100 || pos.repetitionCount() >= 2) return 0;

        boolean inCheck = pos.inCheck();
        if (inCheck) depth++;
        if (depth <= 0) {
            return useQuiesce ? quiesce(alpha, beta, ply, 0) : Evaluator.evaluate(pos);
        }

        // transposition table
        long key = pos.hash;
        int slot = (int) key & ttMask;
        int ttm = 0;
        if (ttKey[slot] == key) {
            ttm = ttMove[slot];
            if (ttDepth[slot] >= depth && ply > 0) {
                int s = ttScore[slot];
                if (s > MATE - MAX_PLY) s -= ply;
                else if (s < -MATE + MAX_PLY) s += ply;
                int f = ttFlag[slot];
                if (f == FLAG_EXACT) return s;
                if (f == FLAG_LOWER && s >= beta) return s;
                if (f == FLAG_UPPER && s <= alpha) return s;
            }
        }

        // null move pruning
        if (useNull && allowNull && !inCheck && depth >= 3 && beta < MATE - MAX_PLY
                && hasNonPawnMaterial(pos.side)) {
            pos.makeNullMove();
            int s = -negamax(depth - 3, -beta, -beta + 1, ply + 1, false);
            pos.unmakeNullMove();
            if (stop) return 0;
            if (s >= beta) return s >= MATE - MAX_PLY ? beta : s;
        }

        int[] moves = moveBuf[ply];
        int[] scores = scoreBuf[ply];
        int n = pos.generatePseudo(moves, false);
        for (int i = 0; i < n; i++) scores[i] = moveScore(moves[i], ttm, ply);

        int best = -INF;
        int bestMove = 0;
        int legal = 0;
        int origAlpha = alpha;

        for (int i = 0; i < n; i++) {
            // selection sort step
            int bi = i;
            for (int j = i + 1; j < n; j++) if (scores[j] > scores[bi]) bi = j;
            if (bi != i) {
                int tm = moves[i]; moves[i] = moves[bi]; moves[bi] = tm;
                int ts = scores[i]; scores[i] = scores[bi]; scores[bi] = ts;
            }
            int m = moves[i];
            boolean capture = pos.b[to(m)] != 0 || flag(m) == FLAG_EP;
            boolean quiet = !capture && promo(m) == 0;
            int us = pos.side;
            pos.makeMove(m);
            if (pos.isAttacked(pos.kingSq[us], us ^ 1)) {
                pos.unmakeMove();
                continue;
            }
            legal++;
            int score;
            if (legal == 1) {
                score = -negamax(depth - 1, -beta, -alpha, ply + 1, true);
            } else {
                int reduction = 0;
                if (depth >= 3 && legal > 4 && quiet && !inCheck && !pos.inCheck()) {
                    reduction = legal > 12 ? 2 : 1;
                }
                score = -negamax(depth - 1 - reduction, -alpha - 1, -alpha, ply + 1, true);
                if (score > alpha && (reduction > 0 || score < beta)) {
                    score = -negamax(depth - 1, -beta, -alpha, ply + 1, true);
                }
            }
            pos.unmakeMove();
            if (stop) return 0;

            if (score > best) {
                best = score;
                bestMove = m;
                if (score > alpha) {
                    alpha = score;
                    if (alpha >= beta) {
                        if (quiet) {
                            if (killers[ply][0] != m) {
                                killers[ply][1] = killers[ply][0];
                                killers[ply][0] = m;
                            }
                            int h = history[us][from(m)][to(m)] + depth * depth;
                            history[us][from(m)][to(m)] = Math.min(h, 80_000);
                        }
                        break;
                    }
                }
            }
        }

        if (legal == 0) return inCheck ? -MATE + ply : 0;

        int flag = best <= origAlpha ? FLAG_UPPER : (best >= beta ? FLAG_LOWER : FLAG_EXACT);
        int store = best;
        if (store > MATE - MAX_PLY) store += ply;
        else if (store < -MATE + MAX_PLY) store -= ply;
        ttKey[slot] = key;
        ttMove[slot] = bestMove;
        ttScore[slot] = (short) store;
        ttDepth[slot] = (byte) Math.min(depth, 100);
        ttFlag[slot] = (byte) flag;
        return best;
    }

    private int quiesce(int alpha, int beta, int ply, int qdepth) {
        if ((++nodes & 1023) == 0 && nanoExpired()) stop = true;
        if (stop) return 0;
        if (ply >= MAX_PLY) return Evaluator.evaluate(pos);

        boolean inCheck = qdepth < 3 && pos.inCheck();
        int stand = 0;
        if (!inCheck) {
            stand = Evaluator.evaluate(pos);
            if (stand >= beta) return stand;
            if (stand > alpha) alpha = stand;
        }

        int[] moves = moveBuf[ply];
        int[] scores = scoreBuf[ply];
        int n = pos.generatePseudo(moves, !inCheck);
        for (int i = 0; i < n; i++) scores[i] = moveScore(moves[i], 0, MAX_PLY);

        int best = inCheck ? -INF : stand;
        int legal = 0;
        for (int i = 0; i < n; i++) {
            int bi = i;
            for (int j = i + 1; j < n; j++) if (scores[j] > scores[bi]) bi = j;
            if (bi != i) {
                int tm = moves[i]; moves[i] = moves[bi]; moves[bi] = tm;
                int ts = scores[i]; scores[i] = scores[bi]; scores[bi] = ts;
            }
            int m = moves[i];
            if (!inCheck && promo(m) == 0) {
                int victim = Math.abs(pos.b[to(m)]);
                if (flag(m) == FLAG_EP) victim = PAWN;
                // delta pruning: even winning the victim cannot lift us to alpha
                if (stand + Evaluator.VALUE[victim] + 200 < alpha) continue;
            }
            int us = pos.side;
            pos.makeMove(m);
            if (pos.isAttacked(pos.kingSq[us], us ^ 1)) {
                pos.unmakeMove();
                continue;
            }
            legal++;
            int score = -quiesce(-beta, -alpha, ply + 1, qdepth + 1);
            pos.unmakeMove();
            if (stop) return 0;
            if (score > best) {
                best = score;
                if (score > alpha) {
                    alpha = score;
                    if (alpha >= beta) break;
                }
            }
        }
        if (inCheck && legal == 0) return -MATE + ply;
        return best;
    }

    private boolean hasNonPawnMaterial(int color) {
        int sign = color == WHITE ? 1 : -1;
        for (int s = 0; s < 64; s++) {
            int p = pos.b[s] * sign;
            if (p >= KNIGHT && p <= QUEEN) return true;
        }
        return false;
    }
}
