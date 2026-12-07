package com.example.project.domain.payout;

/** PREPARED = เตรียมยอดแล้วรอโอน, PAID = โอนแล้ว, FAILED = โอนไม่สำเร็จ (บันทึกการโอนใหม่ได้) */
public enum PayoutStatus { PREPARED, PAID, FAILED }
