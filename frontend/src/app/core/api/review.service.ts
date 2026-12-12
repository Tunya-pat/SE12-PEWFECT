import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  AdminReport, ReportCounts, ReportStatus, ReportTarget,
  BookingEvaluationState, BookingReviewState, EvaluationScores, PetEvaluation, PetDiaryGroup, PetProfileView, PetSummary,
  Review, ReviewPosted, ReviewReply, ShopRating
} from '../../models/review.model';

/** เรียก API ระบบรีวิวและประเมินผล (Review, Review_Reply, Pet_Evaluation) */
@Injectable({ providedIn: 'root' })
export class ReviewService {
  private readonly http = inject(HttpClient);

  reviewState(bookingId: string): Observable<BookingReviewState> {
    return this.http.get<BookingReviewState>(`/api/bookings/${bookingId}/review`);
  }

  /** PLACEHOLDER: ส่ง customerId เองจนกว่าจะมีระบบ login */
  /** ส่งแบบ multipart เพื่อแนบรูปประกอบได้ 0–3 รูป (ไม่บังคับ) */
  writeReview(bookingId: string, customerId: string, rating: number, comment: string, photos: File[] = []): Observable<ReviewPosted> {
    const form = new FormData();
    form.append('customerId', customerId);
    form.append('rating', String(rating));
    form.append('comment', comment);
    photos.forEach(photo => form.append('photos', photo, photo.name));
    return this.http.post<ReviewPosted>(`/api/bookings/${bookingId}/review`, form);
  }

  /** ลูกค้าแก้รีวิว (ภายใน 7 วัน): keepPhotos = รูปเดิมที่ยังเก็บไว้, photos = รูปใหม่ */
  editReview(bookingId: string, customerId: string, rating: number, comment: string,
             keepPhotos: string[], photos: File[]): Observable<ReviewPosted> {
    const form = new FormData();
    form.append('customerId', customerId);
    form.append('rating', String(rating));
    form.append('comment', comment);
    keepPhotos.forEach(url => form.append('keepPhotos', url));
    photos.forEach(photo => form.append('photos', photo, photo.name));
    return this.http.put<ReviewPosted>(`/api/bookings/${bookingId}/review`, form);
  }

  editReply(reviewId: string, staffId: string, message: string): Observable<ReviewReply> {
    return this.http.put<ReviewReply>(`/api/reviews/${reviewId}/reply`, { staffId, message });
  }

  shopReviews(shopId: string): Observable<Review[]> {
    return this.http.get<Review[]>(`/api/shops/${shopId}/reviews`);
  }

  shopRating(shopId: string): Observable<ShopRating> {
    return this.http.get<ShopRating>(`/api/shops/${shopId}/rating`);
  }

  reply(reviewId: string, staffId: string, message: string): Observable<ReviewReply> {
    return this.http.post<ReviewReply>(`/api/reviews/${reviewId}/reply`, { staffId, message });
  }

  evaluationState(bookingId: string): Observable<BookingEvaluationState> {
    return this.http.get<BookingEvaluationState>(`/api/bookings/${bookingId}/evaluation`);
  }

  evaluate(bookingId: string, staffId: string, scores: EvaluationScores, note: string): Observable<PetEvaluation> {
    return this.http.post<PetEvaluation>(`/api/bookings/${bookingId}/evaluation`, { staffId, ...scores, note });
  }

  petProfile(petId: string): Observable<PetProfileView> {
    return this.http.get<PetProfileView>(`/api/pets/${petId}/profile`);
  }

  /** ประวัติไดอารี่ของน้อง จัดกลุ่มตามการจอง (พนักงานส่ง shopId เพื่อเห็นเฉพาะร้านตัวเอง) */
  petDiary(petId: string, shopId?: string | null): Observable<PetDiaryGroup[]> {
    return this.http.get<PetDiaryGroup[]>(`/api/pets/${petId}/diary`, { params: shopId ? { shopId } : {} });
  }

  pets(ownerId: string): Observable<PetSummary[]> {
    return this.http.get<PetSummary[]>('/api/pets', { params: { ownerId } });
  }

  /** รายงานรีวิว (พนักงานร้าน) หรือผลประเมิน (เจ้าของสัตว์เลี้ยง) ให้ผู้ดูแลระบบตรวจสอบ */
  report(type: ReportTarget, targetId: string, reporterId: string, reason: string, detail: string): Observable<unknown> {
    const path = type === 'REVIEW' ? 'reviews' : 'evaluations';
    return this.http.post(`/api/${path}/${targetId}/reports`, { reporterId, reason, detail });
  }

  // ---- ผู้ดูแลระบบ (ใช้ session บัญชีผู้ดูแลจริง) ----

  adminReports(type: ReportTarget): Observable<AdminReport[]> {
    return this.http.get<AdminReport[]>('/api/admin/content-reports', { params: { type } });
  }

  adminReportCounts(): Observable<ReportCounts> {
    return this.http.get<ReportCounts>('/api/admin/content-reports/counts');
  }

  decide(reportId: string, decision: 'KEPT' | 'HIDDEN' | 'REMOVED', note: string): Observable<AdminReport> {
    return this.http.post<AdminReport>(`/api/admin/content-reports/${reportId}/decision`, { decision, note });
  }

  /** ยกเลิกการซ่อนชั่วคราว (เฉพาะรายงานที่ตัดสินว่า "ซ่อนชั่วคราว") */
  restore(reportId: string, note: string): Observable<AdminReport> {
    return this.http.post<AdminReport>(`/api/admin/content-reports/${reportId}/restore`, { note });
  }
}
