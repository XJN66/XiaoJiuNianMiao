package com.zj3d.free;

import android.app.Activity;
import android.content.ContentValues;
import android.database.Cursor;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 小久念喵喵喵 · 安卓壳
 * 页面资源全部在 APK 内（assets/），通过本地假域名服务，保证 ES Module / importmap 正常，
 * 并且完全离线可用；导出文件通过 JS 桥写入系统「下载/小久念喵」目录。
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private static final int REQ_FILE = 1001;

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    /* 「用其他应用打开」传进来的文件：先落到缓存，等页面就绪后由 JS 取回 */
    private File pendingFile;
    private String pendingName = "";
    private String pendingMime = "";
    private long pendingSize = 0L;
    private String pendingToken = "";
    /* 小于这个体积直接整块读进内存返回，保证 Content-Length 与内容严格一致 */
    private static final long INLINE_LIMIT = 48L * 1024 * 1024;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Color.parseColor("#0B0E13"));
        getWindow().setNavigationBarColor(Color.parseColor("#0B0E13"));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0B0E13"));
        web.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.setSafeBrowsingEnabled(false);
        }

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebResourceResponse r = serveAsset(request.getUrl());
                return r != null ? r : super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (pendingFile != null) {
                    view.evaluateJavascript("window.__pullAndroidOpenWith && window.__pullAndroidOpenWith()", null);
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (u != null && HOST.equals(u.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    // 放宽类型过滤：STL/OBJ/PLY 等常被识别为 octet-stream，避免在选择器里被隐藏
                    intent.setType("*/*");
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"*/*"});
                    startActivityForResult(intent, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    toastOnUi("没有找到可用的文件选择器");
                    return false;
                }
            }
        });

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0E13"));
        root.addView(web);
        setContentView(root);

        handleIncoming(getIntent());
        web.loadUrl("https://" + HOST + "/index.html");
    }

    /* ---------- 「用其他应用打开」接收外部文件 ---------- */
    private void handleIncoming(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        Uri uri = null;
        if (Intent.ACTION_VIEW.equals(action)) {
            uri = intent.getData();
        } else if (Intent.ACTION_SEND.equals(action)) {
            uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        }
        if (uri == null) return;

        if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
            File f = new File(uri.getPath());
            if (!f.exists()) { toastOnUi("文件不存在：" + f.getName()); return; }
            pendingFile = f;
            pendingName = f.getName();
            pendingMime = intent.getType() != null ? intent.getType() : guessMime(f.getName());
            pendingSize = f.length();
            pendingToken = Long.toHexString(System.currentTimeMillis());
            return;
        }

        String name = queryName(uri);
        if (name == null || name.trim().isEmpty()) name = "外部文件";
        String mime = intent.getType();
        if (mime == null || mime.isEmpty()) mime = getContentResolver().getType(uri);
        if (mime == null || mime.isEmpty()) mime = guessMime(name);

        InputStream is = null;
        FileOutputStream fos = null;
        try {
            is = getContentResolver().openInputStream(uri);
            if (is == null) { toastOnUi("无法读取该文件"); return; }
            File out = new File(getCacheDir(), "openwith_" + System.currentTimeMillis() + extOf(name));
            fos = new FileOutputStream(out);
            byte[] buf = new byte[1 << 16];
            long total = 0;
            int n;
            while ((n = is.read(buf)) > 0) {
                total += n;
                if (total > 160L * 1024 * 1024) break;
                fos.write(buf, 0, n);
            }
            fos.flush();
            pendingFile = out;
            pendingName = name;
            pendingMime = mime;
            pendingSize = out.length();
            pendingToken = Long.toHexString(System.currentTimeMillis());
            cleanupOldOpenWith(out);
        } catch (Exception e) {
            toastOnUi("读取外部文件失败：" + e.getMessage());
        } finally {
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
            try { if (is != null) is.close(); } catch (Exception ignored) {}
        }
    }

    private String queryName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Exception ignored) {}
        }
        String last = uri.getLastPathSegment();
        return last == null ? "" : last;
    }

    private static String extOf(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('.');
        return i >= 0 ? name.substring(i) : "";
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncoming(intent);
        if (pendingFile != null && web != null) {
            web.postDelayed(new Runnable() {
                @Override public void run() {
                    web.evaluateJavascript("window.__pullAndroidOpenWith && window.__pullAndroidOpenWith()", null);
                }
            }, 400);
        }
    }

    /** 把 assets 里的文件当作 https 资源返回，得到正常的 secure origin。 */
    private WebResourceResponse serveAsset(Uri uri) {
        if (uri == null || !HOST.equals(uri.getHost())) return null;
        String path = uri.getPath();
        if (path == null || path.equals("/")) path = "/index.html";
        if (path.startsWith("/")) path = path.substring(1);

        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Cache-Control", "no-cache");

        if (path.equals("__openwith")) {
            File f = pendingFile;
            if (f == null || !f.exists()) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", headers, null);
            }
            String mime = (pendingMime == null || pendingMime.isEmpty()) ? "application/octet-stream" : pendingMime;
            long size = f.length();
            headers.put("Content-Length", String.valueOf(size));
            headers.put("Accept-Ranges", "none");
            headers.put("Cache-Control", "no-store");
            headers.put("X-OpenWith-Token", pendingToken == null ? "" : pendingToken);
            try {
                /* 整块读进内存：流式响应在部分 WebView 上会被截断，导致"导入的文件损坏" */
                if (size <= INLINE_LIMIT) {
                    byte[] bytes = readAll(f);
                    if (bytes.length != size) size = bytes.length;
                    headers.put("Content-Length", String.valueOf(size));
                    return new WebResourceResponse(mime, null, 200, "OK", headers,
                            new java.io.ByteArrayInputStream(bytes));
                }
                InputStream is = new FileInputStream(f);
                return new WebResourceResponse(mime, null, 200, "OK", headers, is);
            } catch (Exception e) {
                return new WebResourceResponse("text/plain", "utf-8", 500, "Error", headers, null);
            }
        }

        try {
            InputStream is = getAssets().open(path);
            return new WebResourceResponse(guessMime(path), "utf-8", 200, "OK", headers, is);
        } catch (IOException e) {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", headers, null);
        }
    }

    private static byte[] readAll(File f) throws IOException {
        long len = f.length();
        if (len > Integer.MAX_VALUE - 16) throw new IOException("文件过大");
        byte[] out = new byte[(int) len];
        FileInputStream in = new FileInputStream(f);
        try {
            int off = 0;
            while (off < out.length) {
                int n = in.read(out, off, out.length - off);
                if (n <= 0) break;
                off += n;
            }
            if (off == out.length) return out;
            byte[] cut = new byte[off];
            System.arraycopy(out, 0, cut, 0, off);
            return cut;
        } finally {
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    /** 清掉上一次「用其他应用打开」留下的缓存文件，避免缓存目录越堆越大 */
    private void cleanupOldOpenWith(File keep) {
        try {
            File[] list = getCacheDir().listFiles();
            if (list == null) return;
            for (File f : list) {
                if (f == null || !f.isFile()) continue;
                if (!f.getName().startsWith("openwith_")) continue;
                if (keep != null && f.getAbsolutePath().equals(keep.getAbsolutePath())) continue;
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        } catch (Exception ignored) {
        }
    }

    private static String guessMime(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".js") || p.endsWith(".mjs")) return "text/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".stl")) return "model/stl";
        return "application/octet-stream";
    }

    private void toastOnUi(final String msg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE) {
            if (fileCallback == null) return;
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    result = new Uri[n];
                    for (int i = 0; i < n; i++) {
                        result[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
                "(function(){try{return !!(window.__cadBack && window.__cadBack());}catch(e){return false;}})()",
                value -> {
                    if (!"true".equals(value)) {
                        finish();
                    }
                });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** 给网页用的原生能力：把导出的 STL / OBJ / PNG / JSON 写进系统下载目录。 */
    public class Bridge {

        @JavascriptInterface
        public String saveFile(String name, String mime, String base64) {
            if (name == null || name.trim().isEmpty()) name = "小久念喵_" + System.currentTimeMillis();
            if (mime == null || mime.isEmpty()) mime = "application/octet-stream";
            try {
                byte[] data = Base64.decode(base64 == null ? "" : base64, Base64.DEFAULT);
                if (data.length == 0) return "保存失败：文件内容为空";

                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/小久念喵喵喵");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) {
                    return "保存失败：系统未允许写入下载目录";
                }
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) return "保存失败：无法写入文件";
                os.write(data);
                os.flush();
                os.close();
                return "已保存到「下载 / 小久念喵喵喵 / " + name + "」";
            } catch (Exception e) {
                return "保存失败：" + e.getMessage();
            }
        }

        @JavascriptInterface
        public String pendingOpen() {
            if (pendingFile == null || !pendingFile.exists()) return "";
            /* 4 行：文件名 / MIME / 字节数 / 本次取回用的 token */
            return pendingName + "\n" + (pendingMime == null ? "" : pendingMime)
                    + "\n" + pendingFile.length()
                    + "\n" + (pendingToken == null ? "" : pendingToken);
        }

        @JavascriptInterface
        public void clearPendingOpen() {
            pendingFile = null;
            pendingName = "";
            pendingMime = "";
            pendingSize = 0L;
            pendingToken = "";
        }

        @JavascriptInterface
        public String appInfo() {
            return "小久念喵喵喵 · Android " + Build.VERSION.RELEASE;
        }
    }
}
