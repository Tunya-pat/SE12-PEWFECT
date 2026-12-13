import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { DEMO } from './booking.service';

export type VaccineStatus = 'NONE' | 'OK' | 'DUE_SOON' | 'OVERDUE';
export type NoteType = 'CHRONIC_DISEASE' | 'ALLERGY' | 'BEHAVIOR';

export interface Pet { id: string; ownerId: string; name: string; species: string; breed?: string; sex?: string; birthDate?: string | null; weightKg?: number | null; coatType?: string; photoUrl?: string; }
export interface Vaccination { id: string; petId: string; vaccineName: string; givenAt: string; nextDueAt?: string | null; documentUrl?: string; note?: string; }
export interface PetNote { id: string; petId: string; noteType: NoteType; detail: string; createdAt: string; }
export interface PetDetail {
  pet: Pet; ageYears: number | null; ageMonths: number | null;
  vaccinations: { vaccination: Vaccination; status: VaccineStatus }[]; notes: PetNote[];
}

export const VACCINE_STATUS_UI: Record<VaccineStatus, { label: string; bg: string }> = {
  OK: { label: 'ปกติ', bg: '#CFE3C5' },
  DUE_SOON: { label: 'ใกล้ครบกำหนด', bg: '#F3D9A4' },
  OVERDUE: { label: 'เลยกำหนด', bg: '#F0C4BA' },
  NONE: { label: 'ไม่ระบุวันครบกำหนด', bg: '#E9DFCF' },
};
export const NOTE_TYPE_LABEL: Record<NoteType, string> = {
  CHRONIC_DISEASE: 'โรคประจำตัว', ALLERGY: 'อาการแพ้', BEHAVIOR: 'นิสัย/ข้อควรระวัง',
};

/** ดึงข้อความผิดพลาดจาก { error } ของ Backend */
export function errorText(e: any, fallback = 'ทำรายการไม่สำเร็จ'): string {
  return e?.error?.error ?? fallback;
}

@Injectable({ providedIn: 'root' })
export class PetApiService {
  private http = inject(HttpClient);
  // ชั่วคราว: ใช้ผู้ใช้จำลองเดียวกับระบบอื่น (DEMO.userId) รอระบบล็อกอินจริง
  private readonly ownerId = DEMO.userId;
  private get params() { return { ownerId: this.ownerId }; }

  list() { return this.http.get<Pet[]>('/api/pets', { params: this.params }); }
  create(pet: Partial<Pet>) { return this.http.post<Pet>('/api/pets', pet, { params: this.params }); }
  detail(id: string) { return this.http.get<PetDetail>(`/api/pets/${id}`, { params: this.params }); }
  remove(id: string) { return this.http.delete<void>(`/api/pets/${id}`, { params: this.params }); }
  addVaccination(id: string, v: Partial<Vaccination>) { return this.http.post<Vaccination>(`/api/pets/${id}/vaccinations`, v, { params: this.params }); }
  addNote(id: string, n: Partial<PetNote>) { return this.http.post<PetNote>(`/api/pets/${id}/notes`, n, { params: this.params }); }
}
