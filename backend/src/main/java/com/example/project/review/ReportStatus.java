package com.example.project.review;

/** ผลการพิจารณารายงานของผู้ดูแลระบบ */
public enum ReportStatus {
    PENDING("รอตรวจสอบ"),
    KEPT("คงไว้ (ยกคำร้อง)"),
    HIDDEN("ซ่อนชั่วคราว"),
    REMOVED("ลบแล้ว"),
    /** เคยซ่อนชั่วคราว แล้วผู้ดูแลคืนการแสดงผล (ลบแล้วคืนไม่ได้) */
    RESTORED("คืนการแสดงผลแล้ว");

    private final String label;

    ReportStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
