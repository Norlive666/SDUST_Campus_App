package com.sdust.shst.notification;

import com.sdust.shst.widget.WidgetSchedule;
import java.util.List;

/** Local wall-clock course phase. The displayed clock is a deadline, never a stale countdown. */
public final class ClassWindow {
    // Zero means "the entire day before the next class".
    public static final int ALL_DAY = 0;
    public static boolean validLead(int minutes) {
        return minutes == ALL_DAY || minutes == 10 || minutes == 20 || minutes == 30 ||
            minutes == 60 || minutes == 120;
    }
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
    public static String compact(String text, int limit) {
        String line = text.replaceAll("\\p{Cntrl}", " ").trim();
        return line.codePointCount(0, line.length()) <= limit ? line :
            line.substring(0, line.offsetByCodePoints(0, limit - 1)) + "…";
    }
}
