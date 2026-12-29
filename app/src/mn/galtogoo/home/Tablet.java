package mn.galtogoo.home;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.List;

/** What the tablet is like right now. Nothing is remembered here: every question looks again. */
final class Tablet {

    static final String PLAY_SERVICES = "com.google.android.gms";
    static final String PLAY_STORE = "com.android.vending";
    static final String BROWSER = "com.sec.android.app.sbrowser";

    /** Below this version Samsung Internet waits 5 seconds for Play services on every page. */
    private static final int OLDEST_GOOD_SERVICES = 12_451_000;
    /** 17.7.85 is light. 21.48 already keeps one processor core busy all the time, and 26.11 freezes the tablet. */
    private static final int FIRST_HEAVY_SERVICES = 200_000_000;
    /** The newest Samsung Internet that Galaxy Store offers for these tablets is 17. */
    private static final int NEWEST_BROWSER = 17;
    /** 1 December 2026. An earlier date on the tablet is wrong, and secure pages do not open then. */
    private static final long NOT_BEFORE = 1_796_083_200_000L;
    /** The name Android gives to the file of the certificate "ISRG Root X1". */
    private static final String LETS_ENCRYPT = "6187b673.0";

    /** What has to be done next. The order is the one that worked on a real tablet. */
    enum Step {
        /** This device is not one that the light version is made for. */
        UNSUITABLE,
        SET_DATE,
        DOWNLOAD,
        /** Play services must stop being a device administrator before its updates can be removed. */
        RELEASE,
        REMOVE_HEAVY,
        /** The Play Store goes back to its factory version first, because only then can it be switched off. */
        RESET_STORE,
        STOP_STORE,
        /** "Unknown sources" is off again if "Allow this installation only" was chosen when this app was installed. */
        ALLOW_SOURCES,
        INSTALL_LIGHT,
        RESTART,
        DONE
    }

    private final Context context;
    private final PackageManager packages;

    Tablet(Context context) {
        this.context = context.getApplicationContext();
        packages = context.getPackageManager();
    }

    Step next(boolean downloaded, boolean installing) {
        PackageInfo services = info(PLAY_SERVICES);
        if (!isSuitable() || services == null) {
            return Step.UNSUITABLE;
        }
        boolean heavy = services.versionCode >= FIRST_HEAVY_SERVICES;
        boolean tooOld = services.versionCode < OLDEST_GOOD_SERVICES;
        if ((heavy || tooOld) && !downloaded) {
            return System.currentTimeMillis() < NOT_BEFORE ? Step.SET_DATE : Step.DOWNLOAD;
        }
        if (heavy) {
            return administrator() != null ? Step.RELEASE : Step.REMOVE_HEAVY;
        }
        PackageInfo store = info(PLAY_STORE);
        if (store != null && store.applicationInfo.enabled) {
            boolean updated = (store.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            return updated ? Step.RESET_STORE : Step.STOP_STORE;
        }
        if (tooOld) {
            return installing || allowsOtherSources() ? Step.INSTALL_LIGHT : Step.ALLOW_SOURCES;
        }
        long started = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        return services.lastUpdateTime > started ? Step.RESTART : Step.DONE;
    }

    /** Whether the light version is made for this Android and this processor. */
    static boolean isSuitable() {
        return Build.VERSION.SDK_INT == 23 && "armeabi-v7a".equals(Build.SUPPORTED_ABIS[0]);
    }

    boolean isMissing(String app) {
        return info(app) == null;
    }

    /** Worth a line on the home screen: this tablet is slow, or it will soon be slow again. */
    boolean needsFix() {
        Step step = next(true, false);
        return step != Step.UNSUITABLE && step != Step.DONE && step != Step.RESTART;
    }

    boolean isOnline() {
        NetworkInfo network = ((ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE))
                .getActiveNetworkInfo();
        return network != null && network.isConnected();
    }

    /** For example "26.11.33". */
    String servicesVersion() {
        PackageInfo services = info(PLAY_SERVICES);
        return services == null || services.versionName == null ? "?" : services.versionName.split(" ")[0];
    }

    boolean servicesTooHeavy() {
        PackageInfo services = info(PLAY_SERVICES);
        return services != null && services.versionCode >= FIRST_HEAVY_SERVICES;
    }

    boolean servicesTooOld() {
        PackageInfo services = info(PLAY_SERVICES);
        return services != null && services.versionCode < OLDEST_GOOD_SERVICES;
    }

    /** The part of Play services that is a device administrator now ("Find My Device" and the like), or null. */
    ComponentName administrator() {
        List<ComponentName> all =
                ((DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE)).getActiveAdmins();
        if (all != null) {
            for (ComponentName one : all) {
                if (PLAY_SERVICES.equals(one.getPackageName())) {
                    return one;
                }
            }
        }
        return null;
    }

    /**
     * Whether Android is taking this administrator away right now, which took 40 seconds on a real tablet.
     * This question is not part of Android's public interface, so the answer is null where it cannot be asked.
     */
    Boolean isLeaving(ComponentName administrator) {
        try {
            return (Boolean) DevicePolicyManager.class
                    .getMethod("isRemovingAdmin", ComponentName.class, int.class)
                    .invoke(context.getSystemService(Context.DEVICE_POLICY_SERVICE), administrator,
                            Process.myUid() / 100_000);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** Whether apps may be installed that do not come from an app store. */
    private boolean allowsOtherSources() {
        return Settings.Secure.getInt(context.getContentResolver(), Settings.Secure.INSTALL_NON_MARKET_APPS, 0) != 0;
    }

    boolean storeIsOff() {
        PackageInfo store = info(PLAY_STORE);
        return store != null && !store.applicationInfo.enabled;
    }

    /** The version of Samsung Internet if Galaxy Store should have a newer one, or null. */
    String oldBrowser() {
        PackageInfo browser = info(BROWSER);
        if (browser == null || browser.versionName == null) {
            return null;
        }
        try {
            return Integer.parseInt(browser.versionName.split("\\.")[0]) < NEWEST_BROWSER ? browser.versionName : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Whether websites with a Let's Encrypt certificate open. Android has it by itself since version 7.1.1. */
    boolean trustsLetsEncrypt() {
        if (Build.VERSION.SDK_INT > 24) {
            return true;
        }
        try {
            KeyStore store = KeyStore.getInstance("AndroidCAStore");
            store.load(null);
            return store.containsAlias("system:" + LETS_ENCRYPT) || store.containsAlias("user:" + LETS_ENCRYPT);
        } catch (GeneralSecurityException | IOException e) {
            return true; // cannot tell, so do not offer it
        }
    }

    /** Whether the Home button opens the home screen of this app. */
    boolean usesOurHome() {
        ResolveInfo home = packages.resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return home != null && context.getPackageName().equals(home.activityInfo.packageName);
    }

    private PackageInfo info(String name) {
        try {
            return packages.getPackageInfo(name, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }
}
