package mn.galtogoo.home;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * The language of this app. It follows the tablet until another one is chosen, because these tablets do not offer
 * every language: Mongolian, for example, is missing in their own settings.
 */
final class Lang {

    static final String[] CODES = {"en", "ko", "mn"};
    static final String[] NAMES = {"English", "한국어", "Монгол"};

    private static final String FILE = "settings";
    private static final String KEY = "language";

    private Lang() {
    }

    /** The chosen language, or an empty text. */
    static String chosen(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "");
    }

    static void choose(Context context, String code) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, code).apply();
    }

    /** Call this in attachBaseContext, before the screen loads any text. */
    static void applyTo(Activity activity) {
        String code = chosen(activity);
        if (!code.isEmpty()) {
            Configuration onlyLanguage = new Configuration();
            onlyLanguage.fontScale = 0; // means "as the tablet has it"
            onlyLanguage.setLocale(new Locale(code));
            activity.applyOverrideConfiguration(onlyLanguage);
        }
    }
}
