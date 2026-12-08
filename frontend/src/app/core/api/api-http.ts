import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';

export const apiRequestHeader: HttpInterceptorFn = (request, next) => {
  if (request.url.startsWith('/api/') && !['GET', 'HEAD', 'OPTIONS'].includes(request.method)) {
    return next(request.clone({ setHeaders: { 'X-Pewfect-Request': '1' } }));
  }
  return next(request);
};

export function apiError(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (!error.status || [502, 504].includes(error.status)) return 'เชื่อมต่อ Backend ไม่ได้ กรุณาลองอีกครั้ง';
    if (typeof error.error?.detail === 'string') return error.error.detail;
  }
  return fallback;
}
