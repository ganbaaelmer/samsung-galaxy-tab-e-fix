package mn.galtogoo.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.security.KeyChain;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import mn.galtogoo.home.Tablet.Step;

/**
 * Puts light Google Play services in place of the heavy ones, step by step.
 *
 * No app may do this alone: Android wants a person to confirm each step in its own windows. So this screen opens the
 * right window, says which button to press there, notices when that is done, comes back by itself and goes on.
 */
public final class FixActivity extends Activity {

    private static final int TICK_MS = 500;
    /** Time to read what comes next before its window opens. */
    private static final int PAUSE_MS = 2_000;
    /** If a window has closed and its step is still not done after this time, it was cancelled. */
    private static final int PATIENCE_MS = 3_000;
    /** The same for administrators, where the tablet does not tell whether it is still working on it. */
    private static final int PATIENCE_LONG_MS = 25_000;
    private static final int WATCH_MS = 10 * 60_000;
    private static final int HINT_PAUSE_MS = 2_500;

    private static final String SETTINGS_APP = "com.android.settings";
    private static final String WIFI_WAS_ON = "wifi_was_on";
    private static final String ACCEPTED = "accepted";

    // These outlive the screen, because another language makes a new one, and so can Android while a window of the
    // system is in front.
    /** "Start" was pressed, so each finished step leads to the next one. */
    private static boolean running;
    /** The goal whose window was opened last. */
    private static String opened;
    private static long openedAt;
    /** The home screen of this app was offered and is not chosen yet. */
    private static boolean offeringHome;

    private final Handler handler = new Handler();
    private final Runnable ticker = this::tick;
    private Tablet tablet;
    private LightServices light;
    private FastWifi fastWifi;
    private String language;

    private boolean inFront;
    private long inFrontSince;
    private Step step;
    /** The step, and for administrators also which one, because there can be several. */
    private String goal;
    private long goalSince;
    private String goalStatus;
    private String goalHint;
    /** Android is putting the factory version of an app back. */
    private boolean replacing;
    /** The person has confirmed the step, and the tablet is still working on it. */
    private boolean confirmed;
    /** Why the steps have stopped, or null. */
    private String message;
    private Toast hint;
    private long hintSeenAt;

    private ScrollView page;
    private TextView status;
    private ViewGroup steps;
    private View progress;
    private ProgressBar bar;
    private TextView progressText;
    private Button go;
    private View optional;
    private ViewGroup extras;

