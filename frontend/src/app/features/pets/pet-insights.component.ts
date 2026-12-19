import { Component, HostListener, Input, OnDestroy, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ReviewService } from '../../core/api/review.service';
import { CurrentUserService } from '../../core/current-user.service';
import { EVALUATION_CRITERIA, PetDiaryGroup, PetProfileView } from '../../models/review.model';
import { DiaryUpdate, apiErrorMessage, isVideo } from '../../models/tracking.model';
import { MediaViewerComponent } from '../tracking/media-viewer/media-viewer.component';
import { UiStateService } from '../../core/ui-state.service';
import { ReportFormComponent } from '../review/report-form.component';
import { StarsComponent } from '../review/stars.component';

/**
 * สรุปผลประเมินจากร้าน (Pet_Evaluation) + ไดอารี่ย้อนหลัง ของสัตว์เลี้ยง 1 ตัว
 * ใช้ในหน้าสัตว์เลี้ยงของลูกค้า (/my-pets/:id) และหน้าพนักงาน (/shop/pets/:petId — ดูอย่างเดียว)
 */
@Component({
  selector: 'app-pet-insights',
  standalone: true,
  imports: [DatePipe, ReportFormComponent, StarsComponent, MediaViewerComponent],
  templateUrl: './pet-insights.component.html'
})
export class PetInsightsComponent implements OnDestroy {
  private readonly api = inject(ReviewService);
  private readonly current = inject(CurrentUserService);
  private readonly ui = inject(UiStateService);
  readonly criteria = EVALUATION_CRITERIA;
  readonly isVideo = isVideo;
  readonly isStaff = this.current.role === 'STAFF';

  profile: PetProfileView | null = null;
  /** ประวัติไดอารี่ (แยกหัวข้อตามการจอง ปิดไว้ก่อน กดเปิดดูเอง) */
  diary: PetDiaryGroup[] = [];
  diaryLoading = false;
  viewing: DiaryUpdate | null = null;
  /** ไดอารี่ของการจองที่เปิดอยู่ใน popup */
  openGroup: PetDiaryGroup | null = null;
  loading = false;
  error = '';
  private currentPetId = '';

  @Input({ required: true }) set petId(value: string) {
    this.currentPetId = value;
    this.loadProfile();
  }

  ngOnDestroy(): void { document.body.style.overflow = ''; }

  private loadProfile(): void {
    const petId = this.currentPetId;
    this.profile = null;
    this.error = '';
    this.loading = true;
    this.api.petProfile(petId).subscribe({
      next: profile => { if (petId === this.currentPetId) { this.profile = profile; this.loading = false; } },
      error: err => { if (petId === this.currentPetId) { this.error = apiErrorMessage(err); this.loading = false; } }
    });
    this.loadDiary(petId);
  }

  openDiary(group: PetDiaryGroup): void {
    this.openGroup = group;
    document.body.style.overflow = 'hidden'; // ล็อกหน้าเว็บด้านหลังไม่ให้เลื่อนตาม
  }

  closeDiary(): void {
    this.openGroup = null;
    document.body.style.overflow = '';
  }

  /** กด Esc: ปิดรูปขนาดใหญ่ก่อน ถ้าไม่มีค่อยปิด popup ไดอารี่ */
  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.viewing) this.viewing = null;
    else if (this.openGroup) this.closeDiary();
  }

  /** พนักงานเห็นเฉพาะไดอารี่ที่ร้านตัวเองโพสต์ ส่วนเจ้าของเห็นทุกร้าน */
  private loadDiary(petId: string): void {
    this.diary = [];
    if (this.openGroup) this.closeDiary();
    this.diaryLoading = true;
    this.current.ensureLoaded().then(() => {
      const shopId = this.isStaff ? this.current.user()?.shopId ?? null : null;
      this.api.petDiary(petId, shopId).subscribe({
        next: groups => { if (petId === this.currentPetId) { this.diary = groups; this.diaryLoading = false; } },
        error: () => { this.diaryLoading = false; }
      });
    }, () => { this.diaryLoading = false; });
  }

  /** เจ้าของสัตว์เลี้ยงรายงานผลประเมินได้ (พนักงานดูอย่างเดียว) */
  get reporterId(): string | null {
    const user = this.current.user();
    return !this.isStaff && user && this.profile && user.id === this.profile.ownerId ? user.id : null;
  }

  onReported(evaluationId: string): void {
    if (this.profile) {
      this.profile = { ...this.profile, evaluations: this.profile.evaluations.map(e => e.id === evaluationId ? { ...e, reportPending: true } : e) };
    }
    this.ui.notify('ส่งรายงานผลประเมินให้ผู้ดูแลระบบแล้ว ระบบจะแจ้งผลการพิจารณาให้ทราบ');
  }

  averageOf(key: string): number | null {
    if (!this.profile) return null;
    const map: Record<string, number | null> = {
      behaviorScore: this.profile.averageBehavior,
      friendlinessScore: this.profile.averageFriendliness,
      healthScore: this.profile.averageHealth
    };
    return map[key] ?? null;
  }

  speciesIcon(species: string | null): string {
    return species === 'แมว' ? '🐱' : species === 'สุนัข' ? '🐶' : '🐾';
  }
}
