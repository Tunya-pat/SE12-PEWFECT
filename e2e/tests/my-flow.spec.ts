// Scenario: เจ้าของสัตว์เลี้ยง (demo-user) เพิ่มสุนัขตัวใหม่ 1 ตัวที่หน้า "สัตว์เลี้ยงของฉัน"
// ใช้ค่า: ชื่อสัตว์ = "E2E-" + เวลาปัจจุบัน (ไม่ซ้ำทุกรอบ), ชนิด = สุนัข, สายพันธุ์ = shiwawa,
//         เพศ = ผู้, วันเกิด = 2022-01-01, น้ำหนัก = 3.5 กก.
// ต้องเห็น: ข้อความ "เพิ่มสัตว์เลี้ยงแล้ว" และชื่อสัตว์ตัวใหม่ขึ้นในรายการด้านบนของหน้า
import { test, expect } from '@playwright/test';

test('owner adds a new pet and sees it in the list', async ({ page }) => {
  const name = 'E2E-' + Date.now();

  await page.goto('http://localhost:4200/my-pets');
  await page.getByRole('textbox', { name: 'ชื่อสัตว์' }).fill(name);
  await page.getByRole('textbox', { name: 'สายพันธุ์' }).fill('shiwawa');
  await page.getByLabel('เพศ').selectOption('ผู้');
  await page.getByRole('textbox', { name: 'วันเกิด' }).fill('2022-01-01');
  await page.getByRole('spinbutton', { name: 'น้ำหนัก (กก.)' }).fill('3.5');
  await page.getByRole('button', { name: 'เพิ่มสัตว์เลี้ยง' }).click();

  // RED: Expected substring: "เพิ่มสัตว์เลี้ยงแล้วจ้า"
    //Received string:    "เพิ่มสัตว์เลี้ยงแล้ว"
  await expect(page.getByRole('alert')).toContainText('เพิ่มสัตว์เลี้ยงแล้ว'); 
  await expect(page.getByText(name)).toBeVisible();
});