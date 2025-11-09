package ru.rsreu;

public class Segment {
    public enum SegmentType { CODE, STRING, CHAR, COMMENT }
    public final SegmentType type;
    public final String text;
    public Segment(SegmentType t, String txt) { this.type = t; this.text = txt; }
}