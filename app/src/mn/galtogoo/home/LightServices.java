package mn.galtogoo.home;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.io.SequenceInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Google Play services 17.7.85, the light version that takes the place of the heavy one.
 *
 * It is not part of this app. The Open GApps project published it on 6 July 2019, and the Internet Archive keeps
 * that package of 217 MB. This class fetches only the 41 MB in the middle that hold the one needed file, unpacks
 * them, and uses the result only if its SHA-256 is exactly the expected one. Android itself also refuses the file
 * unless Google signed it.
 *
 * There is one of these for the whole app, because a new screen can take the place of the old one while the work goes on.
 */
final class LightServices {

    enum Stage { NOTHING, DOWNLOADING, UNPACKING, READY, COPYING, ASKING, INSTALLING }

    enum Problem { NONE, NO_SPACE, DOWNLOAD, DAMAGED, INSTALL }

    static final int DOWNLOAD_MB = 41;

    private static final String TAG = "TabEFix";
    private static final String PLACE =
            "archive.org/download/opengapps20190706-nanopackage/open_gapps-arm-6.0-nano-20190706.zip";
    /** Where the packed data starts inside that package, and how much of it is needed. */
    private static final int FIRST_BYTE = 1_587_231;
    private static final int PACKED_SIZE = 41_445_000;
    /** The unpacked data begins with 2560 bytes that belong to a tar archive. Then comes the file itself. */
    private static final int BEFORE_FILE = 2_560;
    private static final int FILE_SIZE = 54_878_271;
    private static final String FILE_SHA256 = "4bba805ad2e9540e4d9e10800df06e4f47f1b84851fb778451d9e14097621097";
    private static final long SPACE_NEEDED = 300L << 20;

    /**
     * The archive answers from two servers, and one of them can be 20 times slower than the other. So the data is
     * fetched in pieces over a few connections, and a slow connection is given up once a much faster one is known.
     */
    private static final int PIECE_SIZE = 2_000_000;
    private static final int PIECES = (PACKED_SIZE + PIECE_SIZE - 1) / PIECE_SIZE;
    private static final int CONNECTIONS = 4;
    private static final int TRIES = 5;
    private static final int TIMEOUT_MS = 15_000;
    /** After this time without any network the download gives up. */
    private static final int OFFLINE_MS = 10 * 60_000;

    private static LightServices only;

    private final Context context;
    private final Tablet tablet;
    private final File folder;
    private final File ready;

    private volatile Stage stage = Stage.NOTHING;
    private volatile Problem problem = Problem.NONE;
    private volatile String problemText;
    private volatile int percent;
    private volatile Intent question;
    private volatile int session = -1;
    private volatile boolean stopped;

    private volatile String fastestAddress;
    private volatile long fastestSpeed;

    private LightServices(Context context) {
        this.context = context;
        tablet = new Tablet(context);
        folder = new File(context.getFilesDir(), "light");
        ready = new File(folder, "unpacked");
        if (ready.exists()) {
            stage = Stage.READY;
        }
        // Android can close this app while it installs the file, and the person can open it again before that is done.
        for (PackageInstaller.SessionInfo info : context.getPackageManager().getPackageInstaller().getMySessions()) {
            if (isAccepted(info)) {
                session = info.getSessionId();
                stage = Stage.INSTALLING;
            }
        }
    }

    /** An installation stays at 80 % while Android waits for the person's answer. */
    private static boolean isAccepted(PackageInstaller.SessionInfo info) {
        return info != null && info.getProgress() > 0.85f;
    }

    static synchronized LightServices get(Context context) {
        if (only == null) {
            only = new LightServices(context.getApplicationContext());
        }
        return only;
    }

    Stage stage() {
        return stage;
    }

    /** How far the download, the unpacking or the copying is. */
    int percent() {
        return percent;
    }

    Problem problem() {
        return problem;
    }

    /** What Android said when it did not install the file, or null. */
    String problemText() {
        return problemText;
    }

    /** The system's own "Install?" window while it waits to be shown, or null. It is given out only once. */
    synchronized Intent takeQuestion() {
        Intent taken = question;
        question = null;
        return taken;
    }

    boolean isDownloaded() {
        return stage.compareTo(Stage.READY) >= 0;
    }

    /** Goes on where an earlier download stopped. */
    synchronized void download() {
        if (stage != Stage.NOTHING) {
            return;
        }
        stage = Stage.DOWNLOADING;
        problem = Problem.NONE;
        percent = 0;
        stopped = false;
        new Thread(this::fetchAndUnpack, "download").start();
    }

    /** What is downloaded so far stays for the next time. */
    void stopDownload() {
        stopped = true;
    }

