package com.royalchess.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Registry of installed themes. Add future themes to {@link #ALL}. */
public final class Themes {
    private Themes() {}

    public static final String DEFAULT_ID = "royal";

    /** Navy and gold: the v1 theme. */
    public static final Theme ROYAL = new Theme(
            "royal", "شاهانه (سرمه‌ای و طلایی)",
            // chrome: bgTop bgBottom panel panelBorder gold goldDark text textDim danger success
            0xFF0D1636, 0xFF050A1F, 0xFF131E4A, 0xFFB98F34, 0xFFE8C45C, 0xFF9A7627,
            0xFFF6EDD0, 0xFFB5B2A3, 0xFFE05252, 0xFF5BC27A,
            // board frame
            0xFFF0CE6C, 0xFF8A6619, 0xFF0A1130, 0xFF2A2310,
            // squares light/dark
            0xFFEBDDB8, 0xFFD9C690, 0xFF3C5A9C, 0xFF2A4378,
            // highlights
            0xA0F3D45E, 0x66F3D45E, 0xB0E04848, 0x7A0D1636, 0xCCF3D45E,
            new Theme.PieceStyle(0xFFFFFCF2, 0xFFD6C48F, 0xFF121838, 0x00000000, 0xFF8A6A22),
            new Theme.PieceStyle(0xFF46527F, 0xFF0B1024, 0xFFE8C45C, 0xFF04071A, 0xFFE8C45C),
            PieceArt.CLASSIC);

    private static final List<Theme> ALL = new ArrayList<>();

    static {
        ALL.add(ROYAL);
    }

    public static List<Theme> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static Theme byId(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ROYAL;
    }
}
