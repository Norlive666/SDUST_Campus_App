package com.sdust.shst.notification;

import android.app.Notification;
import android.content.Context;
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
    public static String status(Context ctx) {
        if (!miDevice()) return "当前设备使用普通课表通知";
        int version = protocol(ctx);
        if (version == 1 || version == 2) return "当前系统仅支持普通焦点通知";
        try {
            Bundle args = new Bundle();
            args.putString("package", ctx.getPackageName());
            Bundle state = ctx.getContentResolver().call(Uri.parse("content://miui.statusbar.notification.public"),
                "canShowFocus", null, args);
            if (state != null && state.containsKey("canShowFocus")) {
                if (!state.getBoolean("canShowFocus")) return "系统未允许焦点通知，请检查系统开关和应用授权";
                if (version >= 3) return "已允许焦点通知，实际展示由系统决定";
            }
        } catch (RuntimeException ignored) {}
        return "系统未返回完整授权信息，无法确认是否可上岛";
    }
    public static void attach(Context ctx, Notification note, ClassWindow window) {
        if (window == null || Build.VERSION.SDK_INT < 23 || !miDevice() || !enabled(ctx)) return;
        int version = protocol(ctx);
        if (version == 1 || version == 2) return;
        try {
            String name = ClassWindow.compact(window.course.name, 24);
            String room = ClassWindow.compact(window.course.room, 18);
            if (room.isEmpty()) room = "教室待定";
            String phase = window.inClass ? "正在上课" : "下一节课";
            JSONObject pic = new JSONObject().put("type", 1).put("pic", PIC);
            JSONObject left = new JSONObject().put("type", 1).put("picInfo", pic);
            JSONObject big = new JSONObject().put("imageTextInfoLeft", left)
                .put("textInfo", new JSONObject().put("title", window.clock));
            JSONObject island = new JSONObject().put("islandProperty", 1).put("islandOrder", false)
                .put("islandTimeout", window.secondsLeft).put("bigIslandArea", big)
                .put("smallIslandArea", new JSONObject().put("picInfo", pic));
            JSONObject param = new JSONObject().put("protocol", 1).put("business", "campus_course")
                .put("timeout", 1440).put("updatable", true).put("reopen", "reopen").put("filterWhenNoPermission", false)
                .put("islandFirstFloat", false).put("enableFloat", false)
                .put("ticker", phase).put("tickerPic", PIC).put("param_island", island)
                .put("baseInfo", new JSONObject().put("type", 2).put("title", name).put("content", phase + " · " + room))
                .put("hintInfo", new JSONObject().put("type", 1).put("title", window.label()));
            Bundle pics = new Bundle();
            pics.putParcelable(PIC, Icon.createWithResource(ctx, R.drawable.ic_course_island));
            note.extras.putBundle("miui.focus.pics", pics);
            note.extras.putString("miui.focus.param", new JSONObject().put("param_v2", param).toString());
        } catch (JSONException | RuntimeException ignored) {
            note.extras.remove("miui.focus.pics");
            note.extras.remove("miui.focus.param");
        }
    }
}
