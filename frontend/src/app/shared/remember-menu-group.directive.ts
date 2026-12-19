import { Directive, ElementRef, inject, input, OnInit } from '@angular/core';

@Directive({
  selector: 'details[appRememberMenuGroup]',
  host: { '(toggle)': 'remember()' }
})
export class RememberMenuGroupDirective implements OnInit {
  readonly group = input.required<string>({ alias: 'appRememberMenuGroup' });
  private readonly details = inject<ElementRef<HTMLDetailsElement>>(ElementRef).nativeElement;

  ngOnInit(): void {
    try {
      this.details.open = sessionStorage.getItem(this.storageKey) === '1';
    } catch {
      // The native disclosure remains usable when storage is unavailable.
    }
  }

  remember(): void {
    try {
      if (this.details.open) sessionStorage.setItem(this.storageKey, '1');
      else sessionStorage.removeItem(this.storageKey);
    } catch {
      // The browser still handles opening and closing the group.
    }
  }

  private get storageKey(): string {
    return 'pewfect.sidebar.' + this.group();
  }
}
