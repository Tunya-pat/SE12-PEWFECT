import { Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.component.html',
  styleUrl: './login.component.css'
})
export class LoginComponent {
  readonly identifier = model('');
  readonly password = model('');
  readonly busy = input(false);

  readonly loginSubmitted = output<void>();
  readonly googleRequested = output<void>();
  readonly accountTypeRequested = output<void>();
  readonly passwordResetRequested = output<void>();
  readonly notify = output<string>();

  submitLogin(): void {
    if (!this.identifier() || !this.password()) {
      this.notify.emit('กรุณากรอกอีเมลและรหัสผ่านให้ครบ');
      return;
    }

    this.loginSubmitted.emit();
  }
}
