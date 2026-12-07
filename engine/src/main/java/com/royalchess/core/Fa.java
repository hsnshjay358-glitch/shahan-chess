package com.royalchess.core;

import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Chess;
import com.royalchess.engine.Game;

/**
 * Every user-visible Persian string plus number/clock/move/result formatting. It lives in the
 * pure-Java module so the formatting logic is unit tested on a plain JVM.
 */
public final class Fa {
    private Fa() {}

    public static final String APP_NAME = "شطرنج شاهان";
    public static final String TAGLINE = "بازی شطرنج کامل و آفلاین";

    // main menu
    public static final String CONTINUE = "ادامه بازی";
    public static final String NEW_GAME = "بازی جدید";
    public static final String SETTINGS = "تنظیمات";
    public static final String HELP = "راهنما";
    public static final String EXIT = "خروج";

    // new game
    public static final String DIFFICULTY = "سطح سختی";
    public static final String EASY = "آسان";
    public static final String MEDIUM = "متوسط";
    public static final String HARD = "سخت";
    public static final String PIECE_COLOR = "رنگ مهره‌های شما";
    public static final String WHITE = "سفید";
    public static final String BLACK = "سیاه";
    public static final String RANDOM = "تصادفی";
    public static final String TIMER = "زمان‌سنج";
    public static final String NO_TIMER = "بدون محدودیت";
    public static final String START = "شروع بازی";
    public static final String BACK = "بازگشت";
    public static final String CONFIRM_REPLACE_SAVE = "بازی ذخیره‌شده‌ی قبلی با بازی جدید جایگزین می‌شود. ادامه می‌دهید؟";

    // game screen
    public static final String COMPUTER = "کامپیوتر";
    public static final String YOU = "شما";
    public static final String UNDO = "برگشت";
    public static final String HISTORY = "تاریخچه";
    public static final String RESTART = "شروع مجدد";
    public static final String MENU = "منو";
    public static final String YOUR_TURN = "نوبت شماست";
    public static final String THINKING = "کامپیوتر در حال فکر کردن…";
    public static final String CHECK = "کیش!";
    public static final String RESUME = "ادامه بازی";
    public static final String RESIGN = "تسلیم";
    public static final String MAIN_MENU = "بازگشت به منوی اصلی";
    public static final String CONFIRM_RESTART = "بازی فعلی از ابتدا شروع شود؟";
    public static final String CONFIRM_RESIGN = "آیا می‌خواهید تسلیم شوید؟";
    public static final String YES = "بله";
    public static final String NO = "خیر";
    public static final String CHOOSE_PROMOTION = "مهره‌ی ترفیع را انتخاب کنید";
    public static final String NO_MOVES = "هنوز حرکتی انجام نشده است";
    public static final String CLOSE = "بستن";
    public static final String GAME_RESULT = "نتیجه‌ی بازی";
    public static final String REVIEW_BOARD = "بازبینی صفحه";
    public static final String PLAY_AGAIN = "بازی دوباره";
    public static final String MOVES_SUFFIX = "حرکت";

    // settings
    public static final String SOUND = "صدا";
    public static final String HINTS = "نمایش حرکت‌های مجاز";
    public static final String ANIMATIONS = "انیمیشن حرکت مهره‌ها";
    public static final String COORDS = "نمایش مختصات صفحه";
    public static final String THEME = "تم شطرنج";
    public static final String DELETE_SAVE = "حذف بازی ذخیره‌شده";
    public static final String SAVE_DELETED = "بازی ذخیره‌شده حذف شد";
    public static final String NO_SAVE = "بازی ذخیره‌شده‌ای وجود ندارد";
    public static final String ABOUT = "درباره‌ی بازی";
    public static final String ABOUT_TEXT = "شطرنج شاهان — نسخه‌ی ";
    public static final String VERSION_PREFIX = "نسخه ";

    // ------------------------------------------------------------------
    // names
    // ------------------------------------------------------------------

    public static String levelName(int id) {
        return id == 0 ? EASY : (id == 1 ? MEDIUM : HARD);
    }

    public static String level(AiLevel l) {
        return levelName(l.id);
    }

    public static String pieceName(int type) {
        switch (type) {
            case Chess.PAWN: return "پیاده";
            case Chess.KNIGHT: return "اسب";
            case Chess.BISHOP: return "فیل";
            case Chess.ROOK: return "رخ";
            case Chess.QUEEN: return "وزیر";
            case Chess.KING: return "شاه";
            default: return "";
        }
    }

    // ------------------------------------------------------------------
    // numbers and clocks
    // ------------------------------------------------------------------

    private static final char[] FA_DIGITS = {'۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'};

