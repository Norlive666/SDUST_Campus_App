package com.sdust.shst.notification;

import com.sdust.shst.widget.WidgetSchedule;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local wall-clock course phase. The displayed clock is a deadline, never a stale countdown. */
public final class ClassWindow {
    // Zero means "the entire day before the next class".
    public static final int ALL_DAY = 0;
    public static boolean validLead(int minutes) {
        return minutes == ALL_DAY || minutes == 10 || minutes == 20 || minutes == 30 ||
            minutes == 60 || minutes == 120;
    }
    private static final Pattern ROOM_CODE = Pattern.compile(
        "(?i)([a-z]{1,3}\\d{1,2})\\s*[-–—－]\\s*(\\d{2,4}[a-z]?)");
    public final WidgetSchedule.Course course;
    public final boolean inClass;
    public final int secondsLeft;
    public final String clock;
    private ClassWindow(WidgetSchedule.Course value, boolean started, int remaining) {
        course = value;
        inClass = started;
        secondsLeft = remaining;
        String time = WidgetSchedule.TIMES[value.section];
        clock = started ? time.substring(time.length() - 5) : time.substring(0, 5);
    }
    public static ClassWindow at(List<WidgetSchedule.Course> courses, int minute, int second, int leadMinutes) {
        int index = WidgetSchedule.firstUpcoming(courses, minute);
        if (index >= courses.size()) return null;
        WidgetSchedule.Course course = courses.get(index);
        int start = WidgetSchedule.STARTS[course.section];
        if (leadMinutes != ALL_DAY && minute < start - leadMinutes) return null;
        boolean started = minute >= start;
        int boundary = started ? WidgetSchedule.ENDS[course.section] : start;
        return new ClassWindow(course, started, Math.max(1, (boundary - minute) * 60 - second));
    }
    public String label() { return clock + (inClass ? " 下课" : " 上课"); }
    static ClassWindow preview() {
        WidgetSchedule.Course sample = new WidgetSchedule.Course("超级岛测试 · 示例课程", "J1-302",
            0, 0, Collections.emptyList());
        return new ClassWindow(sample, false, 30);
    }
    public String phase() { return inClass ? "正在上课" : "下一节课"; }
    public String room() {
        String text = compact(course.room, 60);
        return text.isEmpty() || text.equals("教室未定") ? "教室待定" : text;
    }
    public String shortRoom() {
        String text = room();
        Matcher code = ROOM_CODE.matcher(text);
        if (code.find()) return code.group(1) + "-" + code.group(2);
        return compact(text.replaceAll("\\s+", ""), 7);
    }
    public String summary() { return shortRoom() + " " + clock; }
    public String period() {
        int first = course.section * 2 + 1;
        return "第 " + first + "–" + (first + 1) + " 节 · " + WidgetSchedule.TIMES[course.section];
    }
    public String details() {
        String teacher = compact(course.teacher, 40);
        return room() + "\n" + period() + (teacher.isEmpty() ? "" : "\n任课教师 · " + teacher);
    }
    public String locationAndTeacher() {
        String teacher = compact(course.teacher, 40);
        return teacher.isEmpty() ? room() : room() + " · " + teacher;
    }
    public static String compact(String text, int limit) {
        String line = text.replaceAll("\\p{Cntrl}", " ").trim();
        return line.codePointCount(0, line.length()) <= limit ? line :
            line.substring(0, line.offsetByCodePoints(0, limit - 1)) + "…";
    }
}
