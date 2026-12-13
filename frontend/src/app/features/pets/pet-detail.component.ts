import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NOTE_TYPE_LABEL, NoteType, PetApiService, PetDetail, VACCINE_STATUS_UI, errorText } from '../../core/api/pet.service';
import { PetInsightsComponent } from './pet-insights.component';

@Component({
  selector: 'app-pet-detail',
  standalone: true,
  imports: [RouterLink, PetInsightsComponent],
  template: `
    <section class="wrap">
      @if (notFound()) {
        <p class="msg err" role="alert">ไม่พบสัตว์เลี้ยง</p>
        <a routerLink="/my-pets">กลับไปรายการสัตว์เลี้ยง</a>
      } @else if (detail(); as d) {
        <a class="back" routerLink="/my-pets">← สัตว์เลี้ยงของฉัน</a>
        <h2>{{ d.pet.name }}</h2>
        <p class="muted">{{ d.pet.species }}@if (d.pet.breed) { · {{ d.pet.breed }} }@if (d.pet.sex) { · {{ d.pet.sex }} }</p>
        @if (d.ageYears !== null) { <p>อายุ {{ d.ageYears }} ปี {{ d.ageMonths }} เดือน</p> }
        @if (d.pet.weightKg) { <p>น้ำหนัก {{ d.pet.weightKg }} กก.</p> }

        <app-pet-insights [petId]="id" />

        <h3>สมุดวัคซีน</h3>
        @if (d.vaccinations.length === 0) { <p class="muted">ยังไม่มีประวัติวัคซีน</p> }
        @for (v of d.vaccinations; track v.vaccination.id) {
          <article class="card">
            <header>
              <b>{{ v.vaccination.vaccineName }}</b>
              <span class="badge" [style.background]="ui[v.status].bg">{{ ui[v.status].label }}</span>
            </header>
            <p class="muted">ฉีดเมื่อ {{ v.vaccination.givenAt }}@if (v.vaccination.nextDueAt) { · ครบกำหนด {{ v.vaccination.nextDueAt }} }</p>
          </article>
        }

        <h4>เพิ่มวัคซีน</h4>
        <label for="v-name">ชื่อวัคซีน</label>
        <input id="v-name" [value]="vName()" (input)="vName.set($any($event.target).value)">
        <label for="v-given">วันที่ฉีด</label>
        <input id="v-given" type="date" [max]="today" [value]="vGiven()" (input)="vGiven.set($any($event.target).value)">
        <label for="v-due">วันครบกำหนดครั้งถัดไป</label>
        <input id="v-due" type="date" [value]="vDue()" (input)="vDue.set($any($event.target).value)">
        <button class="btn" (click)="addVaccination()">บันทึกวัคซีน</button>

        <h3>โรคประจำตัว อาการแพ้ และข้อควรระวัง</h3>
        @if (d.notes.length === 0) { <p class="muted">ยังไม่มีบันทึก</p> }
        @for (n of d.notes; track n.id) {
          <article class="card"><b>{{ noteLabel[n.noteType] }}</b><p>{{ n.detail }}</p></article>
        }
        <h4>เพิ่มบันทึก</h4>
        <label for="n-type">ประเภท</label>
        <select id="n-type" (change)="nType.set($any($event.target).value)">
          <option value="ALLERGY">อาการแพ้</option>
          <option value="CHRONIC_DISEASE">โรคประจำตัว</option>
          <option value="BEHAVIOR">นิสัย/ข้อควรระวัง</option>
        </select>
        <label for="n-detail">รายละเอียด</label>
        <input id="n-detail" [value]="nDetail()" (input)="nDetail.set($any($event.target).value)">
        <button class="btn" (click)="addNote()">เพิ่มบันทึก</button>

        <h3>ลบสัตว์เลี้ยง</h3>
        @if (!confirmDelete()) {
          <button class="danger" (click)="confirmDelete.set(true)">ลบสัตว์เลี้ยง</button>
        } @else {
          <p>ยืนยันลบ {{ d.pet.name }}? ประวัติการจองเก่ายังอยู่</p>
          <button class="danger" (click)="remove()">ยืนยันการลบ</button>
          <button class="ghost" (click)="confirmDelete.set(false)">ยกเลิก</button>
        }
      }
      @if (message(); as m) { <p class="msg" [class.err]="m.type === 'err'" role="alert">{{ m.text }}</p> }
    </section>
  `,
  styles: [`
    .wrap { max-width: 560px; margin: 0 auto; padding: 24px 16px; color: var(--bark, #453A30); }
    h3 { font-size: 16px; margin: 24px 0 8px; } h4 { font-size: 14px; margin: 16px 0 4px; }
    label { display: block; margin: 12px 0 4px; font-size: 14px; }
    input, select { width: 100%; font: inherit; padding: 10px 12px; border: 1px solid #E9DFCF; border-radius: 12px; background: #fff; color: inherit; }
    .card { background: #fff; border: 1px solid #E9DFCF; border-radius: 20px; padding: 14px 16px; margin-bottom: 10px; box-shadow: 0 6px 18px rgba(69,58,48,.08); }
    .card header { display: flex; justify-content: space-between; align-items: center; }
    .card p { margin: 6px 0 0; }
    .badge { border-radius: 999px; padding: 4px 12px; font-size: 13px; font-weight: 600; color: #2B2621; }
    .btn { width: 100%; margin-top: 14px; border: 0; border-radius: 999px; padding: 12px; font-weight: 600; font-size: 16px; font-family: inherit; background: var(--pumpkin, #D98345); color: var(--bark, #453A30); cursor: pointer; }
    .danger { border: 2px solid #B4452E; background: transparent; color: #B4452E; border-radius: 999px; padding: 8px 18px; font-weight: 600; font-family: inherit; cursor: pointer; }
    .ghost { border: 0; background: transparent; margin-left: 8px; font-family: inherit; cursor: pointer; color: inherit; }
    .msg { margin-top: 12px; padding: 10px 14px; border-radius: 12px; background: #CFE3C5; }
    .msg.err { background: #F0C4BA; }
    .muted { color: #7A6B5C; } .back { color: inherit; }
  `],
})
export class PetDetailComponent {
  private api = inject(PetApiService);
  private router = inject(Router);
  readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';
  readonly today = new Date().toISOString().slice(0, 10);
  readonly ui = VACCINE_STATUS_UI;
  readonly noteLabel = NOTE_TYPE_LABEL;

