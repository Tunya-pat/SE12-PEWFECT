import { Pipe, PipeTransform } from '@angular/core';

/** แสดงวันที่แบบไทย พ.ศ. เช่น "5 ธ.ค. 2569" หรือ "5 ธ.ค. 2569 • 13:30 น." */
@Pipe({ name: 'thDate', standalone: true })
export class ThDatePipe implements PipeTransform {
  transform(value: string | undefined | null, withTime = false): string {
    if (!value) return '-';
    // "YYYY-MM-DD" ล้วน ๆ จะถูกอ่านเป็นเวลา UTC จึงเติมเวลาให้เป็นเวลาท้องถิ่น
    const date = new Date(value.length === 10 ? `${value}T00:00` : value);
    if (isNaN(date.getTime())) return value;
    const day = date.toLocaleDateString('th-TH', { day: 'numeric', month: 'short', year: 'numeric' });
    if (!withTime) return day;
    const time = date.toLocaleTimeString('th-TH', { hour: '2-digit', minute: '2-digit', hour12: false });
    return `${day} • ${time} น.`;
  }
}
