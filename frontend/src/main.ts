import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, inject, provideZoneChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter, RouterOutlet, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';
import { routes } from './app/app.routes';
import { apiRequestHeader } from './app/core/api/api-http';
import { FormValidation } from './app/core/form-validation';
import { mockUserInterceptor } from './app/mock/mock-user';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: '<router-outlet />'
})
class PewfectApp {
  constructor() {
    inject(FormValidation);
  }
}

bootstrapApplication(PewfectApp, {
  providers: [
    provideZoneChangeDetection(),
    provideHttpClient(withInterceptors([apiRequestHeader, mockUserInterceptor])),
    provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({
      scrollPositionRestoration: 'enabled',
      anchorScrolling: 'enabled'
    }))
  ]
}).catch(error => console.error(error));
