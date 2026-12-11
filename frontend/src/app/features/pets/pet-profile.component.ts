import { Component, DestroyRef, HostListener, Input, OnDestroy, OnInit, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ReviewService } from '../../core/api/review.service';
import { CurrentUserService } from '../../core/current-user.service';
import { EVALUATION_CRITERIA, PetDiaryGroup, PetProfileView, PetSummary } from '../../models/review.model';
import { DiaryUpdate, apiErrorMessage, isVideo } from '../../models/tracking.model';
import { MediaViewerComponent } from '../tracking/media-viewer/media-viewer.component';
import { UiStateService } from '../../core/ui-state.service';
import { ReportFormComponent } from '../review/report-form.component';
import { StarsComponent } from '../review/stars.component';

/**
 * หน้าโปรไฟล์สัตว์เลี้ยง + ผลประเมินจากร้าน (Pet_Evaluation)
 * ลูกค้า: /pets (รายการสัตว์เลี้ยงของฉัน) และ /pets/:petId — พนักงาน: /shop/pets/:petId (ดูอย่างเดียว)
 */
@Component({
  selector: 'app-pet-profile',
  standalone: true,
  imports: [DatePipe, RouterLink, ReportFormComponent, StarsComponent, MediaViewerComponent],
  templateUrl: './pet-profile.component.html'
})
export class PetProfileComponent implements OnInit, OnDestroy {
  private readonly api = inject(ReviewService);
  private readonly current = inject(CurrentUserService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly ui = inject(UiStateService);
  readonly criteria = EVALUATION_CRITERIA;
  readonly isVideo = isVideo;
  readonly isStaff = this.current.role === 'STAFF';
  readonly basePath = this.isStaff ? '/shop/pets' : '/pets';

  pets: PetSummary[] = [];
  profile: PetProfileView | null = null;
  /** ประวัติไดอารี่ (แยกหัวข้อตามการจอง ปิดไว้ก่อน กดเปิดดูเอง) */
  diary: PetDiaryGroup[] = [];
  diaryLoading = false;
  viewing: DiaryUpdate | null = null;
  /** ไดอารี่ของการจองที่เปิดอยู่ใน popup */
  openGroup: PetDiaryGroup | null = null;
  loading = true;
  error = '';
  private routePetId = '';
  private ready = false;

  /** รับ :petId จาก URL อัตโนมัติ (withComponentInputBinding) */
  @Input() set petId(value: string | undefined) {
    this.routePetId = value ?? '';
    if (this.ready) this.loadProfile();
  }

  ngOnDestroy(): void { document.body.style.overflow = ''; }

  ngOnInit(): void {
    if (this.isStaff) {
      this.ready = true;
      this.loading = false;
      this.loadProfile();
      return;
    }
    this.current.ensureLoaded().then(() => {
      if (this.destroyRef.destroyed) return;
      const user = this.current.user();
      if (!user) { this.loading = false; this.error = 'ยังไม่มีบัญชีลูกค้าตัวอย่าง'; return; }
      this.api.pets(user.id).subscribe({
        next: pets => {
          this.pets = pets;
          this.loading = false;
          this.ready = true;
          this.loadProfile();
        },
        error: err => { this.loading = false; this.error = apiErrorMessage(err); }
      });
    }, err => { this.loading = false; this.error = apiErrorMessage(err, 'เชื่อมต่อ Backend ไม่สำเร็จ — ตรวจว่าเปิด Spring Boot ที่พอร์ต 8080 แล้ว'); });
  }

  private loadProfile(): void {
    if (!this.routePetId) { this.profile = null; return; }
    this.error = '';
    this.api.petProfile(this.routePetId).subscribe({
      next: profile => this.profile = profile,
      error: err => { this.profile = null; this.error = apiErrorMessage(err); }
    });
    this.loadDiary(this.routePetId);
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
        next: groups => { if (petId === this.routePetId) { this.diary = groups; this.diaryLoading = false; } },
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
