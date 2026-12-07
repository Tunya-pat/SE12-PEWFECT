import { Component, EventEmitter, HostListener, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { isVideo } from '../../../models/tracking.model';

/** เปิดดูรูป/วิดีโอขนาดใหญ่ทับหน้าเว็บ ปิดได้ด้วยปุ่ม ×, คลิกพื้นหลัง หรือกด Esc */
@Component({ selector: 'app-media-viewer', standalone: true, imports: [CommonModule], templateUrl: './media-viewer.component.html' })
export class MediaViewerComponent {
  @Input({ required: true }) url!: string;
  @Input() caption = '';
  @Output() close = new EventEmitter<void>();
  readonly isVideo = isVideo;

  @HostListener('document:keydown.escape')
  onEscape(): void { this.close.emit(); }
}
