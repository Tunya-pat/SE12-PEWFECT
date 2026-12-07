import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** แสดงเมื่อเปิด URL ที่ไม่มีใน app.routes.ts */
@Component({ selector: 'app-not-found', standalone: true, imports: [RouterLink], templateUrl: './not-found.component.html' })
export class NotFoundComponent {}
