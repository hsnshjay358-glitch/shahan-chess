package com.royalchess.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.royalchess.core.Fa;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

/** Persian guide: controls and the rules the game enforces. */
public final class HelpActivity extends Activity {

    private static final String[][] SECTIONS = {
            {"نحوه‌ی بازی",
                    "برای حرکت دادن مهره، روی آن بزنید و سپس روی خانه‌ی مقصد بزنید؛ یا مهره را بکشید و رها کنید. "
                            + "خانه‌های مجاز با نقطه نشان داده می‌شوند و خانه‌های گرفتن مهره با حلقه."},
            {"کیش و مات",
                    "اگر شاه در معرض حمله باشد «کیش» است و باید فوراً از آن دفاع کنید. "
                            + "اگر راه دفاعی نباشد «مات» است و بازی تمام می‌شود. "
                            + "حرکتی که شاه خودتان را در معرض حمله بگذارد مجاز نیست."},
            {"قلعه رفتن",
                    "اگر شاه و رخ هنوز حرکت نکرده‌اند، بین آن‌ها خانه‌ی خالی باشد و شاه در کیش نباشد و از خانه‌ی تحت حمله عبور نکند، "
                            + "با حرکت دادن شاه دو خانه به سمت رخ، قلعه می‌روید."},
            {"آن‌پاسان",
                    "اگر سرباز حریف از خانه‌ی اول دو خانه جلو بیاید و کنار سرباز شما بایستد، "
                            + "فقط در همان نوبت می‌توانید آن را مثل اینکه یک خانه رفته باشد بزنید."},
            {"ترفیع سرباز",
                    "وقتی سرباز به آخرین ردیف برسد، یکی از وزیر، رخ، فیل یا اسب را برای جایگزینی انتخاب می‌کنید."},
            {"مساوی",
                    "بازی در این حالت‌ها مساوی می‌شود: پات (نوبت شماست ولی هیچ حرکت قانونی ندارید و در کیش نیستید)، "
                            + "تکرار سه‌باره‌ی یک وضعیت، گذشتن پنجاه حرکت بدون گرفتن مهره و حرکت سرباز، "
                            + "و نبودن مهره‌ی کافی برای مات کردن."},
            {"سطح‌های بازی",
                    "آسان: گاهی اشتباه می‌کند و برای شروع مناسب است. "
                            + "متوسط: تاکتیک‌های ساده را می‌بیند. "
                            + "سخت: چند حرکت جلوتر را بررسی می‌کند و بازی دقیقی دارد."},
            {"ذخیره و ادامه",
                    "بازی هر بار که از آن خارج می‌شوید خودکار ذخیره می‌شود و از منوی اصلی با «ادامه بازی» ادامه می‌یابد."},
            {"فونت",
                    "این برنامه از فونت آزاد DejaVu Sans استفاده می‌کند (متن مجوز در برنامه همراه است)."}
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Ui.rtl(this);
        Theme t = Themes.byId(new Prefs(this).themeId());
        int p = Ui.dp(this, 22);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        outer.setBackground(Ui.screenBackground(t));
        outer.setPadding(p, Ui.dp(this, 28), p, p);

        TextView title = Ui.text(this, Fa.HELP, 26, t.gold, true);
        title.setGravity(Gravity.CENTER);
        outer.addView(title, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (String[] s : SECTIONS) {
            TextView h = Ui.text(this, s[0], 17, t.gold, true);
            list.addView(h, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    0, Ui.dp(this, 16), 0, Ui.dp(this, 4)));
            TextView b = Ui.text(this, s[1], 15, t.text, false);
            b.setLineSpacing(0, 1.25f);
            list.addView(b, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sv.addView(list, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView back = Ui.button(this, t, Fa.BACK, true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        outer.addView(back, Ui.lpMargins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, Ui.dp(this, 12), 0, 0));
        setContentView(outer);
    }
}
