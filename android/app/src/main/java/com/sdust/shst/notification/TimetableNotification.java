package com.sdust.shst.notification;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.sdust.shst.MainActivity;
import com.sdust.shst.R;
import com.sdust.shst.widget.WidgetSchedule;
import com.sdust.shst.widget.WidgetSnapshot;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Local cached schedule only. Never requests school credentials or network access. */
public final class TimetableNotification {
    public static final String CHANNEL = "daily_timetable";
    private static final int ID = 1601;
    private static final int TEST_ID = 1602;
    public static boolean enabled(Context context) {
        return WidgetSnapshot.prefs(context).getBoolean("notification_enabled", true);
    }
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "锁屏今日课表", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("显示今日课程、上课时间和教室，静默更新");
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }
    public static boolean allowed(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = context.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL);
            return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }
    /** Returns whether future date/course-boundary refreshes are needed, even without a desktop widget. */
    public static boolean refresh(Context context) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!enabled(context) || !ClassIsland.enabled(context)) manager.cancel(TEST_ID);
        WidgetSnapshot snapshot = WidgetSnapshot.read(context);
        Calendar now = Calendar.getInstance();
        snapshot.hasCache = snapshot.hasCache && WidgetSchedule.cacheCurrent(snapshot.validFrom, snapshot.validUntil, now);
        int week = WidgetSchedule.week(snapshot.monday, snapshot.anchorWeek, now);
        if (!enabled(context) || !snapshot.loggedIn || !snapshot.hasCache || week == 0 || !allowed(context)) {
            manager.cancel(ID);
            return false;
        }
        createChannel(context);
        List<WidgetSchedule.Course> courses = WidgetSchedule.today(snapshot.courses, week, now);
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        ClassWindow window = ClassIsland.enabled(context) && ClassIsland.supported(context)
            ? ClassWindow.at(courses, minute, now.get(Calendar.SECOND), ClassIsland.leadMinutes(context)) : null;
        Notification notification;
        if (window != null) {
            notification = courseNotification(context, window, false);
        } else {
            NotificationContent content = new NotificationContent(courses, minute);
            String date = new SimpleDateFormat("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE).format(now.getTime());
            notification = builder(context, ID, -1)
                .setContentTitle(content.title).setContentText(content.subtitle).setSubText("今日课表")
                .setStyle(new NotificationCompat.BigTextStyle().setBigContentTitle("今日 " + courses.size() + " 节课")
                    .bigText(content.expanded).setSummaryText(date + " · 第" + week + "周"))
                .build();
        }
        try { manager.notify(ID, notification); return true; }
        catch (RuntimeException failure) {
            if (ClassIsland.hasExtension(notification)) {
                ClassIsland.clear(notification);
                try { manager.notify(ID, notification); return true; } catch (RuntimeException ignored) {}
            }
            manager.cancel(ID);
            return false;
        }
    }

    // HyperOS can expand either its own template or Android's BigTextStyle.
    // Both must describe the same single course, even if promotion is denied.
    private static Notification courseNotification(Context context, ClassWindow window, boolean test) {
        String phase = test ? "30 秒后结束" : window.phase();
        NotificationCompat.Builder builder = builder(context, test ? TEST_ID : ID, test ? -1 : window.course.section)
            .setContentTitle(window.course.name).setContentText(window.room() + " · " + window.label())
            .setSubText(phase)
            .setStyle(new NotificationCompat.BigTextStyle().setBigContentTitle(window.course.name)
                .bigText(window.details())
                .setSummaryText(phase + " · " + window.label()));
        if (test) builder.setTimeoutAfter(window.secondsLeft * 1000L);
        Notification note = builder.build();
        ClassIsland.attach(context, note, window);
        return note;
    }

    private static NotificationCompat.Builder builder(Context context, int requestId, int section) {
        Intent launch = new Intent(context, MainActivity.class).setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER).putExtra("open_timetable", true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (section >= 0) launch.putExtra("course_section", section);
        PendingIntent open = PendingIntent.getActivity(context, requestId, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Channel-level silence keeps this standalone. Compat.setSilent would add a group.
        return new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_timetable).setColor(0xFF486F70)
            .setContentIntent(open).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT).setOnlyAlertOnce(true)
            .setShowWhen(false).setOngoing(true).setAutoCancel(false);
    }

    public static boolean canTest(Context context) {
        return ClassIsland.canTest(context);
    }
    public static String testIsland(Context context) {
        if (!canTest(context)) return "请先检查系统通知权限和超级岛开关";
        createChannel(context);
        Notification note = courseNotification(context, ClassWindow.preview(), true);
        if (!ClassIsland.hasExtension(note)) return "本机未能生成超级岛数据，请检查系统协议版本";
        try {
            NotificationManagerCompat.from(context).notify(TEST_ID, note);
            return "已试发，请返回桌面查看，30 秒后自动结束";
        } catch (RuntimeException error) { return "系统未接受测试通知，请检查通知权限"; }
    }

    private static String courseStatus(Context context) {
        if (!enabled(context) || !ClassIsland.enabled(context)) return "请开启课表通知和超级岛";
        if (!allowed(context)) return "请允许应用通知和「锁屏今日课表」通知类别";
        WidgetSnapshot snapshot = WidgetSnapshot.read(context);
        if (!snapshot.loggedIn || !snapshot.hasCache) return "请先登录并同步课表";
        Calendar now = Calendar.getInstance();
        int week = WidgetSchedule.week(snapshot.monday, snapshot.anchorWeek, now);
        if (week == 0 || !WidgetSchedule.cacheCurrent(snapshot.validFrom, snapshot.validUntil, now))
            return "请校准当前学期和周次，再同步课表";
        List<WidgetSchedule.Course> courses = WidgetSchedule.today(snapshot.courses, week, now);
        if (courses.isEmpty()) return "第 " + week + " 周 · 今天没有课";
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        if (WidgetSchedule.firstUpcoming(courses, minute) >= courses.size()) return "今天的课程已结束";
        ClassWindow window = ClassWindow.at(courses, minute, now.get(Calendar.SECOND), ClassIsland.leadMinutes(context));
        return window == null ? "还没到设置的课前显示时间" : "当前应显示 " + window.summary();
    }

    public static String diagnose(Context context) {
        StringBuilder result = new StringBuilder(courseStatus(context)).append("\n").append(ClassIsland.status(context));
        if (Build.VERSION.SDK_INT < 23 || !allowed(context)) return result.toString();
        try {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
                if (channel != null && channel.getImportance() == NotificationManager.IMPORTANCE_MIN)
                    result.append("\n通知重要性过低，请调高课表通知等级");
            }
            for (StatusBarNotification active : manager.getActiveNotifications()) {
                if (active.getId() != ID || active.getTag() != null) continue;
                Notification note = active.getNotification();
                if (ClassIsland.hasIsland(note)) result.append("\n课表通知已包含超级岛数据");
                else if (!ClassIsland.hasExtension(note)) result.append("\n当前是普通课表通知");
                if (Build.VERSION.SDK_INT >= 36 && (note.flags & 0x00040000) != 0)
                    result.append("\n系统已将课表设为实时通知");
                break;
            }
        } catch (RuntimeException ignored) { result.append("\n无法读取当前通知"); }
        return result.toString();
    }
}
