package com.sdust.shst;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;

/** Download to a temporary file. Publish it only after a full, validated read. */
final class ApkTransfer {
    static final long LIMIT = 256L * 1024 * 1024;
    static final String BASE = "https://github.com/Norlive666/SDUST_Campus_App/releases/download/";
    private static final String[] SOURCES = {"https://ghfast.top/", "https://gh-proxy.com/", ""};
    private static final String[] NAMES = {"极速镜像", "备用镜像", "GitHub"};
    interface Progress { void send(String source, long bytes, long total); }
    interface Validate { boolean accept(File file) throws Exception; }
    private volatile HttpURLConnection connection;
    private volatile boolean cancelled;
    void cancel() {
        cancelled = true;
        HttpURLConnection c = connection;
        if (c != null) c.disconnect();
    }
    private void check() throws InterruptedIOException {
        if (cancelled || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("已取消下载");
    }
    static boolean validUrl(String url) {
        return url != null && url.startsWith(BASE) &&
            url.substring(BASE.length()).matches("v?[0-9]+(?:\\.[0-9]+){1,2}(?:\\+[A-Za-z0-9._-]+)?/[A-Za-z0-9_%.+-]+\\.[Aa][Pp][Kk]");
    }
    static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }
    void download(String url, long expected, String hash, File target, Progress progress, Validate validate) throws Exception {
        if (!validUrl(url) || expected > LIMIT || expected < 0) throw new IOException("更新信息不正确");
        File part = File.createTempFile("campus-", ".apk", target.getParentFile());
        try {
            for (int i = 0; i < SOURCES.length; i++) {
                check();
                try {
                    progress.send(NAMES[i], 0, expected);
                    fetch(SOURCES[i] + url, NAMES[i], part, expected, hash, progress);
                    check();
                    if (!validate.accept(part)) throw new IOException("安装包与本应用不匹配");
                    check();
                    if (!part.renameTo(target)) throw new IOException("保存安装包失败");
                    return;
                } catch (Exception e) {
                    check();
                    if (i == SOURCES.length - 1) throw new IOException("下载或校验失败，请重试或使用浏览器下载", e);
                }
            }
        } finally {
            if (part.exists()) part.delete();
        }
    }
    private void fetch(String url, String source, File part, long expected, String hash, Progress progress) throws Exception {
        URI next = new URI(url);
        for (int hop = 0; hop <= 5; hop++) {
            check();
            if (!"https".equalsIgnoreCase(next.getScheme()) || next.getUserInfo() != null) throw new IOException("下载链接无效");
            HttpURLConnection c = (HttpURLConnection) next.toURL().openConnection();
            connection = c;
            try {
                check();
                c.setConnectTimeout(12000);
                c.setReadTimeout(25000);
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setRequestProperty("Accept-Encoding", "identity");
                c.setRequestProperty("User-Agent", "SDUST-Campus-Android");
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = c.getHeaderField("Location");
                    if (location == null) throw new IOException("缺少跳转地址");
                    next = next.resolve(location);
                    continue;
                }
                if (code != 200) throw new IOException("HTTP " + code);
                long size = c.getContentLength();
                if (size > LIMIT || (expected > 0 && size > 0 && size != expected)) throw new IOException("安装包大小不符");
                try (InputStream input = c.getInputStream(); OutputStream output = new FileOutputStream(part)) {
                    copy(input, output, expected > 0 ? expected : Math.max(0, size), hash, source, progress);
                }
                return;
            } finally { connection = null; c.disconnect(); }
        }
        throw new IOException("重定向次数过多");
    }
    void copy(InputStream in, OutputStream out, long total, String hash, String name, Progress progress) throws Exception {
        byte[] buf = new byte[32768];
        byte[] header = {80, 75, 3, 4};
        long count = 0, last = 0;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        while (true) {
            check();
            int n = in.read(buf);
            if (n < 0) break;
            for (int i = 0; i < n && count+i < 4; i++)
                if (buf[i] != header[(int) count+i]) throw new IOException("无效安装包");
            count += n;
            if (count > LIMIT || (total > 0 && count > total)) throw new IOException("文件过大");
            out.write(buf, 0, n);
            digest.update(buf, 0, n);
            long now = System.nanoTime();
            if (last == 0 || now - last > 100000000L) { progress.send(name, count, total); last = now; }
        }
        check();
        if (count < 4 || (total > 0 && count != total)) throw new IOException("下载不完整");
        if (!hash.isEmpty() && !hex(digest.digest()).equalsIgnoreCase(hash)) throw new IOException("安装包校验失败");
        progress.send(name, count, count);
    }
}
