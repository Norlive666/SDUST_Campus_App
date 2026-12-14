package com.sdust.shst;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import com.getcapacitor.*;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CapacitorPlugin(name = "CampusUpdate")
public class CampusUpdatePlugin extends Plugin {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private volatile ApkTransfer active;

    private File apk() { return new File(getContext().getCacheDir(), "campus-update.apk"); }
    private boolean valid(File file, PluginCall call) throws Exception {
        Context context = getContext();
        long size = call.getData().optLong("size", 0);
        if (!file.isFile() || file.length() == 0 || file.length() > ApkTransfer.LIMIT ||
            (size > 0 && file.length() != size)) return false;
        PackageManager pm = context.getPackageManager();
        PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
        PackageInfo installed = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
        if (archive == null || !context.getPackageName().equals(archive.packageName) ||
            !call.getString("version", "").equals(archive.versionName) || archive.versionCode <= installed.versionCode ||
            archive.signatures == null || archive.signatures.length == 0 ||
            !java.util.Arrays.equals(archive.signatures, installed.signatures)) return false;
        String hash = call.getString("sha256", "");
        if (hash.isEmpty()) return true;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] data = new byte[32768];
            int n;
            while ((n = in.read(data)) != -1) digest.update(data, 0, n);
        }
        return ApkTransfer.hex(digest.digest()).equalsIgnoreCase(hash);
    }
    private boolean allowed() {
        return Build.VERSION.SDK_INT < 26 || getContext().getPackageManager().canRequestPackageInstalls();
    }
    @PluginMethod public void status(PluginCall call) {
        io.execute(() -> {
            JSObject state = new JSObject();
            try { state.put("cached", valid(apk(), call)); }
            catch (Exception ignored) { state.put("cached", false); }
            state.put("allowed", allowed());
            call.resolve(state);
        });
    }
    @PluginMethod public synchronized void download(PluginCall call) {
        if (active != null) { call.reject("已有下载任务"); return; }
        ApkTransfer job = new ApkTransfer();
        active = job;
        io.execute(() -> {
            Exception failure = null;
            try {
                job.download(call.getString("url"), call.getData().optLong("size", 0),
                    call.getString("sha256", ""), apk(), (source, bytes, total) -> {
                        JSObject event = new JSObject();
                        event.put("source", source);
                        event.put("bytes", bytes);
                        event.put("total", total);
                        notifyListeners("progress", event);
                    }, file -> valid(file, call));
            } catch (Exception error) { failure = error; }
            finally { active = null; }
            if (failure == null) call.resolve();
            else call.reject(failure.getMessage());
        });
    }
    @PluginMethod public void cancel(PluginCall call) {
        ApkTransfer job = active;
        if (job != null) job.cancel();
        call.resolve();
    }
    @PluginMethod public void install(PluginCall call) {
        io.execute(() -> {
            try {
                File file = apk();
                if (!valid(file, call)) { call.reject("安装包已失效，请重新下载"); return; }
                boolean permission = allowed();
                Context ctx = getContext();
                Intent intent;
                if (!permission) {
                    intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.getPackageName()));
                } else {
                    Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
                    intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
                getActivity().runOnUiThread(() -> {
                    try {
                        getActivity().startActivity(intent);
                        JSObject state = new JSObject();
                        state.put("waiting", !permission);
                        call.resolve(state);
                    } catch (RuntimeException e) { call.reject("无法打开系统安装界面，请尝试浏览器下载"); }
                });
            } catch (Exception e) { call.reject("检查安装包失败，请重试"); }
        });
    }
    @Override protected void handleOnDestroy() {
        ApkTransfer job = active;
        if (job != null) job.cancel();
        io.shutdownNow();
    }
}
