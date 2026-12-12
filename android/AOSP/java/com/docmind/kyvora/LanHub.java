package com.docmind.kyvora;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Ayni Wi-Fi agindaki cihazlar icin kucuk kopru (relay).
 * Hicbir sunucuya ihtiyac yoktur: host telefonu dinler, digerleri ona baglanir.
 *
 * Protokol (sade, HTTP benzeri):
 *   POST /push   govde: mesaj (JSON)          -> {"ok":true,"n":<toplam>}
 *   GET  /pull?since=N                        -> {"n":<toplam>,"msgs":["...","..."]}
 *   GET  /info                                -> {"ok":true,"n":<toplam>}
 *
 * Not: kopru yalnizca bir HIZLANDIRICIDIR; internet (MQTT) yolu her zaman aciktir.
 * Ayni Wi-Fi'daki herkes bu porta yazabildigi icin bellek ve es zamanli istek
 * sinirlidir (kaynak tuketimi / DoS korumasi).
 */
public class LanHub {

    public static final int PORT = 8791;

    private ServerSocket server;
    private volatile boolean running = false;
    private Thread acceptThread;

    private final List<String> log = Collections.synchronizedList(new ArrayList<String>());
    private static final int MAX = 4000;                       // en fazla mesaj
    private static final int MAX_MSG = 200000;                 // mesaj basina ust sinir (karakter)
    private static final long MAX_BYTES = 24L * 1024 * 1024;   // toplam bellek tavani
    private static final int MAX_CONNS = 24;                   // es zamanli istek
    private long bytes = 0;
    private final java.util.concurrent.atomic.AtomicInteger active =
            new java.util.concurrent.atomic.AtomicInteger();

    public synchronized int start() throws IOException {
        if (running) return PORT;
        server = new ServerSocket(PORT);
        server.setReuseAddress(true);
        running = true;
        acceptThread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        });
        acceptThread.setDaemon(true);
        acceptThread.start();
        return PORT;
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        server = null;
        /* oda kapandi: mesajlar RAM'de kalmasin */
        synchronized (log) { log.clear(); bytes = 0; }
    }

    public boolean isRunning() { return running; }

    private void loop() {
        while (running) {
            try {
                final Socket s = server.accept();
                if (active.incrementAndGet() > MAX_CONNS) {
                    active.decrementAndGet();
                    try { s.close(); } catch (Exception ignored) {}
                    continue;
                }
                /* her istek ayri is parcaciginda: yavas bir istemci digerlerini bloklamasin */
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        try { handle(s); } catch (Exception ignored) {
                        } finally {
                            try { s.close(); } catch (Exception ignored) {}
                            active.decrementAndGet();
                        }
                    }
                });
                t.setDaemon(true);
                t.start();
            } catch (Exception ignored) {
            }
        }
    }

    private void handle(Socket s) {
        try {
            s.setSoTimeout(8000);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            String first = in.readLine();
            if (first == null) return;
            String[] parts = first.split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String target = parts[1];

            int len = 0;
            String line;
            while ((line = in.readLine()) != null && line.length() > 0) {
                String low = line.toLowerCase(Locale.US);
                if (low.startsWith("content-length:")) {
                    try { len = Integer.parseInt(line.substring(15).trim()); } catch (Exception ignored) {}
                }
            }
            String body = "";
            if (len > 0) {
                char[] buf = new char[len];
                int read = 0;
                while (read < len) {
                    int r = in.read(buf, read, len - read);
                    if (r <= 0) break;
                    read += r;
                }
                body = new String(buf, 0, read);
            }

            String out;
            if (target.startsWith("/push") && "POST".equals(method)) {
                if (body.length() > 0 && body.length() < MAX_MSG) {
                    synchronized (log) {
                        log.add(body);
                        bytes += body.length();
                        while (log.size() > MAX || bytes > MAX_BYTES) {
                            String old = log.remove(0);
                            bytes -= old.length();
                        }
                    }
                }
                out = "{\"ok\":true,\"n\":" + log.size() + "}";
            } else if (target.startsWith("/pull")) {
                int since = 0;
                int q = target.indexOf("since=");
                if (q >= 0) {
                    try { since = Integer.parseInt(target.substring(q + 6).trim()); } catch (Exception ignored) {}
                }
                StringBuilder sb = new StringBuilder();
                sb.append("{\"n\":").append(log.size()).append(",\"msgs\":[");
                int from = Math.max(0, Math.min(since, log.size()));
                boolean first2 = true;
                for (int i = from; i < log.size(); i++) {
                    String m;
                    synchronized (log) { if (i >= log.size()) break; m = log.get(i); }
                    if (!first2) sb.append(',');
                    first2 = false;
                    sb.append('"').append(escape(m)).append('"');
                }
                sb.append("]}");
                out = sb.toString();
            } else {
                out = "{\"ok\":true,\"n\":" + log.size() + "}";
            }

            byte[] bytes = out.getBytes("UTF-8");
            OutputStream os = s.getOutputStream();
            String head = "HTTP/1.1 200 OK\r\n"
                    + "Content-Type: application/json; charset=utf-8\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Access-Control-Allow-Headers: *\r\n"
                    + "Access-Control-Allow-Methods: GET,POST,OPTIONS\r\n"
                    + "Cache-Control: no-store\r\n"
                    + "Connection: close\r\n"
                    + "Content-Length: " + bytes.length + "\r\n\r\n";
            os.write(head.getBytes("UTF-8"));
            os.write(bytes);
            os.flush();
        } catch (Exception ignored) {}
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') { sb.append('\\').append(c); }
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c < 0x20) { }
            else sb.append(c);
        }
        return sb.toString();
    }

    /** Telefonun Wi-Fi IPv4 adresi (orn. 192.168.1.34). Bulunamazsa null. */
    public static String ipv4() {
        try {
            java.util.Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                String nm = ni.getName() == null ? "" : ni.getName().toLowerCase(Locale.US);
                if (nm.startsWith("rmnet") || nm.startsWith("dummy") || nm.startsWith("tun")) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        String ip = a.getHostAddress();
                        if (ip != null && !ip.startsWith("127.")) return ip;
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
