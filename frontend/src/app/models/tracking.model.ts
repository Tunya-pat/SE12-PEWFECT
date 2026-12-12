// ชนิดข้อมูลของระบบไดอารี่อัปเดตและติดตามสถานะฝากเลี้ยง (ตรงกับ JSON ที่ Backend ส่งมา)

export type ServiceStatus = 'WAITING' | 'BATHING' | 'GROOMING' | 'BOARDING' | 'COMPLETED';
export type ChatRoomStatus = 'ACTIVE' | 'GRACE_PERIOD' | 'CLOSED';
export type SenderType = 'STAFF' | 'CUSTOMER' | 'SYSTEM';
export type MessageType = 'TEXT' | 'IMAGE' | 'VIDEO' | 'STATUS_UPDATE';

/** PLACEHOLDER — ผู้ใช้ตัวอย่าง ใช้แทนระบบ login ของทีมสมาชิกไปก่อน */
export interface PlaceholderUser {
  id: string;
  name: string;
  role: 'CUSTOMER' | 'STAFF';
  shopId: string | null;
}

export interface StatusStep {
  status: ServiceStatus;
  label: string;
}

export interface BookingSummary {
  bookingId: string;
  serviceType: 'GROOMING' | 'BOARDING' | null;
  /** ชื่อบริการที่จองจริง เช่น "อาบน้ำ", "อาบน้ำ + ตัดขน", "ฝากเลี้ยง" */
  serviceLabel: string;
  /** สถานะใบจองของระบบจอง เช่น PENDING, CONFIRMED, CANCELLED, REJECTED */
  bookingStatus: string | null;
  petName: string;
  petSpecies: string | null;
  customerId: string;
  customerName: string;
  shopId: string;
  shopName: string;
  bookedFor: string | null;
  currentStatus: ServiceStatus | null;
  currentStatusLabel: string;
  statusUpdatedAt: string | null;
  nextStatus: ServiceStatus | null;
  nextStatusLabel: string | null;
  steps: StatusStep[];
}

/** Service_Status_Log */
export interface ServiceStatusLog {
  id: string;
  bookingId: string;
  statusName: ServiceStatus;
  statusLabel: string;
  updatedAt: string;
}

/** Diary_Update */
export interface DiaryUpdate {
  id: string;
  bookingId: string;
  mediaUrl: string | null;
  caption: string;
  createdAt: string;
  /** null = ยังไม่เคยแก้ไข */
  editedAt: string | null;
}

/** Chat_Room */
export interface ChatRoom {
  id: string;
  bookingId: string;
  status: ChatRoomStatus;
  createdAt: string;
  chatExpiresAt: string | null;
}

/** Chat_Message */
export interface ChatMessage {
  id: string;
  roomId: string;
  senderId: string | null;
  senderType: SenderType;
  messageType: MessageType;
  content: string;
  mediaUrl: string | null;
  isRead: boolean;
  createdAt: string;
}

/** 1 แถวในกล่องแชทรวม (GET /api/chat-rooms?userId=) */
export interface ChatInboxItem {
  roomId: string;
  bookingId: string;
  status: ChatRoomStatus;
  chatExpiresAt: string | null;
  title: string;
  subtitle: string;
  lastMessage: string | null;
  lastSenderType: SenderType | null;
  lastFromMe: boolean;
  lastMessageAt: string | null;
  unreadCount: number;
}

export const SERVICE_TYPE_LABEL: Record<string, string> = {
  GROOMING: 'อาบน้ำ ตัดขน',
  BOARDING: 'รับฝากเลี้ยง'
};

/** อ่านข้อความ error ภาษาไทยที่ Backend ส่งมาใน { message } */
export function apiErrorMessage(error: unknown, fallback = 'เชื่อมต่อเซิร์ฟเวอร์ไม่สำเร็จ'): string {
  const body = (error as { error?: { message?: string } } | null)?.error;
  return body?.message ?? fallback;
}

export function isVideo(url: string | null): boolean {
  return !!url && url.toLowerCase().endsWith('.mp4');
}
