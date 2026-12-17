package dev.prism.player;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.SecureRandom;

/**
 * Listens to VisBridge (ws://127.0.0.1:18765) when it happens to be installed,
 * which streams the live spectrum of whatever plays on the phone. It is an
 * extra source, not a dependency: playback capture does the same without it.
 */
public class VisBridge {

    public interface Listener {
        void onBands(float[] bands);
        void onState(boolean connected);
    }

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 18765;

    private static final int BANDS = 24;
    private static volatile float[] latest = new float[BANDS];
    private static VisBridge shared;

    public static float[] latest() {
        return latest;
    }

    /** Keeps one connection alive for the widget, started by the notification listener. */
    public static void keepAlive() {
        if (shared != null) return;
        shared = new VisBridge();
        shared.start(new Listener() {
            @Override public void onBands(float[] bands) { }
            @Override public void onState(boolean connected) { }
        });
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private Thread worker;
    private volatile Socket socket;
    private Listener listener;

    public void start(Listener l) {
        listener = l;
        if (running) return;
        running = true;
        worker = new Thread(this::loop, "visbridge");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running = false;
        // closing the socket is what unblocks a pending read; interrupt() alone doesn't
        Socket open = socket;
        if (open != null) {
            try {
                open.close();
            } catch (Exception ignored) { }
        }
        socket = null;
        if (worker != null) worker.interrupt();
        worker = null;
    }

    private void loop() {
        while (running) {
            try {
                connectAndRead();
            } catch (Throwable ignored) {
                // server not there yet: retry below
            }
            postState(false);
            if (!running) break;
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void connectAndRead() throws Exception {
        Socket socket = new Socket();
        this.socket = socket;
        socket.connect(new InetSocketAddress(HOST, PORT), 2000);
        socket.setSoTimeout(8000);
        try {
            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();
            byte[] nonce = new byte[16];
            new SecureRandom().nextBytes(nonce);
            String key = Base64.encodeToString(nonce, Base64.NO_WRAP);
            String request = "GET / HTTP/1.1\r\n"
                    + "Host: " + HOST + ":" + PORT + "\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + key + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n\r\n";
            out.write(request.getBytes("UTF-8"));
            out.flush();
            readHeaders(in);
            android.util.Log.i("Prism", "visbridge connected");
            postState(true);
            readFrames(in, out);
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) { }
            if (this.socket == socket) this.socket = null;
        }
    }

    private void readHeaders(InputStream in) throws Exception {
        int matched = 0;
        String end = "\r\n\r\n";
        while (matched < 4) {
            int b = in.read();
            if (b < 0) throw new Exception("closed");
            if (b == end.charAt(matched)) matched++;
            else matched = b == '\r' ? 1 : 0;
        }
    }

    private void readFrames(InputStream in, OutputStream out) throws Exception {
        StringBuilder message = new StringBuilder();
        while (running) {
            int b0 = in.read();
            int b1 = in.read();
            if (b0 < 0 || b1 < 0) return;
            boolean fin = (b0 & 0x80) != 0;
            int opcode = b0 & 0x0F;
            long len = b1 & 0x7F;
            if (len == 126) {
                len = (in.read() << 8) | in.read();
            } else if (len == 127) {
                len = 0;
                for (int i = 0; i < 8; i++) len = (len << 8) | in.read();
            }
            byte[] payload = new byte[(int) len];
            int read = 0;
            while (read < len) {
                int r = in.read(payload, read, (int) len - read);
                if (r < 0) return;
                read += r;
            }
            if (opcode == 0x8) return;                                       // close
            if (opcode == 0x9) { sendFrame(out, 0xA, payload); continue; }   // ping -> pong
            if (opcode == 0xA) continue;                                     // pong
            message.append(new String(payload, "UTF-8"));
            if (fin && (opcode == 0x1 || opcode == 0x0)) {
                handleMessage(message.toString());
                message.setLength(0);
            }
        }
    }

    private void sendFrame(OutputStream out, int opcode, byte[] payload) throws Exception {
        out.write(0x80 | opcode);
        if (payload.length < 126) {
            out.write(0x80 | payload.length);
        } else {
            out.write(0x80 | 126);
            out.write(payload.length >> 8);
            out.write(payload.length & 0xFF);
        }
        byte[] mask = new byte[4];
        new SecureRandom().nextBytes(mask);
        out.write(mask);
        for (int i = 0; i < payload.length; i++) out.write(payload[i] ^ mask[i % 4]);
        out.flush();
    }

    private void handleMessage(String text) {
        try {
            String t = text.trim();
            JSONArray arr;
            if (t.startsWith("[")) {
                arr = new JSONArray(t);
            } else {
                JSONObject obj = new JSONObject(t);
                arr = obj.optJSONArray("bands");
                if (arr == null) arr = obj.optJSONArray("spectrum");
                if (arr == null) return;
            }
            float[] bands = new float[BANDS];
            // resample the whole range (VisBridge sends 24 bands): dropping the top
            // third used to hide every high frequency
            for (int i = 0; i < BANDS; i++) {
                float pos = i * (arr.length() - 1f) / (BANDS - 1f);
                int lo = (int) Math.floor(pos);
                int hi = Math.min(lo + 1, arr.length() - 1);
                float fr = pos - lo;
                double v = arr.optDouble(lo, 0) + (arr.optDouble(hi, 0) - arr.optDouble(lo, 0)) * fr;
                bands[i] = (float) Math.max(0, Math.min(1, v));
            }
            latest = bands;
            postBands(bands);
        } catch (Throwable ignored) { }
    }

    private void postBands(float[] bands) {
        Listener l = listener;
        if (l == null) return;
        main.post(() -> l.onBands(bands));
    }

    private void postState(boolean connected) {
        Listener l = listener;
        if (l == null) return;
        main.post(() -> l.onState(connected));
    }
}