  detail = signal<PetDetail | null>(null);
  notFound = signal(false);
  message = signal<{ type: 'ok' | 'err'; text: string } | null>(null);
  confirmDelete = signal(false);
  vName = signal(''); vGiven = signal(''); vDue = signal('');
  nType = signal<NoteType>('ALLERGY'); nDetail = signal('');

  constructor() { this.load(); }

  load() {
    this.api.detail(this.id).subscribe({
      next: (d) => { this.detail.set(d); this.notFound.set(false); },
      error: (e) => {
        if (e.status === 404) this.notFound.set(true);
        else this.message.set({ type: 'err', text: 'โหลดข้อมูลไม่สำเร็จ ตรวจว่า Backend เปิดอยู่' });
      },
    });
  }

  addVaccination() {
    this.message.set(null);
    this.api.addVaccination(this.id, {
      vaccineName: this.vName().trim(), givenAt: this.vGiven(), nextDueAt: this.vDue() || null,
    }).subscribe({
      next: () => {
        this.vName.set(''); this.vGiven.set(''); this.vDue.set('');
        this.message.set({ type: 'ok', text: 'บันทึกวัคซีนแล้ว' });
        this.load();
      },
      error: (e) => this.message.set({ type: 'err', text: errorText(e, 'บันทึกวัคซีนไม่สำเร็จ') }),
    });
  }

  addNote() {
    this.message.set(null);
    this.api.addNote(this.id, { noteType: this.nType(), detail: this.nDetail().trim() }).subscribe({
      next: () => {
        this.nDetail.set('');
        this.message.set({ type: 'ok', text: 'เพิ่มบันทึกแล้ว' });
        this.load();
      },
      error: (e) => this.message.set({ type: 'err', text: errorText(e, 'เพิ่มบันทึกไม่สำเร็จ') }),
    });
  }

  remove() {
    this.api.remove(this.id).subscribe({
      next: () => void this.router.navigateByUrl('/my-pets'),
      error: (e) => this.message.set({ type: 'err', text: errorText(e, 'ลบไม่สำเร็จ') }),
    });
  }
}
