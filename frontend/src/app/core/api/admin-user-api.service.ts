import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Role } from './account-api.service';

export interface AdminUser {
  id: string;
  name: string;
  email: string;
  phone: string;
  role: Role;
  status: string | null;
  reason: string | null;
}

@Injectable({ providedIn: 'root' })
export class AdminUserApi {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/admin/users';

  users() { return this.http.get<AdminUser[]>(this.url); }
  changeStatus(id: string, status: 'ACTIVE' | 'SUSPENDED', reason: string) {
    return this.http.patch<AdminUser>(`${this.url}/${encodeURIComponent(id)}/status`, { status, reason });
  }
}