    /** Replaces ASCII digits by Persian digits, leaving everything else untouched. */
    public static String digits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? FA_DIGITS[c - '0'] : c);
        }
        return sb.toString();
    }

    public static String num(long n) {
        return digits(Long.toString(n));
    }

    /** Elapsed time, rounded down: mm:ss (or h:mm:ss), Persian digits. Negative shows as zero. */
    public static String clock(long ms) {
        return format(Math.max(0, ms) / 1000);
    }

    /** Remaining time for a countdown, rounded up so it never shows 00:00 before the flag falls. */
    public static String clockDown(long ms) {
        return format((Math.max(0, ms) + 999) / 1000);
    }

    private static String format(long totalSec) {
        long h = totalSec / 3600, m = (totalSec % 3600) / 60, s = totalSec % 60;
        String t = h > 0
                ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(java.util.Locale.US, "%02d:%02d", m, s);
        return digits(t);
    }

    public static String clockOption(int seconds) {
        return seconds <= 0 ? NO_TIMER : num(seconds / 60) + " دقیقه";
    }

    // ------------------------------------------------------------------
    // moves
    // ------------------------------------------------------------------

    /**
     * Converts SAN ("Nf3", "exd5", "O-O", "e8=Q+") into Persian words with Latin square names,
     * e.g. "اسب f3", "پیاده e×d5", "قلعه کوتاه", "پیاده e8 (وزیر) +".
     */
    public static String move(String san) {
        String suffix = "";
        String s = san;
        while (!s.isEmpty() && (s.endsWith("+") || s.endsWith("#"))) {
            suffix = s.charAt(s.length() - 1) == '#' ? " #" : " +";
            s = s.substring(0, s.length() - 1);
        }
        if (s.equals("O-O")) return "قلعه کوتاه" + suffix;
        if (s.equals("O-O-O")) return "قلعه بلند" + suffix;
        String name;
        char first = s.isEmpty() ? ' ' : s.charAt(0);
        int idx = "NBRQK".indexOf(first);
        if (idx >= 0) {
            name = pieceName(new int[]{Chess.KNIGHT, Chess.BISHOP, Chess.ROOK, Chess.QUEEN, Chess.KING}[idx]);
            s = s.substring(1);
        } else {
            name = pieceName(Chess.PAWN);
        }
        String promo = "";
        int eq = s.indexOf('=');
        if (eq >= 0) {
            int pt = eq + 1 < s.length() ? "NBRQ".indexOf(s.charAt(eq + 1)) : -1;
            if (pt >= 0) {
                promo = " (" + pieceName(new int[]{Chess.KNIGHT, Chess.BISHOP, Chess.ROOK, Chess.QUEEN}[pt]) + ")";
            }
            s = s.substring(0, eq);
        }
        s = s.replace("x", "×");
        return name + " " + s + promo + suffix;
    }

    // ------------------------------------------------------------------
    // results
    // ------------------------------------------------------------------

    /** Headline for the result dialog from the human player's point of view. */
    public static String resultTitle(Game.Result r, int playerColor) {
        switch (r) {
            case WHITE_WINS_MATE: case WHITE_WINS_TIME: case BLACK_RESIGNED:
                return playerColor == Chess.WHITE ? "تبریک! شما برنده شدید" : "متأسفیم، شما باختید";
            case BLACK_WINS_MATE: case BLACK_WINS_TIME: case WHITE_RESIGNED:
                return playerColor == Chess.BLACK ? "تبریک! شما برنده شدید" : "متأسفیم، شما باختید";
            case STALEMATE: case DRAW_INSUFFICIENT: case DRAW_REPETITION: case DRAW_FIFTY:
                return "بازی مساوی شد";
            default:
                return "";
        }
    }

    public static String resultReason(Game.Result r, int playerColor) {
        switch (r) {
            case WHITE_WINS_MATE: case BLACK_WINS_MATE: return "کیش و مات";
            case WHITE_WINS_TIME:
                return playerColor == Chess.WHITE ? "زمان کامپیوتر تمام شد" : "زمان شما تمام شد";
            case BLACK_WINS_TIME:
                return playerColor == Chess.BLACK ? "زمان کامپیوتر تمام شد" : "زمان شما تمام شد";
            case WHITE_RESIGNED:
                return playerColor == Chess.WHITE ? "شما تسلیم شدید" : "کامپیوتر تسلیم شد";
            case BLACK_RESIGNED:
                return playerColor == Chess.BLACK ? "شما تسلیم شدید" : "کامپیوتر تسلیم شد";
            case STALEMATE: return "پات؛ شاه حرکت قانونی ندارد";
            case DRAW_INSUFFICIENT: return "مهره‌ی کافی برای مات کردن وجود ندارد";
            case DRAW_REPETITION: return "تکرار سه‌باره‌ی یک وضعیت";
            case DRAW_FIFTY: return "قانون پنجاه حرکت";
            default: return "";
        }
    }

    /** True when the result is a win for the human player. */
    public static boolean playerWon(Game.Result r, int playerColor) {
        switch (r) {
            case WHITE_WINS_MATE: case WHITE_WINS_TIME: case BLACK_RESIGNED:
                return playerColor == Chess.WHITE;
            case BLACK_WINS_MATE: case BLACK_WINS_TIME: case WHITE_RESIGNED:
                return playerColor == Chess.BLACK;
            default:
                return false;
        }
    }

    public static boolean isDraw(Game.Result r) {
        return r == Game.Result.STALEMATE || r == Game.Result.DRAW_INSUFFICIENT
                || r == Game.Result.DRAW_REPETITION || r == Game.Result.DRAW_FIFTY;
    }
}
