import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Pet, PetApiService, errorText } from '../../core/api/pet.service';

@Component({
  selector: 'app-my-pets',
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="wrap">
      <h2>สัตว์เลี้ยงของฉัน</h2>

      @if (pets().length === 0) { <p class="muted">ยังไม่มีสัตว์เลี้ยง</p> }
      @for (p of pets(); track p.id) {
        <a class="card" [routerLink]="['/my-pets', p.id]">
          <b>{{ p.name }}</b>
          <span class="muted">{{ p.species }}@if (p.breed) { · {{ p.breed }} }</span>
        </a>
      }

      <h3>เพิ่มสัตว์เลี้ยง</h3>
      <label for="pet-name">ชื่อสัตว์</label>
      <input id="pet-name" [value]="name()" (input)="name.set($any($event.target).value)">

      <label for="pet-species">ชนิด</label>
      <select id="pet-species" (change)="species.set($any($event.target).value)">
        <option value="สุนัข">สุนัข</option>
        <option value="แมว">แมว</option>
        <option value="อื่นๆ">อื่นๆ</option>
      </select>

      <label for="pet-breed">สายพันธุ์</label>
      <input id="pet-breed" [value]="breed()" (input)="breed.set($any($event.target).value)">

      <label for="pet-sex">เพศ</label>
      <select id="pet-sex" (change)="sex.set($any($event.target).value)">
        <option value="">ไม่ระบุ</option>
        <option value="ผู้">ผู้</option>
        <option value="เมีย">เมีย</option>
      </select>

      <label for="pet-birth">วันเกิด</label>
      <input id="pet-birth" type="date" [max]="today" [value]="birthDate()" (input)="birthDate.set($any($event.target).value)">

      <label for="pet-weight">น้ำหนัก (กก.)</label>
      <input id="pet-weight" type="number" step="0.1" [value]="weight()" (input)="weight.set($any($event.target).value)">

      <button class="btn" (click)="add()">เพิ่มสัตว์เลี้ยง</button>
      @if (message(); as m) { <p class="msg" [class.err]="m.type === 'err'" role="alert">{{ m.text }}</p> }
    </section>
  `,
  styles: [`
    .wrap { max-width: 560px; margin: 0 auto; padding: 24px 16px; color: var(--bark, #453A30); }
    h3 { font-size: 16px; margin: 24px 0 8px; }
    label { display: block; margin: 12px 0 4px; font-size: 14px; }
    input, select { width: 100%; font: inherit; padding: 10px 12px; border: 1px solid #E9DFCF; border-radius: 12px; background: #fff; color: inherit; }
    .card { display: flex; justify-content: space-between; align-items: center; background: #fff; border: 1px solid #E9DFCF; border-radius: 20px; padding: 14px 16px; margin-bottom: 10px; color: inherit; text-decoration: none; box-shadow: 0 6px 18px rgba(69,58,48,.08); }
    .btn { width: 100%; margin-top: 18px; border: 0; border-radius: 999px; padding: 14px; font-weight: 600; font-size: 16px; font-family: inherit; background: var(--pumpkin, #D98345); color: var(--bark, #453A30); cursor: pointer; }
    .msg { margin-top: 12px; padding: 10px 14px; border-radius: 12px; background: #CFE3C5; }
    .msg.err { background: #F0C4BA; }
    .muted { color: #7A6B5C; }
  `],
})
export class MyPetsComponent {
  private api = inject(PetApiService);
  readonly today = new Date().toISOString().slice(0, 10);

  pets = signal<Pet[]>([]);
  name = signal('');
  species = signal('สุนัข');
  breed = signal('');
  sex = signal('');
  birthDate = signal('');
  weight = signal('');
  message = signal<{ type: 'ok' | 'err'; text: string } | null>(null);

  constructor() { this.load(); }

  load() {
    this.api.list().subscribe({
      next: (p) => this.pets.set(p),
      error: () => this.message.set({ type: 'err', text: 'โหลดรายการสัตว์เลี้ยงไม่สำเร็จ ตรวจว่า Backend เปิดอยู่' }),
    });
  }

  add() {
    this.message.set(null);
    const w = this.weight().trim();
    const weightKg = w === '' ? null : Number(w);
    if (weightKg !== null && Number.isNaN(weightKg)) {
      this.message.set({ type: 'err', text: 'น้ำหนักต้องเป็นตัวเลข' });
      return;
    }
    this.api.create({
      name: this.name().trim(), species: this.species(), breed: this.breed().trim(), sex: this.sex(),
      birthDate: this.birthDate() || null, weightKg,
    }).subscribe({
      next: () => {
        this.name.set(''); this.breed.set(''); this.birthDate.set(''); this.weight.set('');
        this.message.set({ type: 'ok', text: 'เพิ่มสัตว์เลี้ยงแล้ว' });
        this.load();
      },
      error: (e) => this.message.set({ type: 'err', text: errorText(e, 'เพิ่มสัตว์เลี้ยงไม่สำเร็จ') }),
    });
  }
}
