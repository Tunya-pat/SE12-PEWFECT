import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, output } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { Role } from '../../core/api/account-api.service';
import { AdminUser, AdminUserApi } from '../../core/api/admin-user-api.service';
import { apiError } from '../../core/api/api-http';

@Component({
  selector: 'app-admin-users', standalone: true, imports: [CommonModule, FormsModule],
  templateUrl: './admin-users.component.html', styleUrl: './admin-pages.component.css'
})
export class AdminUsersComponent {
  private readonly api = inject(AdminUserApi);
  private readonly destroyRef = inject(DestroyRef);
  readonly notify = output<string>();
  readonly labels: Record<Role, string> = { customer: 'ลูกค้า', shop: 'เจ้าของร้านค้า', admin: 'ผู้ดูแลระบบ', staff: 'เจ้าหน้าที่สนับสนุน' };
  readonly statusLabels: Record<string, string> = { ACTIVE: 'ปกติ', SUSPENDED: 'ถูกระงับ', PENDING: 'รอยืนยัน' };
  accounts: AdminUser[] = [];
  selected?: AdminUser;
  query = '';
  role = '';
  status = '';
  reason = '';
  busy = false;
  loading = false;
  loadError = '';

  constructor() { this.load(); }

  get filtered() {
    const query = this.query.trim().toLowerCase();
    return this.accounts.filter(account => (!this.role || account.role === this.role) &&
      (!this.status || account.status?.toUpperCase() === this.status) &&
      `${account.id} ${account.name} ${account.email} ${account.phone ?? ''}`.toLowerCase().includes(query));
  }

  get canChangeStatus() {
    const account = this.selected;
    return !!account && account.role !== 'admin' && ['ACTIVE', 'SUSPENDED'].includes(account.status?.toUpperCase() ?? '');
  }

  load(): void {
    this.loadError = '';
    this.loading = true;
    this.api.users().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loading = false)).subscribe({
      next: users => {
        this.accounts = users;
        if (this.selected) this.selected = users.find(account => account.id === this.selected?.id);
      },
      error: error => this.loadError = apiError(error, 'โหลดบัญชีผู้ใช้ไม่สำเร็จ')
    });
  }

  select(account: AdminUser): void {
    this.selected = account;
    this.reason = '';
  }

  changeStatus(): void {
    const account = this.selected;
    if (!account || !this.canChangeStatus || this.busy || !this.reason.trim()) return;
    const status = account.status?.toUpperCase() === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    this.busy = true;
    this.api.changeStatus(account.id, status, this.reason.trim())
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy = false)).subscribe({
        next: updated => {
          this.accounts = this.accounts.map(item => item.id === updated.id ? updated : item);
          if (this.selected?.id === updated.id) this.select(updated);
          this.notify.emit('บันทึกสถานะบัญชีแล้ว');
        },
        error: error => this.notify.emit(apiError(error, 'เปลี่ยนสถานะบัญชีไม่สำเร็จ'))
      });
  }
}