    /** Hands the file to Android, which then asks the person in its own window. */
    synchronized void install() {
        if (stage != Stage.READY && stage != Stage.ASKING) {
            return;
        }
        stage = Stage.COPYING;
        problem = Problem.NONE;
        percent = 0;
        new Thread(this::copyAndAsk, "install").start();
    }

    /** Call this after the system's window has closed. Returns whether Android is installing now. */
    synchronized boolean wasAccepted() {
        if (stage == Stage.ASKING
                && isAccepted(context.getPackageManager().getPackageInstaller().getSessionInfo(session))) {
            stage = Stage.INSTALLING;
        }
        return stage == Stage.INSTALLING;
    }

    /** The file is not needed any more. */
    synchronized void cleanUp() {
        if (stage == Stage.NOTHING && !folder.exists()) {
            return;
        }
        if (stage != Stage.DOWNLOADING && stage != Stage.UNPACKING && stage != Stage.COPYING) {
            stage = Stage.NOTHING;
            File[] files = folder.listFiles();
            for (File file : files == null ? new File[0] : files) {
                file.delete();
            }
            folder.delete();
        }
    }

    private void fail(Problem what, String text, Stage backTo) {
        problem = what;
        problemText = text;
        stage = backTo;
    }

    // ---- downloading ----

    private void fetchAndUnpack() {
        try {
            folder.mkdirs();
            if (folder.getUsableSpace() < SPACE_NEEDED) {
                fail(Problem.NO_SPACE, null, Stage.NOTHING);
                return;
            }
            fetchAllPieces();
            if (stopped) {
                stage = Stage.NOTHING;
                return;
            }
            percent = 0;
            stage = Stage.UNPACKING;
            unpack();
            stage = Stage.READY;
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            Log.w(TAG, "download", e);
            Problem what = stage == Stage.UNPACKING ? Problem.DAMAGED : Problem.DOWNLOAD;
            if (what == Problem.DAMAGED) {
                for (int i = 0; i < PIECES; i++) {
                    piece(i).delete();
                }
            }
            fail(stopped ? Problem.NONE : what, null, Stage.NOTHING);
        }
    }

    private File piece(int number) {
        return new File(folder, "piece" + number);
    }

    private static int pieceSize(int number) {
        return Math.min(PIECE_SIZE, PACKED_SIZE - number * PIECE_SIZE);
    }

