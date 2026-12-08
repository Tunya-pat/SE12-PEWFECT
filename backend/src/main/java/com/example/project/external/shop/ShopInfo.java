package com.example.project.external.shop;

/** ข้อมูลร้านที่ S5 ต้องใช้ตอนโอนเงิน — มาจากระบบ Shop (S9) ของเพื่อน (ต้องขอให้เพิ่มข้อมูลบัญชีธนาคาร) */
public record ShopInfo(String shopId, String name, String bankName, String accountNo, String accountName) {
    /** เลขบัญชีแบบปิดบางหลัก สำหรับแสดงให้คนที่ไม่ใช่ admin เห็น */
    public String accountMasked() {
        String digits = accountNo == null ? "" : accountNo.replaceAll("[^0-9]", "");
        return digits.length() < 4 ? "••••" : "•••• " + digits.substring(digits.length() - 4);
    }
}
