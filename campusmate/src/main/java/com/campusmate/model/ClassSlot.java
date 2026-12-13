package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.json.JsonSerializable;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Map;

/**
 * One weekly class period of a course (part of the class routine).
 * A small value object: it is not stored on its own, it lives inside a Course (composition).
 */
public class ClassSlot implements JsonSerializable {
    private DayOfWeek day;
    private LocalTime start;
    private LocalTime end;
    private String room;

    public ClassSlot() { }

    public ClassSlot(DayOfWeek day, LocalTime start, LocalTime end, String room) {
        this.day = day;
        this.start = start;
        this.end = end;
        this.room = room;
    }

    /** Two slots conflict if they are on the same day and their time ranges overlap. */
    public boolean overlaps(ClassSlot other) {
        return other != null && day == other.day && start.isBefore(other.end) && other.start.isBefore(end);
    }

    public static ClassSlot fromJson(JsonObject o) {
        ClassSlot s = new ClassSlot();
        s.day = DayOfWeek.valueOf(o.getString("day", "SUNDAY").toUpperCase());
        s.start = o.getTime("start");
        s.end = o.getTime("end");
        s.room = o.getString("room", "");
        return s;
    }

    @Override
    public Map<String, Object> toJson() {
        return JsonObject.of("day", day, "start", start, "end", end, "room", room).toMap();
    }

    public DayOfWeek getDay() { return day; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public String getRoom() { return room; }

    @Override
    public String toString() { return day + " " + start + "-" + end + " (" + room + ")"; }
}
