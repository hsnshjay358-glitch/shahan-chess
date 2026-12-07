package com.royalchess.app;

import android.content.Context;
import android.content.SharedPreferences;

import com.royalchess.theme.Themes;

/** Settings and the single saved game, stored in private SharedPreferences. */
final class Prefs {

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("shahan_chess", Context.MODE_PRIVATE);
    }

    boolean sound() { return sp.getBoolean("sound", true); }
    void setSound(boolean v) { sp.edit().putBoolean("sound", v).apply(); }

    boolean hints() { return sp.getBoolean("hints", true); }
    void setHints(boolean v) { sp.edit().putBoolean("hints", v).apply(); }

    boolean animations() { return sp.getBoolean("anim", true); }
    void setAnimations(boolean v) { sp.edit().putBoolean("anim", v).apply(); }

    boolean coords() { return sp.getBoolean("coords", true); }
    void setCoords(boolean v) { sp.edit().putBoolean("coords", v).apply(); }

    String themeId() { return sp.getString("theme", Themes.DEFAULT_ID); }
    void setThemeId(String id) { sp.edit().putString("theme", id).apply(); }

    // last choices on the new-game screen
    int lastLevel() { return sp.getInt("last_level", 1); }
    int lastColor() { return sp.getInt("last_color", 0); }
    int lastMinutes() { return sp.getInt("last_minutes", 0); }
    void setLastChoices(int level, int color, int minutes) {
        sp.edit().putInt("last_level", level).putInt("last_color", color).putInt("last_minutes", minutes).apply();
    }

    boolean hasSavedGame() {
        return sp.getString("save_game", null) != null;
    }

    /** The controller's serialised game ("RC1..."), or null. */
    String loadGame() {
        return sp.getString("save_game", null);
    }

    void saveGame(String serialized) {
        sp.edit().putString("save_game", serialized).apply();
    }

    void clearSavedGame() {
        sp.edit().remove("save_game").apply();
    }
}
