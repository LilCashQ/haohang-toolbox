package org.levimc.launcher.util;

import android.app.Activity;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * 应用语言。只保留简体中文：界面语言固定为中文，不再提供其它语言选项，
 * 也不跟随系统语言（旧的偏好值会被直接覆盖）。
 */
public class LanguageManager {

    private static final String PREFS_NAME = "settings";
    private static final String LANGUAGE_KEY = "language";
    private static final String ONLY_LANGUAGE = "zh-CN";

    private final Activity activity;

    public LanguageManager(Activity activity) {
        this.activity = activity;
    }

    public void applySavedLanguage() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(ONLY_LANGUAGE));
    }

    /** 保留给旧调用点：不管传什么语言代码，都固定成简体中文。 */
    public void setAppLanguage(String languageCode) {
        SharedPreferences.Editor editor = activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE).edit();
        editor.putString(LANGUAGE_KEY, ONLY_LANGUAGE);
        editor.apply();
        Locale.setDefault(Locale.forLanguageTag(ONLY_LANGUAGE));
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(ONLY_LANGUAGE));
        activity.recreate();
    }

    public String getCurrentLanguage() {
        return ONLY_LANGUAGE;
    }
}
