package mn.galtogoo.home;

import android.content.Context;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Moves the tablet to the fast 5 GHz half of the home Wi-Fi.
 *
 * After a start the tablet often joins the 2.4 GHz half, and it stays there for as long as a video plays, although
 * the router offers the same network on 5 GHz. Measured in one spot: 0.3 to 0.6 Mbit/s on 2.4 GHz, 93 to 95 on
 * 5 GHz. Android 6 has no setting for this. So when the tablet is on 2.4 GHz, this limits it to 5 GHz for a few
 * seconds and then lets the system choose freely again, so it still works where 5 GHz does not reach.
 */
final class FastWifi {

    private static final int BAND_AUTO = 0;
    private static final int BAND_5GHZ = 1;

    private static final int TRY_FOR_MS = 20_000;
    private static final int WAIT_AFTER_SUCCESS_MS = 5 * 60_000;
    private static final int WAIT_AFTER_FAILURE_MS = 12 * 60 * 60_000;

    private final WifiManager wifi;
    private final Handler handler = new Handler();
    private boolean trying;
    private long nextTry;

    FastWifi(Context context) {
        wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    }

    /** Call this when the home screen appears and when the connection changes. */
    void check() {
        WifiInfo link = wifi.getConnectionInfo();
        if (link == null || link.getSupplicantState() != SupplicantState.COMPLETED || link.getFrequency() <= 0) {
            return; // not connected, or just being switched off
        }
        boolean fast = link.getFrequency() > 4900;
        if (trying && fast) {
            stopTrying(WAIT_AFTER_SUCCESS_MS);
        } else if (!trying && !fast && SystemClock.elapsedRealtime() >= nextTry && setBand(BAND_5GHZ)) {
            trying = true;
            wifi.reassociate();
            handler.postDelayed(this::endOfTime, TRY_FOR_MS);
        }
    }

    private void endOfTime() {
        check(); // it may have worked while another app was in front
        if (trying) {
            stopTrying(WAIT_AFTER_FAILURE_MS);
        }
    }

    private void stopTrying(int wait) {
        handler.removeCallbacksAndMessages(null);
        trying = false;
        nextTry = SystemClock.elapsedRealtime() + wait;
        setBand(BAND_AUTO);
        wifi.reconnect();
    }

    /** The system has this method but does not list it for apps, so it is looked up by name. */
    private boolean setBand(int band) {
        try {
            WifiManager.class.getMethod("setFrequencyBand", int.class, boolean.class).invoke(wifi, band, false);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