    private void fetchAllPieces() throws IOException {
        AtomicInteger next = new AtomicInteger();
        AtomicReference<Exception> failure = new AtomicReference<>();
        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < CONNECTIONS; i++) {
            Thread worker = new Thread(() -> {
                try {
                    int number;
                    while (failure.get() == null && !stopped && (number = next.getAndIncrement()) < PIECES) {
                        fetchPiece(number);
                    }
                } catch (IOException | RuntimeException e) {
                    failure.set(e);
                }
            }, "connection" + i);
            worker.start();
            workers.add(worker);
        }
        for (Thread worker : workers) {
            while (worker.isAlive()) {
                long have = 0;
                for (int i = 0; i < PIECES; i++) {
                    have += piece(i).length();
                }
                percent = (int) (have * 100 / PACKED_SIZE);
                SystemClock.sleep(300);
            }
        }
        if (failure.get() != null) {
            throw new IOException(failure.get());
        }
    }

    private void fetchPiece(int number) throws IOException {
        File file = piece(number);
        int size = pieceSize(number);
        if (file.length() > size) {
            file.delete();
        }
        int failures = 0;
        while (file.length() < size && !stopped) {
            long before = file.length();
            // Nothing secret is fetched and the result is checked, so plain http will do where https does not work,
            // for example because the clock of the tablet is wrong.
            String address = fastestAddress != null ? fastestAddress : (failures % 2 == 0 ? "https://" : "http://") + PLACE;
            try {
                fetch(address, FIRST_BYTE + number * PIECE_SIZE, size, file);
                if (file.length() == before && !stopped) {
                    throw new IOException("nothing received");
                }
            } catch (IOException e) {
                Log.i(TAG, "piece " + number + ": " + e);
                fastestAddress = null;
                fastestSpeed = 0;
                if (waitUntilOnline()) {
                    failures = 0;
                    continue;
                }
                failures = file.length() > before ? 1 : failures + 1;
                if (failures >= TRIES) {
                    throw e;
                }
                SystemClock.sleep(1000L << failures);
            }
        }
    }

    /** Returns whether the tablet was offline and is online again. */
    private boolean waitUntilOnline() {
        if (tablet.isOnline()) {
            return false;
        }
        long start = SystemClock.elapsedRealtime();
        while (!stopped && !tablet.isOnline() && SystemClock.elapsedRealtime() - start < OFFLINE_MS) {
            SystemClock.sleep(1000);
        }
        return tablet.isOnline();
    }

    /** Adds to the file until the piece is complete, the connection ends, or another server proves much faster. */
    private void fetch(String address, int pieceStart, int size, File file) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", TAG);
            connection.setRequestProperty("Accept-Encoding", "identity");
            connection.setRequestProperty("Range",
                    "bytes=" + (pieceStart + file.length()) + "-" + (pieceStart + size - 1));
            int answer = connection.getResponseCode();
            if (answer != HttpURLConnection.HTTP_PARTIAL) {
                throw new IOException("the server answered " + answer);
            }
            String server = connection.getURL().toString();
            long start = SystemClock.elapsedRealtime();
            long received = 0;
            byte[] buffer = new byte[1 << 15];
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(file, true)) {
                for (int count; !stopped && file.length() < size && (count = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, count);
                    received += count;
                    long time = SystemClock.elapsedRealtime() - start;
                    if (time < 3000) {
                        continue;
                    }
                    long speed = received / time; // bytes in a millisecond, which is about kB/s
                    if (speed > fastestSpeed) {
                        fastestSpeed = speed;
                        fastestAddress = server;
                    } else if (speed < fastestSpeed / 4 && !server.equals(fastestAddress)) {
                        Log.i(TAG, "changing from " + speed + " kB/s to a server with " + fastestSpeed);
                        return;
                    } else if (speed < 100 && time > 15_000) {
                        fastestAddress = null; // slow everywhere so far, so let the archive choose a server again
                        fastestSpeed = 0;
                        return;
                    }
                }
            }
        } finally {
            connection.disconnect();
        }
    }

    // ---- unpacking ----

    private void unpack() throws IOException, GeneralSecurityException {
        List<InputStream> pieces = new ArrayList<>();
        for (int i = 0; i < PIECES; i++) {
            pieces.add(new FileInputStream(piece(i)));
        }
        File unfinished = new File(folder, "unpacking");
        int size = BEFORE_FILE + FILE_SIZE;
        try (InputStream in = new SequenceInputStream(Collections.enumeration(pieces));
                RandomAccessFile file = new RandomAccessFile(unfinished, "rw")) {
            file.setLength(size);
            MappedByteBuffer out = file.getChannel().map(FileChannel.MapMode.READ_WRITE, 0, size);
            Lzma.unpack(in, out, done -> percent = (int) (done * 100L / size));

            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            out.position(BEFORE_FILE);
            sha.update(out);
            StringBuilder hex = new StringBuilder();
            for (byte b : sha.digest()) {
                hex.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            if (!FILE_SHA256.contentEquals(hex)) {
                throw new IOException("not the expected file: " + hex);
            }
            out.force();
        }
        if (!unfinished.renameTo(ready)) {
            throw new IOException("cannot rename the file");
        }
        for (int i = 0; i < PIECES; i++) {
            piece(i).delete();
        }
    }

    // ---- installing ----

    private void copyAndAsk() {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        try {
            for (PackageInstaller.SessionInfo old : installer.getMySessions()) {
                installer.abandonSession(old.getSessionId());
            }
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(Tablet.PLAY_SERVICES);
            params.setSize(FILE_SIZE);
            int id = installer.createSession(params);
            session = id;
            try (PackageInstaller.Session place = installer.openSession(id)) {
                try (RandomAccessFile in = new RandomAccessFile(ready, "r");
                        OutputStream out = place.openWrite("light.apk", 0, FILE_SIZE)) {
                    in.seek(BEFORE_FILE);
                    byte[] buffer = new byte[1 << 16];
                    long done = 0;
                    for (int count; (count = in.read(buffer)) > 0; ) {
                        out.write(buffer, 0, count);
                        done += count;
                        percent = (int) (done * 100 / FILE_SIZE);
                    }
                    place.fsync(out);
                }
                place.commit(PendingIntent.getBroadcast(context, id, new Intent(context, Answer.class),
                        PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
            }
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "install", e);
            fail(Problem.INSTALL, e.getMessage(), Stage.READY);
        }
    }

    /** Android tells here that it wants to ask the person, and later whether the installation worked. */
    public static final class Answer extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            LightServices light = get(context);
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            String text = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Log.i(TAG, "installer: " + status + " " + text);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                light.question = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                light.stage = Stage.ASKING;
            } else if (status == PackageInstaller.STATUS_SUCCESS) {
                light.stage = Stage.READY;
                light.cleanUp();
            } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                light.stage = Stage.READY; // "Cancel" was pressed
            } else {
                light.fail(Problem.INSTALL, text, Stage.READY);
            }
        }
    }
}
