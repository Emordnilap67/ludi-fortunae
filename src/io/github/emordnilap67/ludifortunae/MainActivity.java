package io.github.emordnilap67.ludifortunae;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    static final String HOST = "ludifortunae.app";
    static final String ORIGIN = "https://ludifortunae.app/";

    static final String FOLDER = "Ludi Fortunae";
    static final String[] WRITABLE = {"hoodie_log.csv"};

    static final String[] SWAPPABLE = {"geometry-dash-vault-codes.csv"};
    static final String CHANNEL = "caseoh_";
    static final int BG = Color.rgb(10, 6, 18);
    static final int REQ_READ = 3;
    static final int REQ_NOTE = 4;

    private String fromNote = "";

    private WebView web;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window w = getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in;
            }
        });

        web = new WebView(this);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setBackgroundColor(BG);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return serve(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost());
            }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                recreate();
                return true;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, new OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            back();
                        }
                    });
        }
        fromNote = noteDay(getIntent());
        web.loadUrl(ORIGIN);
        Reminder.schedule(this);
        askNote();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String d = noteDay(i);
        if (!d.isEmpty()) fromNote = d;
    }

    static String noteDay(Intent i) {
        String d = i == null ? null : i.getStringExtra("log");
        return d == null ? "" : d;
    }

    void askNote() {
        if (Reminder.allowed(this) || Reminder.after(this) < 0) return;
        SharedPreferences p = Reminder.prefs(this);
        if (p.getBoolean("asked", false)) return;
        p.edit().putBoolean("asked", true).apply();
        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();

            js("window.onResumeApp&&onResumeApp()");
        }
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        back();
    }

    private void back() {
        if (web == null) {
            moveTaskToBack(true);
            return;
        }
        web.evaluateJavascript("window.appBack?appBack():''", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String r) {
                if ("\"1\"".equals(r)) return;
                moveTaskToBack(true);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == REQ_READ || code == REQ_NOTE) js("window.onResumeApp&&onResumeApp()");
    }

    private void js(String code) {
        if (web != null) web.evaluateJavascript(code, null);
    }

    static File folder() {
        return new File(Environment.getExternalStorageDirectory(), FOLDER);
    }

    static void seed() {
        try {
            File d = folder();
            if (!d.isDirectory() && !d.mkdirs()) return;
            File h = new File(d, "hoodie_log.csv");
            if (!h.exists()) java.nio.file.Files.write(h.toPath(), "date,day,color,note\n".getBytes("UTF-8"));
            File g = new File(d, "geometry-dash-vault-codes.csv");
            if (!g.exists()) java.nio.file.Files.write(g.toPath(), "\uFEFFVault Order,Vault,Where,#,Code,Reward,Notes,Status,Redeemed\r\n".getBytes("UTF-8"));
        } catch (Exception ignored) {
        }
    }

    boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    void askAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception ignored) {

                }
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_READ);
        }
    }

    static boolean okName(String name) {
        return name != null && name.matches("[A-Za-z0-9_.\\-]{1,80}\\.csv") && !name.contains("..");
    }

    static boolean writable(String name) {
        if (!okName(name)) return false;
        for (String w : WRITABLE) if (w.equals(name)) return true;
        return false;
    }

    static String readText(File f) throws java.io.IOException {
        InputStream in = new FileInputStream(f);
        try {
            return readAll(in);
        } finally {
            in.close();
        }
    }

    static String readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        return out.toString("UTF-8");
    }

    static String checkRows(String head, String rows) {
        int cols = head.split(",", -1).length;
        if (rows == null || rows.length() < 2 || !rows.endsWith("\n")) return "no row to add";
        String[] ls = rows.substring(0, rows.length() - 1).split("\n", -1);
        for (String l : ls) {
            if (l.trim().isEmpty() || l.indexOf('"') >= 0 || l.indexOf('\r') >= 0) return "a row is not plain csv: " + l;
            if (l.split(",", -1).length != cols) return "a row has the wrong number of fields: " + l;
        }
        return null;
    }

    static String appendRow(File f, String rows, String key) {
        try {
            if (!f.isFile()) return f.getName() + " was not found in " + FOLDER;
            String text = readText(f);
            int nl = text.indexOf('\n');
            String head = (nl < 0 ? text : text.substring(0, nl)).replace("\r", "");
            String bad = checkRows(head, rows);
            if (bad != null) return bad;
            if (key == null || key.length() < 6) return "no date to check";
            for (String l : text.split("\n", -1)) {
                if (l.startsWith(key)) return key.substring(0, key.length() - 1) + " is already logged - nothing added";
            }
            String add = (text.isEmpty() || text.endsWith("\n")) ? rows : "\n" + rows;
            FileOutputStream out = new FileOutputStream(f, true);
            try {
                out.write(add.getBytes("UTF-8"));
                out.getFD().sync();
            } finally {
                out.close();
            }
            return "ok";
        } catch (Exception e) {
            return "could not write " + f.getName() + ": " + e.getMessage();
        }
    }

    static String takeBackRow(File f, String rows) {
        try {
            String text = readText(f);
            if (rows == null || rows.isEmpty() || !text.endsWith(rows)) return "the log changed since - nothing taken back";
            byte[] keep = text.substring(0, text.length() - rows.length()).getBytes("UTF-8");
            RandomAccessFile r = new RandomAccessFile(f, "rw");
            try {
                r.setLength(keep.length);
            } finally {
                r.close();
            }
            return "ok";
        } catch (Exception e) {
            return "could not undo: " + e.getMessage();
        }
    }

    SharedPreferences keys() {
        return getSharedPreferences("twitch", MODE_PRIVATE);
    }

    static class HttpError extends java.io.IOException {
        final int code;

        HttpError(int code, String body) {
            super("HTTP " + code + " " + body);
            this.code = code;
        }
    }

    static String http(String method, String url, String body, String cid, String token) throws java.io.IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(20000);
            c.setReadTimeout(20000);
            c.setRequestMethod(method);
            if (cid != null) c.setRequestProperty("Client-Id", cid);
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                OutputStream o = c.getOutputStream();
                try {
                    o.write(body.getBytes("UTF-8"));
                } finally {
                    o.close();
                }
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : readAll(in);
            if (code >= 400) throw new HttpError(code, text);
            return text;
        } finally {
            c.disconnect();
        }
    }

    String fetchBroadcasts() {
        String cid = keys().getString("id", ""), sec = keys().getString("secret", "");
        JSONObject out = new JSONObject();
        try {
            if (cid.isEmpty() || sec.isEmpty()) return out.put("error", "The Twitch keys are not in the app yet.").toString();
            String tok;
            try {
                tok = new JSONObject(http("POST", "https://id.twitch.tv/oauth2/token",
                        "client_id=" + URLEncoder.encode(cid, "UTF-8") + "&client_secret=" + URLEncoder.encode(sec, "UTF-8")
                                + "&grant_type=client_credentials", null, null)).getString("access_token");
            } catch (HttpError e) {
                return out.put("error", "Twitch turned the keys down (HTTP " + e.code + "). The secret may have been made new - change the keys.").toString();
            }
            JSONArray users = new JSONObject(http("GET", "https://api.twitch.tv/helix/users?login=" + CHANNEL, null, cid, tok))
                    .getJSONArray("data");
            if (users.length() == 0) return out.put("error", "No Twitch user called '" + CHANNEL + "'.").toString();
            String uid = users.getJSONObject(0).getString("id");
            JSONArray vids = new JSONArray();
            String cursor = null;
            for (int page = 0; page < 5; page++) {
                String url = "https://api.twitch.tv/helix/videos?user_id=" + uid + "&type=archive&first=100";
                if (cursor != null) url += "&after=" + URLEncoder.encode(cursor, "UTF-8");
                JSONObject d = new JSONObject(http("GET", url, null, cid, tok));
                JSONArray data = d.optJSONArray("data");
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject v = data.getJSONObject(i);
                        JSONObject keep = new JSONObject();
                        keep.put("created_at", v.optString("created_at", ""));
                        keep.put("duration", v.optString("duration", "?"));
                        vids.put(keep);
                    }
                }
                JSONObject pg = d.optJSONObject("pagination");
                cursor = pg == null ? null : pg.optString("cursor", null);
                if (cursor == null || cursor.isEmpty()) break;
            }
            return out.put("videos", vids).toString();
        } catch (HttpError e) {
            try {
                return out.put("error", "Twitch said no (HTTP " + e.code + ").").toString();
            } catch (Exception ignored) {
                return "{\"error\":\"Twitch said no\"}";
            }
        } catch (Exception e) {
            try {
                return out.put("error", "Could not reach Twitch - check the phone is online.").toString();
            } catch (Exception ignored) {
                return "{\"error\":\"Could not reach Twitch\"}";
            }
        }
    }

    static String swapText(File f, String was, String now) {
        try {
            if (!f.isFile()) return f.getName() + " was not found in " + FOLDER;
            String text = readText(f);
            if (was == null || !text.equals(was)) return "the file changed since it was read - nothing written";
            if (now == null || now.trim().length() < 20) return "nothing to write";
            if (!was.split("\n", 2)[0].equals(now.split("\n", 2)[0])) return "the header would change - nothing written";
            if (Math.abs(was.split("\n", -1).length - now.split("\n", -1).length) > 1) return "more than one line would change - nothing written";
            File tmp = new File(f.getParentFile(), "." + f.getName() + ".lf");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(now.getBytes("UTF-8"));
                out.getFD().sync();
            } finally {
                out.close();
            }
            if (!tmp.renameTo(f)) {
                FileOutputStream o2 = new FileOutputStream(f);
                try {
                    o2.write(now.getBytes("UTF-8"));
                    o2.getFD().sync();
                } finally {
                    o2.close();
                }
                tmp.delete();
            }
            return "ok";
        } catch (Exception e) {
            return "could not write " + f.getName() + ": " + e.getMessage();
        }
    }

    class Bridge {
        @JavascriptInterface
        public boolean hasAccess() {
            return MainActivity.this.hasAccess();
        }

        @JavascriptInterface
        public void askAccess() {
            h.post(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.askAccess();
                }
            });
        }

        @JavascriptInterface
        public String read(String name) {
            if (!okName(name)) return "";
            if (MainActivity.this.hasAccess()) seed();
            File f = new File(folder(), name);
            if (!f.isFile()) return "";
            try {
                return readText(f);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public synchronized String appendNew(String name, String rows, String key) {
            if (!writable(name)) return "the app cannot write to " + name;
            if (!MainActivity.this.hasAccess()) return "no file access - allow it in Settings";
            String r = appendRow(new File(folder(), name), rows, key);
            if ("ok".equals(r)) Reminder.cancel(MainActivity.this);
            return r;
        }

        @JavascriptInterface
        public String remindInfo() {
            try {
                return new JSONObject().put("after", Reminder.after(MainActivity.this))
                        .put("next", Reminder.next(MainActivity.this, System.currentTimeMillis()))
                        .put("live", Reminder.nextAt(System.currentTimeMillis(), 0))
                        .put("allowed", Reminder.allowed(MainActivity.this)).toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public String setRemind(int after) {
            if (after < -1 || after > 120) return "not a time";
            Reminder.setAfter(MainActivity.this, after);
            if (after >= 0 && !Reminder.allowed(MainActivity.this)) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTE);
                    }
                });
            }
            return "ok";
        }

        @JavascriptInterface
        public String fromReminder() {
            String d = fromNote;
            fromNote = "";
            return d;
        }

        @JavascriptInterface
        public synchronized String takeBack(String name, String rows) {
            if (!writable(name)) return "the app cannot write to " + name;
            return takeBackRow(new File(folder(), name), rows);
        }

        @JavascriptInterface
        public synchronized String swapFile(String name, String was, String now) {
            boolean ok = false;
            for (String w : SWAPPABLE) if (w.equals(name)) ok = true;
            if (!ok || !okName(name)) return "the app cannot write to " + name;
            if (!MainActivity.this.hasAccess()) return "no file access - allow it in Settings";
            return swapText(new File(folder(), name), was, now);
        }

        @JavascriptInterface
        public boolean hasTwitchKeys() {
            return !keys().getString("id", "").isEmpty() && !keys().getString("secret", "").isEmpty();
        }

        @JavascriptInterface
        public String setTwitchKeys(String id, String secret) {
            if (id == null || secret == null || id.trim().isEmpty() || secret.trim().isEmpty()) return "both are needed";
            boolean done = keys().edit().putString("id", id.trim()).putString("secret", secret.trim()).commit();
            return done ? "ok" : "could not keep them";
        }

        @JavascriptInterface
        public void twitch() {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final String json = fetchBroadcasts();
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            js("window.onTwitch&&onTwitch(" + json + ")");
                        }
                    });
                }
            }).start();
        }

        @JavascriptInterface
        public String version() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "";
            }
        }
    }

    private WebResourceResponse serve(Uri u) {
        if (!HOST.equals(u.getHost())) return null;
        String p = u.getPath() == null ? "/" : u.getPath();
        try {
            if (p.equals("/") || p.equals("/index.html")) return asset("index.html");
            String name = p.substring(1);
            if (!name.isEmpty() && !name.contains("..")) return asset(name);
        } catch (Exception e) {

        }
        return missing();
    }

    private WebResourceResponse asset(String name) throws java.io.IOException {
        InputStream in = getAssets().open(name);
        String type = "application/octet-stream";
        if (name.endsWith(".html")) type = "text/html";
        else if (name.endsWith(".woff")) type = "font/woff";
        else if (name.endsWith(".js")) type = "text/javascript";
        else if (name.endsWith(".css")) type = "text/css";
        else if (name.endsWith(".svg")) type = "image/svg+xml";
        else if (name.endsWith(".png")) type = "image/png";
        Map<String, String> head = new HashMap<String, String>();
        head.put("Cache-Control", name.endsWith(".html") ? "no-store" : "max-age=604800");
        return new WebResourceResponse(type, type.startsWith("text/") ? "UTF-8" : null, 200, "OK", head, in);
    }

    private WebResourceResponse missing() {
        Map<String, String> head = new HashMap<String, String>();
        head.put("Cache-Control", "no-store");
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", head,
                new ByteArrayInputStream(new byte[0]));
    }
}
