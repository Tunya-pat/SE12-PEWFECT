import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { AppComponent } from './app/app.component';
import { mockUserInterceptor } from './app/mock/mock-user';

bootstrapApplication(AppComponent, { providers: [provideHttpClient(withInterceptors([mockUserInterceptor]))] })
  .catch(error => console.error(error));
