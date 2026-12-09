import { HttpErrorResponse } from '@angular/common/http';

/** รูปแบบ error จาก backend: { status, code, message, fieldErrors, timestamp } */
export interface ApiError {
  status: number;
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
}

/** ข้อความภาษาไทยที่อ่านเข้าใจได้จาก error ของ HttpClient */
export function apiErrorMessage(err: unknown, fallback = 'เกิดข้อผิดพลาด กรุณาลองใหม่อีกครั้ง'): string {
  if (!(err instanceof HttpErrorResponse)) return fallback;
  if (err.status === 0) return 'เชื่อมต่อเซิร์ฟเวอร์ไม่ได้ กรุณาตรวจสอบว่า backend เปิดอยู่';
  const body = err.error as Partial<ApiError> | null;
  const fields = body?.fieldErrors ? Object.values(body.fieldErrors) : [];
  if (fields.length) return fields.join(' • ');
  return body?.message || fallback;
}

export function apiErrorCode(err: unknown): string | undefined {
  return err instanceof HttpErrorResponse ? (err.error as Partial<ApiError> | null)?.code : undefined;
}

/** Instant จาก backend (UTC เช่น 2026-12-07T03:30:00Z) → เวลาท้องถิ่น YYYY-MM-DDTHH:mm:ss เพื่อเทียบ/ตัดวันที่ได้ตรง */
export function localIso(value: string | null | undefined): string | undefined {
  if (!value) return undefined;
  if (!/[zZ]|[+-]\d{2}:\d{2}$/.test(value)) return value;
  const d = new Date(value);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 19);
}

export function apiError(e: unknown, fallback: string): string {
  return apiErrorMessage(e, fallback);
}