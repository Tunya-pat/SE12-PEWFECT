package com.example.project.promotion.model;

import java.time.LocalDateTime;

/** ประวัติการตรวจ 1 รายการ (ฝังใน Promotion) — by = ชื่อร้านหรือชื่อแอดมิน, note = เหตุผล (null ได้) */
public record ReviewLog(ReviewAction action, String by, LocalDateTime at, String note) {}
