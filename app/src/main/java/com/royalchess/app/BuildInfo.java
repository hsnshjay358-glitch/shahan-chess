package com.royalchess.app;

import android.content.Context;
import android.content.pm.PackageInfo;

/** Reads the version name from the installed package so it is defined only in build.gradle. */
final class BuildInfo {
    private BuildInfo() {}

    static String versionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }
}
