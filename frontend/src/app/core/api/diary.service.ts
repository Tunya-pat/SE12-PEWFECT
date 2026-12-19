import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { DiaryUpdate } from '../../models/tracking.model';

/** เรียก API ไดอารี่อัปเดต (Diary_Update) */
@Injectable({ providedIn: 'root' })
export class DiaryService {
  private readonly http = inject(HttpClient);

  list(bookingId: string): Observable<DiaryUpdate[]> {
    return this.http.get<DiaryUpdate[]>(`/api/bookings/${bookingId}/diary`);
  }

  post(bookingId: string, caption: string, file: File | null): Observable<DiaryUpdate> {
    const form = new FormData();
    form.append('caption', caption);
    if (file) form.append('file', file);
    return this.http.post<DiaryUpdate>(`/api/bookings/${bookingId}/diary`, form);
  }

  /** PLACEHOLDER: ส่ง staffId เองจนกว่าจะมีระบบ login */
  editCaption(bookingId: string, diaryId: string, staffId: string, caption: string): Observable<DiaryUpdate> {
    return this.http.put<DiaryUpdate>(`/api/bookings/${bookingId}/diary/${diaryId}`, { staffId, caption });
  }

  delete(bookingId: string, diaryId: string, staffId: string): Observable<void> {
    return this.http.delete<void>(`/api/bookings/${bookingId}/diary/${diaryId}`, { params: { staffId } });
  }
}
