package com.sdust.shst;

import com.sdust.shst.notification.ClassWindow;
import com.sdust.shst.widget.WidgetSchedule.Course;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import java.net.*;

public class CampusAndroidCheck {
    static int count;
    static void check(boolean result) {
        if (!result) throw new AssertionError("Check " + (count + 1));
        count++;
    }
    static final List<Course> day = Arrays.asList(
        new Course("数学", "J1", 0, 0, Arrays.asList(1)),
        new Course("信号", "J2", 0, 4, Arrays.asList(1)));
    static ClassWindow at(int minute, int lead) { return ClassWindow.at(day, minute, 0, lead); }
    static void classes() {
        check(ClassWindow.ALL_DAY == 0);
        check(at(0, 0).clock.equals("08:00"));
        check(at(400, 0).secondsLeft == 80 * 60);
        check(!at(479, 0).inClass);
        check(at(480, 0).inClass && at(480, 0).clock.equals("09:50"));
        check(ClassWindow.at(day, 589, 59, 0).secondsLeft == 1);
        check(at(590, 0).course.room.equals("J2") && at(590, 0).label().equals("19:00 上课"));
        check(at(1140, 0).label().equals("20:50 下课"));
        check(at(1250, 0) == null);
        check(ClassWindow.at(Collections.emptyList(), 0, 0, 0) == null);
        for (int lead : new int[]{10,20,30,60,120}) {
            check(ClassWindow.validLead(lead) && at(480 - lead - 1, lead) == null);
            check(at(480 - lead, lead) != null && at(480, lead).inClass);
            check(at(590, lead) == null);
        }
        check(!ClassWindow.validLead(-1) && !ClassWindow.validLead(999));
        check(ClassWindow.compact("中😀文字符", 3).equals("中😀…"));
        List<Course> sessions = Arrays.asList(
            new Course("信号与系统", "青岛校区 J1-302室", 0, 0, Arrays.asList(1), "陈老师"),
            new Course("概率论", "J3-105", 0, 1, Arrays.asList(1)));
        ClassWindow before = ClassWindow.at(sessions, 470, 0, 0);
        ClassWindow during = ClassWindow.at(sessions, 480, 0, 0);
        ClassWindow between = ClassWindow.at(sessions, 590, 0, 0);
        check(before.summary().equals("J1-302 08:00") && before.phase().equals("下一节课"));
        check(during.summary().equals("J1-302 09:50") && during.phase().equals("正在上课"));
        check(during.course.name.equals("信号与系统") && during.details().equals(
            "青岛校区 J1-302室\n第 1–2 节 · 08:00–09:50\n任课教师 · 陈老师"));
        check(before.locationAndTeacher().equals("青岛校区 J1-302室 · 陈老师"));
        check(between.summary().equals("J3-105 10:10") && between.course.name.equals("概率论"));
        check(between.details().equals("J3-105\n第 3–4 节 · 10:10–12:00"));
        check(ClassWindow.at(sessions, 720, 0, 0) == null);
        check(at(1140, 0).period().equals("第 9–10 节 · 19:00–20:50"));
        Course unknown = new Course("体育", " ", 0, 0, Arrays.asList(1));
        check(ClassWindow.at(Collections.singletonList(unknown), 400, 0, 0).summary().equals("教室待定 08:00"));
    }
    static byte[] data = {80,75,3,4,1,2,3,4};
    static int calls;
    static void invalid(byte[] bytes, long length, String sha, boolean cancel) throws Exception {
        ApkTransfer transfer = new ApkTransfer();
        if (cancel) transfer.cancel();
        try {
            transfer.copy(new ByteArrayInputStream(bytes), new ByteArrayOutputStream(), length, sha, "mock", (s,n,t)->{});
            throw new AssertionError("Invalid download accepted");
        } catch (IOException expected) { check(true); }
    }
    static void transfer() throws Exception {
        String url = ApkTransfer.BASE + "v1.0.32/SDUST_Campus_v1.0.32.apk";
        check(ApkTransfer.validUrl(url));
        check(!ApkTransfer.validUrl(url.replace("https:", "http:")));
        check(!ApkTransfer.validUrl(url.replace("SDUST_Campus_App","other")));
        check(!ApkTransfer.validUrl(url + ".html"));
        invalid(new byte[]{60,104,116,109,108},5,"",false);
        invalid(data,10,"",false);
        invalid(data,5,"",false);
        invalid(data,8,"deadbeef",false);
        invalid(data,8,"",true);
        final String hash = ApkTransfer.hex(MessageDigest.getInstance("SHA-256").digest(data));
        URL.setURLStreamHandlerFactory(protocol -> !protocol.equals("https") ? null : new URLStreamHandler() {
            protected URLConnection openConnection(URL u) {
                calls++;
                return new HttpURLConnection(u) {
                    public boolean usingProxy(){return false;}
                    public void disconnect(){}
                    public void connect(){}
                    public int getResponseCode(){return calls==1 ? 503 : calls==2 ? 302 : 200;}
                    public String getHeaderField(String name){return name.equals("Location") ? "/next.apk" : null;}
                    public int getContentLength(){return data.length;}
                    public InputStream getInputStream(){return new ByteArrayInputStream(data) {
                        public int read(byte[] b, int off, int n){return super.read(b,off,Math.min(1,n));}
                    };}
                };
            }
        });
        File dir = java.nio.file.Files.createTempDirectory("apk-test").toFile();
        File target = new File(dir,"cache.apk");
        List<String> events = new ArrayList<>();
        try {
            new ApkTransfer().download(url, data.length, hash, target,
                (s,n,t)->events.add(s + n), file->file.length()==data.length);
            check(calls == 3 && events.contains("备用镜像8"));
            check(Arrays.equals(java.nio.file.Files.readAllBytes(target.toPath()),data));
            try {
                new ApkTransfer().download(url,data.length,hash,target,(s,n,t)->{},file->false);
                throw new AssertionError("Bad package accepted");
            } catch (IOException ok) { check(dir.list().length == 1 && target.exists()); }
        } finally { target.delete(); dir.delete(); }
    }
    public static void main(String[] args) throws Exception {
        classes(); transfer();
        System.out.println("Campus Android: " + count + " checks passed");
    }
}
