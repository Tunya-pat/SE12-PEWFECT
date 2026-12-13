import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ReviewService } from '../../core/api/review.service';
import { ChatLiveService } from '../../core/api/chat-live.service';
import { CurrentUserService } from '../../core/current-user.service';
import { UiStateService } from '../../core/ui-state.service';
import { Review, ShopRating } from '../../models/review.model';
import { PlaceholderUser, apiErrorMessage } from '../../models/tracking.model';
import { ReviewCardComponent } from './review-card.component';
import { StarsComponent } from './stars.component';

/** หน้ารีวิวร้าน (พนักงาน): คะแนนเฉลี่ย + รีวิวทั้งหมดของร้าน และตอบกลับรีวิวที่ยังไม่ได้ตอบ */
@Component({
  selector: 'app-shop-reviews',
  standalone: true,
  imports: [ReviewCardComponent, StarsComponent],
  template: `
    <section class="content-page tracking-page page-width">
      <h1>รีวิวร้าน</h1>
      @if (error) { <p class="tracking-empty">{{ error }}</p> }
      @if (loading && !error) { <p class="tracking-empty">กำลังโหลด...</p> }
      @if (!loading && !error) {
        <div class="booking-head">
          <div>
            <span class="kicker">คะแนนเฉลี่ยของร้าน</span>
            <h2>
              @if (rating?.reviewCount) { <app-stars [value]="rating!.averageRating" [showNumber]="true" /> } @else { ยังไม่มีรีวิว }
            </h2>
            <p>{{ rating?.reviewCount ?? 0 }} รีวิว · รอตอบกลับ {{ waiting }} รายการ</p>
          </div>
        </div>
        <div class="tracking-card review-list">
          @for (r of reviews; track r.id) {
            <app-review-card [review]="r" [staffId]="user?.id ?? null" (replied)="onReplied(r, $event)" (reported)="ui.notify('ส่งรายงานรีวิวให้ผู้ดูแลระบบแล้ว')" (replyEdited)="ui.notify('แก้ไขคำตอบแล้ว')" />
          } @empty {
            <p class="tracking-empty">ยังไม่มีรีวิวสำหรับร้านนี้</p>
          }
        </div>
      }
    </section>
  `
})
export class ShopReviewsComponent implements OnInit {
  private readonly api = inject(ReviewService);
  private readonly current = inject(CurrentUserService);
  readonly ui = inject(UiStateService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly live = inject(ChatLiveService);
  reviews: Review[] = [];
  rating: ShopRating | null = null;
  loading = true;
  error = '';

  get user(): PlaceholderUser | null { return this.current.user(); }
  get waiting(): number { return this.reviews.filter(r => !r.reply).length; }

  ngOnInit(): void {
    this.current.ensureLoaded().then(() => {
      if (this.destroyRef.destroyed) return;
      const shopId = this.user?.shopId;
      if (!shopId) { this.loading = false; this.error = 'ยังไม่มีบัญชีพนักงานตัวอย่างที่ผูกกับร้าน'; return; }
      this.load(shopId);
      // ลูกค้าส่งรีวิวใหม่ → Backend แจ้งผ่าน SSE → รายการรีวิวและคะแนนเฉลี่ยอัปเดตเองไม่ต้องรีเฟรช
      this.live.connect(this.user!.id);
      this.live.bookingEvents.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.load(shopId, true));
    }, err => { this.loading = false; this.error = apiErrorMessage(err, 'เชื่อมต่อ Backend ไม่สำเร็จ — ตรวจว่าเปิด Spring Boot ที่พอร์ต 8080 แล้ว'); });
  }

  /** silent = อัปเดตเบื้องหลัง ไม่แสดง "กำลังโหลด" และไม่ล้างหน้าถ้าดึงไม่สำเร็จ */
  private load(shopId: string, silent = false): void {
    this.api.shopRating(shopId).subscribe({ next: rating => this.rating = rating, error: () => { if (!silent) this.rating = null; } });
    this.api.shopReviews(shopId).subscribe({
      next: list => { this.reviews = list; this.loading = false; },
      error: err => { if (silent) return; this.loading = false; this.error = apiErrorMessage(err); }
    });
  }

  onReplied(review: Review, reply: Review['reply']): void {
    this.reviews = this.reviews.map(r => r.id === review.id ? { ...r, reply } : r);
    this.ui.notify('ส่งคำตอบแล้ว ระบบแจ้งเตือนเจ้าของสัตว์เลี้ยงเรียบร้อย');
  }
}
