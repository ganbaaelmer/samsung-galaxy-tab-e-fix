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
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Browser;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.Patterns;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Kitchen home screen: clock, one search field, YouTube and the browser.
 *
 * YouTube's own search box is slow on this tablet: a letter needs about 0.4 s to appear there and 0.1 s here. So
 * once something is typed or spoken here, the two big buttons search for it on YouTube or Google directly.
 * This screen has no services and does nothing while it is not in front. It is switched off until somebody chooses it
 * in FixActivity, so that it does not get in the way of people who only want their tablet to be fast.
 */
public final class HomeActivity extends Activity {

    private static final String BROWSER = Tablet.BROWSER;
    private static final String YOUTUBE_URL = "https://m.youtube.com/";
    private static final String YOUTUBE_SEARCH_URL = "https://m.youtube.com/results?search_query=";
    private static final String GOOGLE_SEARCH_URL = "https://www.google.com/search?q=";
    private static final int REQUEST_SPEECH = 1;
    /** Wi-Fi needs a few seconds after the tablet starts, so do not report "no internet" straight away. */
    private static final int OFFLINE_DELAY_MS = 15_000;

    /** One for the whole app: turning the tablet makes a new activity, but a switch may still be under way. */
    private static FastWifi fastWifi;
    private static Typeface rounded;

    private TextView date;
    private View offline;
    private View slow;
    private EditText query;
    private Button youtube;
    private Button browser;
    private ImageButton side;
    private Drawable globe;
    private Drawable google;
    private Drawable mic;
    private Drawable clear;
    private boolean canListen;
    private String language;
    /** Something is typed, so the big buttons search instead of just opening. */
    private boolean searching;
    private final Runnable showOffline = () -> offline.setVisibility(View.VISIBLE);

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        Lang.applyTo(this);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.home);
        language = Lang.chosen(this);
        View window = getWindow().getDecorView();
        window.setSystemUiVisibility(window.getSystemUiVisibility() // keeps the dark status bar icons of the theme
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        date = (TextView) findViewById(R.id.date);
        offline = findViewById(R.id.offline);
        slow = findViewById(R.id.slow);
        query = (EditText) findViewById(R.id.query);
        if (fastWifi == null) {
            fastWifi = new FastWifi(this);
        }

        youtube = (Button) findViewById(R.id.youtube);
        youtube.setOnClickListener(v -> open(searching ? YOUTUBE_SEARCH_URL + Uri.encode(typed()) : YOUTUBE_URL));
        browser = (Button) findViewById(R.id.browser);
        browser.setOnClickListener(v -> {
            if (searching) {
                searchGoogle();
            } else {
                openBrowser();
            }
        });
        offline.setOnClickListener(v -> start(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        slow.setOnClickListener(v -> start(FixActivity.intent(this)));

        // Everything else on the tablet stays reachable, but out of sight.
        findViewById(R.id.clock).setOnLongClickListener(v -> {
            showAllApps();
            return true;
        });

        query.setOnEditorActionListener((v, action, key) -> {
            if (searching && (key == null || key.getAction() == KeyEvent.ACTION_DOWN)) {
                searchGoogle();
            }
            return true;
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                boolean something = TextUtils.getTrimmedLength(text) > 0;
                if (something != searching) {
                    showSearching(something);
                }
            }
        });

        // Loaded once, so that the first letter does not have to wait for them.
        globe = getDrawable(R.drawable.ic_browser);
        google = getDrawable(R.drawable.ic_google);
        mic = getDrawable(R.drawable.ic_mic);
        clear = getDrawable(R.drawable.ic_clear);
        side = (ImageButton) findViewById(R.id.side);
        side.setOnClickListener(v -> {
            if (searching) {
                query.setText("");
            } else {
                listen();
            }
        });
        canListen = speech().resolveActivity(getPackageManager()) != null;
        showSearching(false);

        if (rounded == null) {
            rounded = Typeface.createFromAsset(getAssets(), "nunito_extrabold.ttf");
        }
        for (int id : new int[] {R.id.title, R.id.time, R.id.date, R.id.youtube, R.id.browser}) {
            ((TextView) findViewById(id)).setTypeface(rounded);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!language.equals(Lang.chosen(this))) {
            recreate(); // another language was chosen meanwhile
        }
        slow.setVisibility(new Tablet(this).needsFix() ? View.VISIBLE : View.GONE);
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
                query.setText(heard.get(0)); // the big buttons now offer YouTube or Google for it
                query.setSelection(query.length());
            }
        }
    }

    private void refresh() {
        date.setText(today());

        NetworkInfo network = ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        offline.removeCallbacks(showOffline);
        if (network != null && network.isConnected()) {
            offline.setVisibility(View.GONE);
        } else if (offline.getVisibility() != View.VISIBLE) {
            offline.postDelayed(showOffline, OFFLINE_DELAY_MS);
        }
        fastWifi.check();
    }

    private String today() {
        Calendar now = Calendar.getInstance();
        String[] weekdays = getResources().getStringArray(R.array.weekdays);
        if (weekdays.length == 7) { // Android 6 cannot write a date in every language
            return getString(R.string.date_format, weekdays[now.get(Calendar.DAY_OF_WEEK) - 1],
                    now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        }
        Locale locale = getResources().getConfiguration().locale;
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale)
                .format(now.getTime());
    }

    private String typed() {
        return query.getText().toString().trim();
    }

    private void showSearching(boolean yes) {
        searching = yes;
        youtube.setText(yes ? R.string.youtube_search : R.string.youtube);
        youtube.setActivated(yes);
        browser.setText(yes ? R.string.google_search : R.string.browser);
        browser.setCompoundDrawablesWithIntrinsicBounds(null, yes ? google : globe, null, null);
        browser.setActivated(yes);
        side.setImageDrawable(yes ? clear : mic);
        side.setContentDescription(getString(yes ? R.string.clear : R.string.voice_search));
        side.setVisibility(yes || canListen ? View.VISIBLE : View.INVISIBLE);
    }

    /** Searches Google, or opens the site itself if an address like hool.mn is typed. */
    private void searchGoogle() {
        String q = typed();
        boolean isAddress = q.indexOf(' ') < 0 && Patterns.WEB_URL.matcher(q).matches();
        if (isAddress) {
            open(q.contains("://") ? q : "http://" + q);
        } else {
            open(GOOGLE_SEARCH_URL + Uri.encode(q));
        }
    }

    /**
     * Opens a page in the browser tab that is already open, so tabs do not pile up in the tablet's small
     * memory. The browser does that when it is given its own id, but only once it has loaded its old tabs,
     * so it is opened first and then sent to the page.
     */
    private void open(String url) {
        Intent page = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
        Intent app = getPackageManager().getLaunchIntentForPackage(BROWSER);
        if (app == null) {
            start(page);
        } else {
            start(app, page.setPackage(BROWSER).putExtra(Browser.EXTRA_APPLICATION_ID, BROWSER));
        }
        clearQuery();
    }

    private void openBrowser() {
        Intent app = getPackageManager().getLaunchIntentForPackage(BROWSER);
        if (app == null) {
            open("https://www.google.com/");
        } else {
            start(app);
        }
    }

    /** The Google app of these tablets does not know Mongolian, so then it is asked for English and says so. */
    private Intent speech() {
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH);
        String spoken = getString(R.string.speech_language);
        if (!spoken.isEmpty()) {
            speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE, spoken)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speech_prompt));
        }
        return speech;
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
