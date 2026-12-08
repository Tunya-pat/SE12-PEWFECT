import { DOCUMENT } from '@angular/common';
import { DestroyRef, inject, Injectable } from '@angular/core';

type Field = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;
type Issue = { field: Field; message: string };

@Injectable({ providedIn: 'root' })
export class FormValidation {
  private readonly document = inject(DOCUMENT);
  private readonly active = new WeakMap<HTMLFormElement, { alert: HTMLElement; fields: Field[] }>();

  constructor() {
    this.document.addEventListener('submit', this.onSubmit, true);
    this.document.addEventListener('input', this.onEdit);
    this.document.addEventListener('change', this.onEdit);
    this.document.addEventListener('drop', this.onEdit);
    inject(DestroyRef).onDestroy(() => {
      this.document.removeEventListener('submit', this.onSubmit, true);
      this.document.removeEventListener('input', this.onEdit);
      this.document.removeEventListener('change', this.onEdit);
      this.document.removeEventListener('drop', this.onEdit);
    });
  }

  private readonly onSubmit = (event: SubmitEvent): void => {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || !form.noValidate || event.submitter?.hasAttribute('formnovalidate')) return;
    const issues = this.findIssues(form);
    this.display(form, issues);
    if (!issues.length) return;

    event.preventDefault();
    event.stopImmediatePropagation();
    const first = issues[0].field;
    first.focus();
    if (this.document.activeElement !== first) this.active.get(form)?.alert.focus();
  };

  private readonly onEdit = (event: Event): void => {
    const target = event.target;
    const form = target instanceof Element ? target.closest('form') : null;
    if (!form || !this.active.has(form)) return;
    // Template bindings for conditional requirements update after the input handler.
    this.document.defaultView?.requestAnimationFrame(() => {
      if (form.isConnected && this.active.has(form)) this.display(form, this.findIssues(form));
    });
  };

  private findIssues(form: HTMLFormElement): Issue[] {
    const issues: Issue[] = [];
    for (const field of Array.from(form.elements)) {
      if (!(field instanceof HTMLInputElement || field instanceof HTMLSelectElement || field instanceof HTMLTextAreaElement) || !field.willValidate) continue;
      const message = this.fieldError(field);
      if (message) issues.push({ field, message });
    }
    return issues;
  }

  private fieldError(field: Field): string | null {
    const { validity } = field;
    const custom = field.getAttribute('data-pawfect-error');
    if (custom) return custom;
    const blank = field.required && (field instanceof HTMLTextAreaElement ||
      (field instanceof HTMLInputElement && ['text', 'search', 'tel'].includes(field.type))) && !field.value.trim();
    if (validity.valid && !blank) return null;

    const label = this.fieldLabel(field);
    if (validity.valueMissing || blank) {
      if (field instanceof HTMLSelectElement || (field instanceof HTMLInputElement && ['file', 'radio'].includes(field.type))) {
        return `กรุณาเลือก${label.replace(/^เลือก\s*/, '')}`;
      }
      if (field instanceof HTMLInputElement && field.type === 'checkbox') return `กรุณาติ๊กยืนยัน ${label}`;
      return `กรุณากรอก${label}`;
    }
    if (validity.typeMismatch && field instanceof HTMLInputElement) {
      return field.type === 'email' ? `กรุณากรอก${label}ให้ถูกต้อง เช่น name@example.com` : `กรุณากรอก${label}เป็นลิงก์ที่ถูกต้อง`;
    }
    if (validity.tooShort) return `${label}ต้องมีอย่างน้อย ${field.getAttribute('minlength')} ตัวอักษร`;
    if (validity.tooLong) return `${label}ต้องไม่เกิน ${field.getAttribute('maxlength')} ตัวอักษร`;
    if (validity.rangeUnderflow) return `${label}ต้องไม่น้อยกว่า ${field.getAttribute('min')}`;
    if (validity.rangeOverflow) return `${label}ต้องไม่เกิน ${field.getAttribute('max')}`;
    return `กรุณาตรวจสอบรูปแบบของ${label}`;
  }

  private fieldLabel(field: Field): string {
    const label = field.labels?.[0]?.cloneNode(true);
    if (label instanceof HTMLElement) label.querySelectorAll('input, select, textarea, button, svg, .hint').forEach(element => element.remove());
    const text = field.getAttribute('aria-label') || label?.textContent || field.getAttribute('placeholder') || 'ข้อมูลในช่องนี้';
    return text.replace(/\s+/g, ' ').replace(/\s*\*\s*$/, '').trim();
  }

  private display(form: HTMLFormElement, issues: Issue[]): void {
    const current = this.active.get(form);
    for (const field of current?.fields ?? []) {
      field.removeAttribute('data-pawfect-invalid');
      field.removeAttribute('aria-invalid');
    }
    if (!issues.length) {
      current?.alert.remove();
      this.active.delete(form);
      return;
    }

    const alert = current?.alert ?? this.document.createElement('div');
    if (!current) {
      alert.className = 'pawfect-form-alert';
      alert.setAttribute('role', 'alert');
      alert.tabIndex = -1;
      form.prepend(alert);
    }
    const list = this.document.createElement('ul');
    for (const message of new Set(issues.map(issue => issue.message))) {
      const item = this.document.createElement('li');
      item.textContent = message;
      list.append(item);
    }
    if (list.textContent !== alert.textContent) alert.replaceChildren(list);
    const fields = issues.map(({ field }) => {
      field.setAttribute('data-pawfect-invalid', '');
      field.setAttribute('aria-invalid', 'true');
      return field;
    });
    this.active.set(form, { alert, fields });
  }
}
