package com.example.project.domain.payment;

/** ผลจาก Slip Verification Service (ขั้นที่ 4) */
public enum VerificationStatus { PENDING, VERIFIED, INCONCLUSIVE, MISMATCH, ERROR }
