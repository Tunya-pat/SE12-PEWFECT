package com.example.project.review;

/** สถานะการแสดงผลของรีวิว/ผลประเมิน หลังผู้ดูแลระบบตัดสินรายงาน (null ในข้อมูลเก่า = VISIBLE) */
public enum ContentVisibility {
    VISIBLE("แสดงตามปกติ"),
    HIDDEN("ถูกซ่อนชั่วคราวโดยผู้ดูแลระบบ"),
    REMOVED("ถูกลบโดยผู้ดูแลระบบ");

    private final String label;

    ContentVisibility(String label) { this.label = label; }

    public String getLabel() { return label; }

    public static boolean isVisible(ContentVisibility v) { return v == null || v == VISIBLE; }
}
