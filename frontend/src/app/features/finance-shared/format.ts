import { Period } from './finance.store';

const d = (date: string) => new Date(date.length === 10 ? date + 'T00:00' : date);

/** "3 ธ.ค." */
export function thDayMonth(date: string): string {
  return d(date).toLocaleDateString('th-TH', { day: 'numeric', month: 'short' });
}

/** "ธ.ค." */
export function thMonth(date: string): string {
  return d(date).toLocaleDateString('th-TH', { month: 'short' });
}

/** "1 – 7 ธ.ค. 2569" หรือ "24 พ.ย. – 1 ธ.ค. 2569" */
export function periodLabel(p: Period): string {
  const s = d(p.start), e = d(p.end);
  const year = e.toLocaleDateString('th-TH', { year: 'numeric' }).replace(/\D/g, '');
  const left = s.getMonth() === e.getMonth() ? String(s.getDate()) : thDayMonth(p.start);
  return `${left} – ${thDayMonth(p.end)} ${year}`;
}
