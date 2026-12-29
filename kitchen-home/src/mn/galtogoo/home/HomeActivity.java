package mn.galtogoo.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Browser;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.util.Patterns;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Kitchen home screen: clock, Google search, YouTube and the browser.
 * It has no services and does nothing while it is not on the screen.
 */
public final class HomeActivity extends Activity {

    private static final String BROWSER = "com.sec.android.app.sbrowser";
    private static final String YOUTUBE_URL = "https://m.youtube.com/";
    private static final String SEARCH_URL = "https://www.google.com/search?q=";
    private static final int REQUEST_SPEECH = 1;
    /** Wi-Fi needs a few seconds after the tablet starts, so do not report "no internet" straight away. */
    private static final int OFFLINE_DELAY_MS = 15_000;

    /** One for the whole app: turning the tablet makes a new activity, but a switch may still be under way. */
    private static FastWifi fastWifi;

    private TextView date;
    private View offline;
    private EditText query;
    private final Runnable showOffline = () -> offline.setVisibility(View.VISIBLE);

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.home);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        date = (TextView) findViewById(R.id.date);
        offline = findViewById(R.id.offline);
        query = (EditText) findViewById(R.id.query);
        if (fastWifi == null) {
            fastWifi = new FastWifi(this);
        }

        findViewById(R.id.youtube).setOnClickListener(v -> open(YOUTUBE_URL));
        findViewById(R.id.browser).setOnClickListener(v -> openBrowser());
        offline.setOnClickListener(v -> start(new Intent(Settings.ACTION_WIFI_SETTINGS)));

        // Everything else on the tablet stays reachable, but out of sight.
        findViewById(R.id.clock).setOnLongClickListener(v -> {
            showAllApps();
            return true;
        });

        query.setOnEditorActionListener((v, action, key) -> {
            if (key == null || key.getAction() == KeyEvent.ACTION_DOWN) {
                search(query.getText().toString());
            }
            return true;
        });

        View mic = findViewById(R.id.mic);
        if (speech().resolveActivity(getPackageManager()) == null) {
            mic.setVisibility(View.GONE);
        } else {
            mic.setOnClickListener(v -> listen());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(changes, filter);
        refresh();
    }

    @Override
    protected void onPause() {
        unregisterReceiver(changes);
        offline.removeCallbacks(showOffline);
        super.onPause();
    }

    /** The Home button was pressed while this screen was already open. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        clearQuery();
    }

    /** There is nothing behind the home screen to go back to. */
    @Override
    public void onBackPressed() {
        clearQuery();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == REQUEST_SPEECH && result == RESULT_OK && data != null) {
            ArrayList<String> heard = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (heard != null && !heard.isEmpty()) {
                search(heard.get(0));
            }
        }
    }

    private void refresh() {
        Calendar now = Calendar.getInstance();
        String weekday = getResources().getStringArray(R.array.weekdays)[now.get(Calendar.DAY_OF_WEEK) - 1];
        date.setText(getString(R.string.date_format, weekday,
                now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));

        NetworkInfo network = ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        offline.removeCallbacks(showOffline);
        if (network != null && network.isConnected()) {
            offline.setVisibility(View.GONE);
        } else if (offline.getVisibility() != View.VISIBLE) {
            offline.postDelayed(showOffline, OFFLINE_DELAY_MS);
        }
        fastWifi.check();
    }

    private void search(String text) {
        String q = text.trim();
        if (q.isEmpty()) {
            return;
        }
        boolean isAddress = q.indexOf(' ') < 0 && Patterns.WEB_URL.matcher(q).matches();
        if (isAddress) {
            open(q.contains("://") ? q : "http://" + q);
        } else {
            open(SEARCH_URL + Uri.encode(q));
        }
        clearQuery();
    }

    /**
     * Opens a page in the browser tab that is already open, so tabs do not pile up in the tablet's small
     * memory. The browser does that when it is given its own id, but only once it has loaded its old tabs,
     * so it is opened first and then sent to the page.
     */
    private void open(String url) {
        Intent page = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
        Intent browser = getPackageManager().getLaunchIntentForPackage(BROWSER);
        if (browser == null) {
            start(page);
        } else {
            start(browser, page.setPackage(BROWSER).putExtra(Browser.EXTRA_APPLICATION_ID, BROWSER));
        }
    }

    private void openBrowser() {
        Intent browser = getPackageManager().getLaunchIntentForPackage(BROWSER);
        if (browser == null) {
            open("https://www.google.com/");
        } else {
            start(browser);
        }
    }

    private static Intent speech() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "mn-MN");
    }

    private void listen() {
        try {
            startActivityForResult(speech(), REQUEST_SPEECH);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_LONG).show();
        }
    }

    private void showAllApps() {
        PackageManager packages = getPackageManager();
        List<ResolveInfo> apps = packages.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(packages));

        int icon = getResources().getDimensionPixelSize(R.dimen.app_icon);
        ArrayAdapter<ResolveInfo> rows = new ArrayAdapter<ResolveInfo>(this, R.layout.app_row, apps) {
            @Override
            public View getView(int position, View reused, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, reused, parent);
                ResolveInfo app = getItem(position);
                Drawable image = app.loadIcon(packages);
                image.setBounds(0, 0, icon, icon);
                row.setText(app.loadLabel(packages));
                row.setCompoundDrawables(image, null, null, null);
                return row;
            }
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.all_apps)
                .setAdapter(rows, (dialog, which) -> {
                    ResolveInfo app = apps.get(which);
                    start(new Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_LAUNCHER)
                            .setClassName(app.activityInfo.packageName, app.activityInfo.name));
                })
                .show();
    }

    private void start(Intent... intents) {
        for (Intent intent : intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            startActivities(intents);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_LONG).show();
        }
    }

    private void clearQuery() {
        query.setText("");
        query.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(query.getWindowToken(), 0);
    }
}
