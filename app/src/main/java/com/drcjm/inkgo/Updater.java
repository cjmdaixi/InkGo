package com.drcjm.inkgo;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

final class Updater {
    private static final String ROOT = "https://online-go.drcjm.com/inkgo/";
    private static final int MAX_APK = 64 * 1024 * 1024;
    private final MainActivity app;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean busy;
    private File waiting;

    Updater(MainActivity app) { this.app = app; }

    private static final class Release {
        final long code;
        final int bytes;
        final String name, file, sha, notes;

        Release(JSONObject json) throws Exception {
            code = json.getLong("versionCode");
            name = json.getString("versionName");
            file = json.getString("apk");
            sha = json.getString("sha256");
            bytes = json.getInt("bytes");
            notes = json.optString("notes", "");
            if (!file.matches("InkGo-[a-zA-Z0-9._-]+[.]apk") || !sha.matches("[0-9a-f]{64}")
                    || bytes < 1 || bytes > MAX_APK || code <= 0) throw new IOException();
        }
    }

    private static int fetch(String name, OutputStream out, int limit) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection)new URL(ROOT + name).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("Cache-Control", "no-cache");
        try {
            if (connection.getResponseCode() != 200) throw new IOException();
            try (InputStream stream = connection.getInputStream()) {
                int total = 0, count;
                byte[] buffer = new byte[16384];
                while ((count = stream.read(buffer)) != -1) {
                    total += count;
                    if (total > limit || Thread.currentThread().isInterrupted()) throw new IOException();
                    out.write(buffer, 0, count);
                }
                return total;
            }
        } finally { connection.disconnect(); }
    }

    private boolean active() { return !app.isFinishing() && !app.isDestroyed(); }

    void check(boolean manual) {
        if (busy) { if (manual) app.toast("正在处理更新"); return; }
        busy = true;
        if (manual) app.toast("正在检查更新…");
        worker.execute(() -> {
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                fetch("version.json", out, 16384);
                Release release = new Release(new JSONObject(out.toString("UTF-8")));
                app.runOnUiThread(() -> {
                    busy = false;
                    if (!active()) return;
                    if (release.code > BuildConfig.VERSION_CODE) {
                        new AlertDialog.Builder(app).setTitle("发现新版本 " + release.name)
                                .setMessage(release.notes + "\n\n安装包大小 " + ((release.bytes + 1023)/1024) + " KB")
                                .setNegativeButton("稍后", null)
                                .setPositiveButton("下载并安装", (d,i) -> download(release)).show();
                    } else if (manual) app.toast("已是最新版本 " + BuildConfig.VERSION_NAME);
                });
            } catch (Exception e) {
                app.runOnUiThread(() -> {
                    busy = false;
                    if (manual && active()) app.toast("检查更新失败，请检查网络后重试");
                });
            }
        });
    }

    private void download(Release release) {
        if (busy) return;
        busy = true;
        AlertDialog progress = new AlertDialog.Builder(app).setMessage("正在下载并校验安装包…")
                .setCancelable(false).show();
        worker.execute(() -> {
            File dir = new File(app.getCacheDir(), "updates");
            File file = new File(dir, "InkGo.apk");
            try {
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (OutputStream out = new java.security.DigestOutputStream(new FileOutputStream(file), digest)) {
                    if (fetch(release.file, out, release.bytes) != release.bytes) throw new IOException();
                }
                StringBuilder hash = new StringBuilder();
                for (byte b : digest.digest()) hash.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
                if (!release.sha.contentEquals(hash)) throw new IOException();
                PackageManager pm = app.getPackageManager();
                PackageInfo local = pm.getPackageInfo(app.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo apk = pm.getPackageArchiveInfo(file.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (apk == null || !local.packageName.equals(apk.packageName)
                        || apk.getLongVersionCode() != release.code || release.code <= local.getLongVersionCode()
                        || !release.name.equals(apk.versionName) || apk.signingInfo == null
                        || !Arrays.equals(local.signingInfo.getApkContentsSigners(), apk.signingInfo.getApkContentsSigners()))
                    throw new IOException();
                app.runOnUiThread(() -> {
                    busy = false;
                    if (!active()) return;
                    progress.dismiss();
                    install(file);
                });
            } catch (Exception e) {
                file.delete();
                app.runOnUiThread(() -> {
                    busy = false;
                    if (!active()) return;
                    progress.dismiss();
                    app.toast("下载或安装包校验失败，已取消安装");
                });
            }
        });
    }

    private void install(File file) {
        if (!app.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(app).setTitle("允许安装更新")
                    .setMessage("请在系统设置中允许「墨弈」安装应用，然后返回继续。")
                    .setNegativeButton("取消", null).setPositiveButton("去设置", (d,i) -> {
                        try {
                            waiting = file;
                            app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + app.getPackageName())));
                        } catch (RuntimeException e) {
                            waiting = null;
                            app.toast("请在系统设置中手动开启安装权限");
                        }
                    }).show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(app, app.getPackageName()+".files", file);
            // Package replacement removes the old MainActivity. Keep the installer
            // out of InkGo's task so its Open button launches a fresh board.
            app.startActivity(new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            app.toast("无法打开系统安装器，请从更新网站下载安装");
        }
    }

    void onResume() {
        if (waiting == null) return;
        File apk = waiting;
        waiting = null;
        if (app.getPackageManager().canRequestPackageInstalls()) install(apk);
        else app.toast("未获得安装权限，已取消更新");
    }

    void close() { worker.shutdownNow(); }
}