    /** Leads to this screen, and closes the windows of the system that were opened on top of it. */
    static Intent intent(Context context) {
        return new Intent(context, FixActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        Lang.applyTo(this);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.fix);
        language = Lang.chosen(this);
        tablet = new Tablet(this);
        light = LightServices.get(this);
        fastWifi = new FastWifi(this);

        page = (ScrollView) findViewById(R.id.page);
        status = (TextView) findViewById(R.id.status);
        steps = (ViewGroup) findViewById(R.id.steps);
        progress = findViewById(R.id.progress);
        bar = (ProgressBar) findViewById(R.id.bar);
        progressText = (TextView) findViewById(R.id.progress_text);
        optional = findViewById(R.id.optional);
        extras = (ViewGroup) findViewById(R.id.extras);
        go = (Button) findViewById(R.id.go);
        go.setOnClickListener(v -> pressed());
        Button languages = (Button) findViewById(R.id.language);
        languages.setOnClickListener(v -> chooseLanguage());

        Typeface rounded = Typeface.createFromAsset(getAssets(), "nunito_extrabold.ttf");
        for (int id : new int[] {R.id.name, R.id.title, R.id.go}) {
            ((TextView) findViewById(id)).setTypeface(rounded);
        }
        int[] names = {R.string.step_download, R.string.step_remove, R.string.step_store, R.string.step_install,
                R.string.step_restart};
        for (int i = 0; i < names.length; i++) {
            View row = getLayoutInflater().inflate(R.layout.fix_step, steps, false);
            ((TextView) row.findViewById(R.id.number)).setText(String.valueOf(i + 1));
            ((TextView) row.findViewById(R.id.step_title)).setText(getString(names[i], LightServices.DOWNLOAD_MB));
            steps.addView(row);
        }
        String version = "?";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            // cannot happen: this app is installed
        }
        ((TextView) findViewById(R.id.about)).setText(getString(R.string.about, version));
    }

    /** Turning the tablet keeps this screen and an open question. Only the margins are different then. */
    @Override
    public void onConfigurationChanged(Configuration changed) {
        super.onConfigurationChanged(changed);
        int side = getResources().getDimensionPixelSize(R.dimen.side);
        page.setPadding(side, page.getPaddingTop(), side, page.getPaddingBottom());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!language.equals(Lang.chosen(this))) {
            recreate();
            return;
        }
        inFront = true;
        inFrontSince = SystemClock.uptimeMillis();
        offeringHome = false;
        hideHint();
        goal = null; // so that everything is shown afresh
        tick();
    }

    @Override
    protected void onPause() {
        inFront = false;
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!running) {
            switchWifi(true);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        hideHint();
        if (isFinishing()) {
            running = false;
            opened = null;
            light.stopDownload();
            switchWifi(true);
        }
        super.onDestroy();
    }

    // ---- the steps ----

    private void tick() {
        handler.removeCallbacks(ticker);
        step = tablet.next(light.isDownloaded(), light.stage() == LightServices.Stage.INSTALLING);
        replacing = Step.REMOVE_HEAVY.name().equals(opened) && tablet.isMissing(Tablet.PLAY_SERVICES)
                || Step.RESET_STORE.name().equals(opened) && tablet.isMissing(Tablet.PLAY_STORE);
        if (replacing) { // the app does not exist at all then, for 3 seconds on a real tablet
            step = Step.valueOf(opened);
            hideHint();
        }
        ComponentName administrator = step == Step.RELEASE ? tablet.administrator() : null;
        String now = step + (administrator == null ? "" : " " + administrator.getClassName());
        if (!now.equals(goal)) {
            boolean moved = goal != null;
            goal = now;
            goalSince = SystemClock.uptimeMillis();
            confirmed = false;
            goalStatus = statusText();
            goalHint = hintText();
            if (moved && running && !inFront) {
                comeBack();
            }
            if (step == Step.RESTART || step == Step.DONE) {
                running = false;
                opened = null;
                switchWifi(true);
                light.cleanUp();
            }
            showExtras();
        }
        if (offeringHome && !inFront && tablet.usesOurHome()) {
            offeringHome = false;
            hideHint();
            openHome();
        }
        if (inFront && running) {
            goOn();
        }
        if (inFront) {
            show();
        } else {
            repeatHint();
        }
        boolean watching = (running && opened != null || offeringHome)
                && SystemClock.uptimeMillis() - openedAt < WATCH_MS;
        if (inFront || watching) {
            handler.postDelayed(ticker, TICK_MS);
        }
    }

    private void pressed() {
        if (step == Step.SET_DATE) {
            open(new Intent(Settings.ACTION_DATE_SETTINGS));
        } else if (step == Step.DOWNLOAD && !tablet.isOnline()) {
            open(new Intent(Settings.ACTION_WIFI_SETTINGS));
        } else if (preferences().getBoolean(ACCEPTED, false)) {
            start();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.before_title)
                    .setMessage(R.string.before_text)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.start, (dialog, which) -> {
                        preferences().edit().putBoolean(ACCEPTED, true).apply();
                        start();
                    })
                    .show();
        }
    }

    private void start() {
        running = true;
        opened = null;
        message = null;
        goalSince = SystemClock.uptimeMillis() - PAUSE_MS + 300; // the hint is on the screen already
        tick();
    }

    private void stop(String why) {
        running = false;
        opened = null;
        confirmed = false;
        message = why;
        page.smoothScrollTo(0, 0); // where the message is
    }

    /** Does what the current step needs, or stops if the person closed its window without finishing. */
    private void goOn() {
        long now = SystemClock.uptimeMillis();
        if (step == Step.DOWNLOAD) {
            goOnDownloading();
            return;
        }
        if (now - Math.max(goalSince, inFrontSince) < PAUSE_MS && !goal.equals(opened)) {
            return; // first let the person read what comes next
        }
        if (step == Step.INSTALL_LIGHT) {
            goOnInstalling(now);
            return;
        }
        if (goal.equals(opened)) {
            Boolean working = step == Step.RELEASE ? tablet.isLeaving(tablet.administrator()) : (Boolean) replacing;
            confirmed = working != null && working;
            if (!confirmed && now - inFrontSince > (working == null ? PATIENCE_LONG_MS : PATIENCE_MS)) {
                stop(getString(R.string.not_finished));
            }
            return;
        }
        Intent window = window();
        if (window == null) {
            return;
        }
        switchWifi(false); // or the Play Store brings the heavy version back at once
        remember();
        if (open(window)) {
            // It must not cover the button: that is near the top on the page of the Play Store, or anywhere in a list.
            showHint(goalHint, step == Step.STOP_STORE || step == Step.ALLOW_SOURCES);
        } else {
            stop(getString(R.string.cannot_open));
        }
    }

    private void remember() {
        opened = goal;
        openedAt = SystemClock.uptimeMillis();
    }

    private void goOnDownloading() {
        if (light.stage() != LightServices.Stage.NOTHING) {
            return;
        }
        if (goal.equals(opened)) { // it was started and has ended without a result
            LightServices.Problem problem = light.problem();
            stop(getString(problem == LightServices.Problem.NO_SPACE ? R.string.error_space
                    : problem == LightServices.Problem.DAMAGED ? R.string.error_damaged : R.string.error_download));
            return;
        }
        remember();
        fastWifi.check(); // the slow half of the Wi-Fi can make this take half an hour
        light.download();
    }

    private void goOnInstalling(long now) {
        switch (light.stage()) {
            case READY:
                if (!goal.equals(opened)) {
                    remember();
                    light.install();
                } else if (light.problem() == LightServices.Problem.INSTALL) {
                    stop(getString(R.string.error_install, String.valueOf(light.problemText())));
                } else {
                    stop(getString(R.string.not_finished));
                }
                break;
            case ASKING:
                Intent question = light.takeQuestion();
                if (question != null) {
                    if (open(question)) {
                        showHint(goalHint, false);
                    }
                } else if (!light.wasAccepted() && now - inFrontSince > PATIENCE_MS) {
                    stop(getString(R.string.not_finished));
                }
                break;
            default:
                break;
        }
    }

    /** The system window in which the current step is confirmed. */
    private Intent window() {
        switch (step) {
            case RELEASE:
                return new Intent().setClassName(SETTINGS_APP, SETTINGS_APP + ".DeviceAdminAdd")
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, tablet.administrator());
            case REMOVE_HEAVY:
                return uninstall(Tablet.PLAY_SERVICES);
            case RESET_STORE:
                return uninstall(Tablet.PLAY_STORE);
            case STOP_STORE:
                return appInfo(Tablet.PLAY_STORE);
            case ALLOW_SOURCES:
                return new Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .putExtra(":settings:fragment_args_key", "toggle_install_applications"); // points at the line
            default:
                return null;
        }
    }

    /** For an app that came with the tablet, Android only takes away its updates here. */
    private static Intent uninstall(String app) {
        return new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + app));
    }

    private static Intent appInfo(String app) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app));
    }

    private boolean open(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void comeBack() {
        hideHint();
        startActivity(intent(this));
    }

    /** Turns Wi-Fi off, or on again if it was this app that turned it off. */
    private void switchWifi(boolean on) {
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (on && preferences().getBoolean(WIFI_WAS_ON, false)) {
            preferences().edit().remove(WIFI_WAS_ON).apply();
        } else if (!on && wifi.isWifiEnabled()) {
            preferences().edit().putBoolean(WIFI_WAS_ON, true).apply();
        } else {
            return;
        }
        new Thread(() -> wifi.setWifiEnabled(on), "wifi").start(); // can take a moment on a slow tablet
    }

    private SharedPreferences preferences() {
        return getSharedPreferences("fix", MODE_PRIVATE);
    }

    // ---- what is on the screen ----

    /** Whether the tablet is working. An installation goes on even if this app was closed and opened again. */
    private boolean busy() {
        return running || light.stage() == LightServices.Stage.INSTALLING;
    }

    private void show() {
        set(status, message != null ? message : goalStatus);
        int current = row();
        for (int i = 0; i < steps.getChildCount(); i++) {
            View row = steps.getChildAt(i);
            boolean done = i < current;
            row.findViewById(R.id.check).setVisibility(done ? View.VISIBLE : View.INVISIBLE);
            View number = row.findViewById(R.id.number);
            number.setVisibility(done ? View.INVISIBLE : View.VISIBLE);
            number.setActivated(i == current);
            row.findViewById(R.id.step_title).setActivated(i == current);
            TextView detail = (TextView) row.findViewById(R.id.step_hint);
            boolean window = step != Step.DOWNLOAD && step != Step.RESTART;
            boolean working = confirmed || light.stage() == LightServices.Stage.INSTALLING;
            String text = i != current || goalHint == null || working ? null
                    : window ? getString(R.string.hint_window, goalHint) : goalHint;
            detail.setVisibility(text == null ? View.GONE : View.VISIBLE);
            set(detail, text);
        }

        String doing = progressText();
        progress.setVisibility(doing == null ? View.GONE : View.VISIBLE);
        set(progressText, doing);
        LightServices.Stage stage = light.stage();
        boolean measured = stage == LightServices.Stage.DOWNLOADING || stage == LightServices.Stage.UNPACKING
                || stage == LightServices.Stage.COPYING;
        bar.setIndeterminate(!measured);
        if (measured) {
            bar.setProgress(light.percent());
        }

        boolean button = !busy() && step != Step.UNSUITABLE && step != Step.RESTART && step != Step.DONE;
        go.setVisibility(button ? View.VISIBLE : View.GONE);
        set(go, getString(step == Step.SET_DATE ? R.string.set_date
                : step == Step.DOWNLOAD && !tablet.isOnline() ? R.string.connect_wifi
                : message != null ? R.string.again
                : step == Step.DOWNLOAD ? R.string.start : R.string.go_on));
        optional.setVisibility(busy() ? View.GONE : View.VISIBLE);
        extras.setVisibility(busy() ? View.GONE : View.VISIBLE);
        // The screen must not go dark while the tablet works.
        getWindow().getDecorView().setKeepScreenOn(busy());
    }

    private String statusText() {
        switch (step) {
            case UNSUITABLE:
                return Tablet.isSuitable() ? getString(R.string.status_no_services)
                        : getString(R.string.status_unsuitable, Build.VERSION.RELEASE, Build.SUPPORTED_ABIS[0]);
            case SET_DATE:
                return getString(R.string.status_date);
            case RESTART:
                return getString(R.string.status_restart);
            case DONE:
                return getString(R.string.status_done, tablet.servicesVersion());
            case DOWNLOAD:
                return getString(tablet.servicesTooHeavy() ? R.string.status_heavy : R.string.status_old,
                        tablet.servicesVersion());
            default:
                return tablet.servicesTooHeavy() ? getString(R.string.status_heavy, tablet.servicesVersion())
                        : getString(tablet.servicesTooOld() || tablet.isMissing(Tablet.PLAY_SERVICES)
                                ? R.string.status_middle : R.string.status_store);
        }
    }

    /** Which of the five lines is the current one. */
    private int row() {
        switch (step) {
            case UNSUITABLE:
                return -1;
            case SET_DATE:
            case DOWNLOAD:
                return 0;
            case RELEASE:
            case REMOVE_HEAVY:
                return 1;
            case RESET_STORE:
            case STOP_STORE:
                return 2;
            case ALLOW_SOURCES:
            case INSTALL_LIGHT:
                return 3;
            case RESTART:
                return 4;
            default:
                return steps.getChildCount();
        }
    }

    /** What to do in the current step. For a step with a window this also floats over that window. */
    private String hintText() {
        switch (step) {
            case DOWNLOAD:
                return getString(R.string.hint_download);
            case RELEASE:
                return getString(R.string.press, label(SETTINGS_APP, "Deactivate", "remove_device_admin"));
            case REMOVE_HEAVY:
            case RESET_STORE:
                return getString(R.string.press, label(installer(), "OK", "ok"));
            case STOP_STORE:
                return getString(R.string.press_disable,
                        label(SETTINGS_APP, "Disable", "disable_text_app", "disable_text"));
            case ALLOW_SOURCES:
                return getString(R.string.switch_on, label(SETTINGS_APP, "Unknown sources", "install_applications"));
            case INSTALL_LIGHT:
                return getString(R.string.press_install, label(installer(), "Install", "install"),
                        label(installer(), "Next", "next"));
            case RESTART:
                return getString(R.string.hint_restart, label("android", "Restart", "global_action_restart"));
            default:
                return null;
        }
    }

    private String progressText() {
        if (!busy()) {
            return null;
        }
        switch (light.stage()) {
            case DOWNLOADING:
                return !tablet.isOnline() ? getString(R.string.waiting_online) : getString(R.string.downloading,
                        light.percent() * LightServices.DOWNLOAD_MB / 100, LightServices.DOWNLOAD_MB);
            case UNPACKING:
                return getString(R.string.unpacking, light.percent());
            case COPYING:
                return getString(R.string.preparing);
            case INSTALLING:
                return getString(R.string.installing);
            default:
                return getString(R.string.wait);
        }
    }

    private static void set(TextView view, String text) {
        if (text != null && !text.contentEquals(view.getText())) {
            view.setText(text);
        }
    }

    /**
     * The words on a button of the system, in the language the tablet uses. The first of these names that exists counts,
     * because Samsung has names of its own ("..._app") for the buttons on the page of an app.
     */
    private String label(String app, String otherwise, String... names) {
        try {
            Resources resources = getPackageManager().getResourcesForApplication(app);
            for (String name : names) {
                for (String owner : new String[] {app, "com.android.packageinstaller"}) {
                    int id = resources.getIdentifier(name, "string", owner);
                    if (id != 0) {
                        return resources.getString(id);
                    }
                }
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            // the English word is better than nothing
        }
        return otherwise;
    }

    private String installer() {
        ResolveInfo found = getPackageManager().resolveActivity(uninstall(getPackageName()), 0);
        return found == null ? "com.android.packageinstaller" : found.activityInfo.packageName;
    }

    // ---- the hint that floats over the system's windows ----

    private void showHint(String text, boolean atBottom) {
        hideHint();
        TextView view = (TextView) getLayoutInflater().inflate(R.layout.hint, null);
        view.setText(text);
        hint = new Toast(this);
        hint.setView(view);
        hint.setDuration(Toast.LENGTH_LONG);
        hint.setGravity((atBottom ? Gravity.BOTTOM : Gravity.TOP) | Gravity.CENTER_HORIZONTAL, 0,
                getResources().getDimensionPixelSize(R.dimen.hint_margin));
        hint.show();
        hintSeenAt = SystemClock.uptimeMillis();
    }

    /** Android takes the hint away after a few seconds. It comes back, but not at once: something may be under it. */
    private void repeatHint() {
        long now = SystemClock.uptimeMillis();
        if (hint == null || now - openedAt > 60_000) {
            return;
        }
        if (hint.getView().isShown()) {
            hintSeenAt = now;
        } else if (now - hintSeenAt > HINT_PAUSE_MS) {
            hint.show();
            hintSeenAt = now;
        }
    }

    private void hideHint() {
        if (hint != null) {
            hint.cancel();
            hint = null;
        }
    }

    // ---- optional things ----

    private void showExtras() {
        extras.removeAllViews();
        if (!tablet.trustsLetsEncrypt()) {
            addExtra(R.string.sites_title, getString(R.string.sites_text), R.string.sites_do, this::addCertificate);
        }
        String oldBrowser = tablet.oldBrowser();
        if (oldBrowser != null) {
            addExtra(R.string.browser_title, getString(R.string.browser_text, oldBrowser), R.string.browser_do,
                    () -> open(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("samsungapps://ProductDetail/" + Tablet.BROWSER))));
        }
        boolean ourHome = tablet.usesOurHome();
        addExtra(R.string.home_title, getString(R.string.home_text), ourHome ? R.string.home_stop : R.string.home_do,
                ourHome ? this::stopOurHome : this::offerOurHome);
        if (tablet.storeIsOff()) {
            addExtra(R.string.undo_title, getString(R.string.undo_text), R.string.undo_do, this::undo);
        }
    }

    private void addExtra(int title, String text, int button, Runnable action) {
        View row = getLayoutInflater().inflate(R.layout.fix_extra, extras, false);
        ((TextView) row.findViewById(R.id.extra_title)).setText(title);
        ((TextView) row.findViewById(R.id.extra_text)).setText(text);
        Button press = (Button) row.findViewById(R.id.extra_go);
        press.setText(button);
        press.setOnClickListener(v -> action.run());
        extras.addView(row);
    }

    /** Android 6 does not know the certificate that many websites use since 2021, so it is added by hand. */
    private void addCertificate() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = getAssets().open("isrg_root_x1.der")) {
            byte[] buffer = new byte[4096];
            for (int count; (count = in.read(buffer)) > 0; ) {
                bytes.write(buffer, 0, count);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e); // the file is part of this app
        }
        open(KeyChain.createInstallIntent()
                .putExtra(KeyChain.EXTRA_CERTIFICATE, bytes.toByteArray())
                .putExtra(KeyChain.EXTRA_NAME, "ISRG Root X1"));
    }

    private ComponentName ourHome() {
        return new ComponentName(this, HomeActivity.class);
    }

    private void offerOurHome() {
        getPackageManager().setComponentEnabledSetting(ourHome(),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        if (tablet.usesOurHome()) { // the tablet remembers it from an earlier time
            openHome();
        } else if (open(new Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY))) {
            offeringHome = true;
            openedAt = SystemClock.uptimeMillis();
            showHint(getString(R.string.home_hint, homeName()), true);
        }
    }

    private void openHome() {
        open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** The list of home screens is written in the language of the tablet, not in the one chosen here. */
    private String homeName() {
        return label(getPackageName(), getString(R.string.home_name), "home_name");
    }

    private void stopOurHome() {
        getPackageManager().setComponentEnabledSetting(ourHome(),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        showExtras();
    }

    private void undo() {
        if (open(appInfo(Tablet.PLAY_STORE))) {
            openedAt = SystemClock.uptimeMillis();
            showHint(getString(R.string.press, label(SETTINGS_APP, "Enable", "enable_text_app", "enable_text")), true);
        }
    }

    private void chooseLanguage() {
        new AlertDialog.Builder(this)
                .setItems(Lang.NAMES, (dialog, which) -> {
                    Lang.choose(this, Lang.CODES[which]);
                    recreate();
                })
                .show();
    }
}
