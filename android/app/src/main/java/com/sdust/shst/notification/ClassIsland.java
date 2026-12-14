package com.sdust.shst.notification;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import com.sdust.shst.R;
import com.sdust.shst.widget.WidgetSnapshot;
import org.json.JSONObject;
import org.json.JSONException;

/** Optional HyperOS extension on the existing daily notification. */
public final class ClassIsland {
    private static final String PIC = "miui.focus.pic_course";
    private static final String REQUEST = "android.requestPromotedOngoing";
    private static final String CRITICAL = "android.shortCriticalText";
    private static final String PARAM = "miui.focus.param";
    private static final String PICS = "miui.focus.pics";
    private static final String PREF = "course_island";
    public static boolean enabled(Context context) {
        return WidgetSnapshot.prefs(context).getBoolean(PREF, true);
    }
    public static int leadMinutes(Context context) {
        int lead = WidgetSnapshot.prefs(context).getInt("island_lead_minutes", ClassWindow.ALL_DAY);
        return ClassWindow.validLead(lead) ? lead : ClassWindow.ALL_DAY;
    }
    public static boolean configure(Context context, boolean value, int minutes) {
        return ClassWindow.validLead(minutes) && WidgetSnapshot.prefs(context).edit().putBoolean(PREF, value)
            .putInt("island_lead_minutes", minutes).commit();
    }
    private static boolean miDevice() {
        for (String name : new String[]{Build.MANUFACTURER, Build.BRAND})
            if ("xiaomi".equalsIgnoreCase(name) || "redmi".equalsIgnoreCase(name) || "poco".equalsIgnoreCase(name)) return true;
        return false;
    }
    private static int protocol(Context ctx) {
        try { return Settings.System.getInt(ctx.getContentResolver(), "notification_focus_protocol", 0); }
        catch (RuntimeException e) { return 0; }
    }
    private static Boolean focusAllowed(Context ctx) {
        try {
            Bundle args = new Bundle();
            args.putString("package", ctx.getPackageName());
            Bundle state = ctx.getContentResolver().call(Uri.parse("content://miui.statusbar.notification.public"),
                "canShowFocus", null, args);
            if (state != null && state.containsKey("canShowFocus")) return state.getBoolean("canShowFocus");
        } catch (RuntimeException ignored) {}
        return null;
    }

    static boolean canTest(Context ctx) {
        return Build.VERSION.SDK_INT >= 26 && (miDevice() || Build.VERSION.SDK_INT >= 36)
            && enabled(ctx) && TimetableNotification.enabled(ctx) && TimetableNotification.allowed(ctx);
    }

    static String status(Context ctx) {
        StringBuilder info = new StringBuilder();
        if (miDevice()) {
            int version = protocol(ctx);
            info.append(version <= 0 ? "小米未返回协议版本" : "小米焦点通知协议 v" + version);
            if (version == 1 || version == 2) info.append("，不支持超级岛");
            Boolean allowed = focusAllowed(ctx);
            info.append("\n").append(allowed == null ? "系统未返回焦点通知授权状态" :
                allowed ? "山科小站已获焦点通知授权" : "焦点通知未授权。请检查系统开关，应用也可能尚未获小米开通");
        } else info.append("非小米设备，无法使用小米超级岛");
        if (Build.VERSION.SDK_INT >= 36) {
            String permission = "系统未返回状态";
            try {
                Object value = NotificationManager.class.getMethod("canPostPromotedNotifications")
                    .invoke(ctx.getSystemService(NotificationManager.class));
                permission = Boolean.TRUE.equals(value) ? "已允许" : "未允许，请检查实时通知开关";
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            info.append("\nAndroid 实时通知 · ").append(permission);
        }
        return info.toString();
    }

    static boolean hasIsland(Notification note) {
        Bundle pics = note.extras.getBundle(PICS);
        return note.extras.containsKey(PARAM) && pics != null && pics.containsKey(PIC);
    }
    static boolean hasExtension(Notification note) {
        return note.extras.containsKey(PARAM) || note.extras.getBoolean(REQUEST);
    }
    static void clear(Notification note) {
        for (String key : new String[]{PARAM, PICS, REQUEST, CRITICAL}) note.extras.remove(key);
    }

    static void attach(Context ctx, Notification note, ClassWindow window) {
        if (window == null || !enabled(ctx)) return;
        String room = ClassWindow.compact(window.course.room, 18);
        String phase = window.inClass ? "正在上课" : "下一节课";
        attach(ctx, note, ClassWindow.compact(window.course.name, 24), phase,
            room.isEmpty() ? "教室待定" : room, window.clock, window.label(), window.secondsLeft);
    }

    static void attachTest(Context ctx, Notification note) {
        attach(ctx, note, "山科小站", "超级岛测试", "30 秒后结束", "测试", "30 秒", 30);
    }

    private static void attach(Context ctx, Notification note, String name, String phase, String room,
                               String clock, String label, int seconds) {
        // The system can use live updates independently of Xiaomi's focus permission.
        if (Build.VERSION.SDK_INT >= 36) {
            note.extras.putBoolean(REQUEST, true);
            note.extras.putString(CRITICAL, clock);
        }
        if (Build.VERSION.SDK_INT < 23 || !miDevice()) return;
        int version = protocol(ctx);
        if (version == 1 || version == 2) return;
        try {
            JSONObject pic = new JSONObject().put("type", 1).put("pic", PIC);
            JSONObject left = new JSONObject().put("type", 1).put("picInfo", pic);
            JSONObject big = new JSONObject().put("imageTextInfoLeft", left)
                .put("textInfo", new JSONObject().put("title", clock));
            JSONObject island = new JSONObject().put("islandProperty", 1).put("islandOrder", false)
                .put("islandTimeout", seconds).put("bigIslandArea", big)
                .put("smallIslandArea", new JSONObject().put("picInfo", pic));
            JSONObject param = new JSONObject().put("protocol", 1).put("business", "campus_course")
                .put("timeout", 1440).put("updatable", true).put("reopen", "reopen").put("filterWhenNoPermission", false)
                .put("islandFirstFloat", false).put("enableFloat", false)
                .put("ticker", phase).put("tickerPic", PIC).put("param_island", island)
                .put("baseInfo", new JSONObject().put("type", 2).put("title", name).put("content", phase + " · " + room))
                .put("hintInfo", new JSONObject().put("type", 1).put("title", label));
            // SystemUI can read this icon without resolving our vector in a foreign package.
            Drawable icon = ctx.getDrawable(R.drawable.ic_course_island);
            if (icon == null) return;
            Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, bitmap.getWidth(), bitmap.getHeight());
            icon.draw(new Canvas(bitmap));
            Bundle pics = new Bundle();
            pics.putParcelable(PIC, Icon.createWithBitmap(bitmap));
            note.extras.putBundle(PICS, pics);
            note.extras.putString(PARAM, new JSONObject().put("param_v2", param).toString());
        } catch (JSONException | RuntimeException ignored) {
            note.extras.remove(PICS);
            note.extras.remove(PARAM);
        }
    }
}
