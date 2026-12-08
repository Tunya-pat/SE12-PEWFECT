import { SignupRole } from '../../core/api/account-api.service';

export const signupOptions: { role: SignupRole; badge: string; title: string; icon: string; summary: string; features: string[]; action: string }[] = [
    {
      role: 'customer', badge: 'เจ้าของสัตว์เลี้ยง', title: 'ลูกค้า (เจ้าของสัตว์เลี้ยง)',
      icon: 'assets/auth/customer.svg', summary: 'จองบริการ ดูแลโปรไฟล์ และติดตามไดอารีลูกรัก',
      features: [
        'ค้นหาร้านอาบน้ำ-ตัดขน ฝากเลี้ยง และจองคิวออนไลน์',
        'ติดตามสถานะและไดอารีภาพถ่ายสัตว์เลี้ยงแบบเรียลไทม์',
        'จัดการโปรไฟล์สัตว์เลี้ยง สะสมแต้ม และรับโปรโมชั่น'
      ],
      action: 'สมัครสมาชิกใหม่ (ลูกค้า)'
    },
    {
      role: 'shop', badge: 'พาร์ทเนอร์ร้านค้า', title: 'ร้านค้า (เจ้าของร้าน / ผู้ให้บริการ)',
      icon: 'assets/auth/store.svg', summary: 'จัดการคิว ยืนยันร้านค้า และติดตามรายได้ร้าน',
      features: [
        'จัดการตารางคิว คำขอจอง และตรวจข้อมูลสัตว์เลี้ยงก่อนบริการ',
        'โพสต์ไดอารีอัปเดตสถานะและสนทนากับเจ้าของสัตว์เลี้ยง',
        'ยื่นเอกสารยืนยันร้านค้า จัดการสินค้า และติดตามรอบโอนรายได้'
      ],
      action: 'สมัครเปิดร้านค้าใหม่'
    }
  ];
