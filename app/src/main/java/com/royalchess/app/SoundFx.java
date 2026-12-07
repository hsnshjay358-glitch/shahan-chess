package com.royalchess.app;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.Random;

/**
 * Game sounds synthesised in code (no audio files, no permissions, tiny APK).
 * Every call is wrapped so audio problems can never crash the game.
 */
final class SoundFx {
    static final int MOVE = 0, CAPTURE = 1, CHECK = 2, CASTLE = 3, PROMOTE = 4,
            WIN = 5, LOSE = 6, DRAW = 7, ILLEGAL = 8, COUNT = 9;

    private static final int RATE = 22050;

    private final AudioTrack[] tracks = new AudioTrack[COUNT];
    private boolean enabled = true;

    void setEnabled(boolean on) { enabled = on; }

    void play(int id) {
        if (!enabled || id < 0 || id >= COUNT) return;
        try {
            AudioTrack t = tracks[id];
            if (t == null) {
                t = build(id);
                if (t == null) return;
                tracks[id] = t;
            }
            t.stop();
            t.reloadStaticData();
            t.play();
        } catch (RuntimeException ignored) {
            // sound is optional
        }
    }

    void release() {
        for (int i = 0; i < tracks.length; i++) {
            try {
                if (tracks[i] != null) tracks[i].release();
            } catch (RuntimeException ignored) {
                // nothing to do
            }
            tracks[i] = null;
        }
    }

    @SuppressWarnings("deprecation")
    private AudioTrack build(int id) {
        short[] pcm = synth(id);
        AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT, pcm.length * 2, AudioTrack.MODE_STATIC);
        if (t.write(pcm, 0, pcm.length) <= 0) {
            t.release();
            return null;
        }
        return t;
    }

    // ------------------------------------------------------------------
    // synthesis
    // ------------------------------------------------------------------

    private static short[] synth(int id) {
        switch (id) {
            case MOVE: return tap(0.09, 190, 0.8, 0);
            case CAPTURE: return mix(tap(0.16, 140, 1.0, 0), tap(0.16, 230, 0.8, 0.045));
            case CHECK: return mix(beep(0.09, 880, 0.55, 0), beep(0.12, 1175, 0.55, 0.11));
            case CASTLE: return mix(tap(0.2, 190, 0.8, 0), tap(0.2, 150, 0.8, 0.10));
            case PROMOTE: return mix(beep(0.08, 523, 0.5, 0), beep(0.08, 659, 0.5, 0.07),
                    beep(0.08, 784, 0.5, 0.14), beep(0.16, 1047, 0.5, 0.21));
            case WIN: return mix(beep(0.16, 523, 0.5, 0), beep(0.16, 659, 0.5, 0.15),
                    beep(0.16, 784, 0.5, 0.30), beep(0.34, 1047, 0.5, 0.45));
            case LOSE: return mix(beep(0.2, 392, 0.5, 0), beep(0.2, 330, 0.5, 0.2),
                    beep(0.4, 262, 0.5, 0.4));
            case DRAW: return mix(beep(0.2, 440, 0.45, 0), beep(0.3, 440, 0.45, 0.25));
            default: return beep(0.1, 120, 0.5, 0);
        }
    }

    /** Wooden "tap": a decaying low sine plus a short noise click. */
    private static short[] tap(double dur, double freq, double gain, double delay) {
        int lead = (int) (delay * RATE);
        int n = lead + (int) (dur * RATE);
        short[] out = new short[n];
        Random rnd = new Random(7);
        for (int i = lead; i < n; i++) {
            double t = (i - lead) / (double) RATE;
            double body = Math.sin(2 * Math.PI * freq * t) * Math.exp(-t * 38);
            double click = (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 160) * 0.7;
            out[i] = (short) clamp((body + click) * gain * 24000);
        }
        return out;
    }

    private static short[] beep(double dur, double freq, double gain, double delay) {
        int lead = (int) (delay * RATE);
        int n = lead + (int) (dur * RATE);
        short[] out = new short[n];
        for (int i = lead; i < n; i++) {
            double t = (i - lead) / (double) RATE;
            double env = Math.min(1.0, t * 220) * Math.exp(-t * (3.0 / Math.max(dur, 0.05)));
            out[i] = (short) clamp(Math.sin(2 * Math.PI * freq * t) * env * gain * 22000);
        }
        return out;
    }

    private static short[] mix(short[]... parts) {
        int n = 0;
        for (short[] p : parts) n = Math.max(n, p.length);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            int s = 0;
            for (short[] p : parts) if (i < p.length) s += p[i];
            out[i] = (short) clamp(s);
        }
        return out;
    }

    private static double clamp(double v) {
        return Math.max(-32767, Math.min(32767, v));
    }
}
