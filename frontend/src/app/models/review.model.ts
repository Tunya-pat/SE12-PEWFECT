import type { DiaryUpdate } from './tracking.model';
// ชนิดข้อมูลของระบบรีวิวและประเมินผล (Review, Review_Reply, Pet_Evaluation) ตรงกับ JSON ที่ Backend ส่งมา

export type ContentVisibility = 'VISIBLE' | 'HIDDEN' | 'REMOVED';
export type ReportTarget = 'REVIEW' | 'EVALUATION';
export type ReportStatus = 'PENDING' | 'KEPT' | 'HIDDEN' | 'REMOVED' | 'RESTORED';

/** Review_Reply */
export interface ReviewReply {
  id: string;
  staffId: string;
  staffName: string;
  message: string;
  createdAt: string;
  editedAt: string | null;
}

/** Review (พร้อมชื่อผู้รีวิวและคำตอบของร้าน) */
export interface Review {
  id: string;
  bookingId: string;
  shopId: string;
  customerId: string;
  customerName: string;
  petName: string | null;
  rating: number;
  comment: string;
  /** รูปประกอบรีวิว 0–3 รูป */
  photoUrls: string[];
  /** null = ยังไม่เคยแก้ไข */
  editedAt: string | null;
  /** ลูกค้าแก้รีวิวได้ถึงเวลานี้ (7 วันหลังรีวิว) */
  editableUntil: string;
  createdAt: string;
  reply: ReviewReply | null;
  /** ผลตัดสินของผู้ดูแลระบบหลังถูกรายงาน */
  visibility: ContentVisibility;
  visibilityLabel: string;
  /** มีรายงานที่รอผู้ดูแลตรวจสอบอยู่ */
  reportPending: boolean;
}

export interface ShopRating {
  shopId: string;
  averageRating: number;
  reviewCount: number;
  updatedAt: string | null;
}

/** GET /api/bookings/{id}/review */
export interface BookingReviewState {
  bookingId: string;
  serviceCompleted: boolean;
  review: Review | null;
  shopRating: ShopRating;
}

export interface ReviewPosted {
  review: Review;
  shopRating: ShopRating;
}

/** Pet_Evaluation */
export interface PetEvaluation {
  id: string;
  bookingId: string;
  petId: string;
  shopId: string;
  shopName: string;
  staffId: string;
  staffName: string;
  behaviorScore: number;
  friendlinessScore: number;
  healthScore: number;
  averageScore: number;
  note: string;
  createdAt: string;
  /** ผลตัดสินของผู้ดูแลระบบหลังถูกรายงาน */
  visibility: ContentVisibility;
  visibilityLabel: string;
  /** มีรายงานที่รอผู้ดูแลตรวจสอบอยู่ */
  reportPending: boolean;
}

/** GET /api/bookings/{id}/evaluation */
export interface BookingEvaluationState {
  bookingId: string;
  petId: string | null;
  serviceCompleted: boolean;
  evaluation: PetEvaluation | null;
}

export interface EvaluationScores {
  behaviorScore: number;
  friendlinessScore: number;
  healthScore: number;
}

/** GET /api/pets/{petId}/profile */
export interface PetProfileView {
  petId: string;
  name: string;
  species: string | null;
  ownerId: string | null;
  ownerName: string;
  evaluationCount: number;
  averageBehavior: number | null;
  averageFriendliness: number | null;
  averageHealth: number | null;
  averageOverall: number | null;
  evaluations: PetEvaluation[];
}

/** GET /api/pets?ownerId= */
export interface PetSummary {
  petId: string;
  name: string;
  species: string | null;
  evaluationCount: number;
  averageOverall: number | null;
}

/** หัวข้อการประเมินสัตว์เลี้ยง (ลำดับเดียวกับที่แสดงในฟอร์มและหน้าโปรไฟล์) */
export const EVALUATION_CRITERIA: readonly { key: keyof EvaluationScores; label: string; hint: string }[] = [
  { key: 'behaviorScore', label: 'พฤติกรรม / การเชื่อฟัง', hint: 'นิ่ง ให้ความร่วมมือระหว่างอาบน้ำ ตัดขน หรือพักค้างคืน' },
  { key: 'friendlinessScore', label: 'ความเป็นมิตร', hint: 'เข้ากับพนักงานและสัตว์ตัวอื่นได้ดี' },
  { key: 'healthScore', label: 'สุขภาพ / ความสะอาด', hint: 'ผิวหนัง ขน หู เล็บ และความสมบูรณ์โดยรวม' }
];

/** รายงาน 1 รายการในหน้าผู้ดูแลระบบ (GET /api/admin/content-reports?type=) */
export interface AdminReport {
  id: string;
  targetType: ReportTarget;
  targetId: string;
  bookingId: string;
  shopId: string;
  shopName: string;
  petName: string | null;
  authorName: string;
  reporterName: string;
  reason: string;
  detail: string;
  status: ReportStatus;
  statusLabel: string;
  createdAt: string;
  decisionNote: string | null;
  decidedByName: string | null;
  decidedAt: string | null;
  rating: number | null;
  behaviorScore: number | null;
  friendlinessScore: number | null;
  healthScore: number | null;
  content: string | null;
  contentVisibility: ContentVisibility | null;
}

export interface ReportCounts {
  pendingReviews: number;
  pendingEvaluations: number;
}

/** เหตุผลให้เลือกตอนรายงาน ("อื่น ๆ" ต้องพิมพ์รายละเอียด — ตรงกับ ContentReportService.OTHER_REASON) */
export const OTHER_REASON = 'อื่น ๆ';
export const REPORT_REASONS: Record<ReportTarget, readonly string[]> = {
  REVIEW: ['ถ้อยคำหยาบคายหรือดูหมิ่น', 'พาดพิงข้อมูลส่วนตัวของพนักงาน', 'โฆษณาหรือสแปม', 'ข้อมูลเท็จ / ไม่ตรงกับการใช้บริการจริง', OTHER_REASON],
  EVALUATION: ['คะแนนไม่ตรงกับความจริง', 'ข้อความไม่เหมาะสม', 'ประเมินผิดตัว / ผิดการจอง', OTHER_REASON]
};

export const RATING_LABEL: Record<number, string> = {
  1: 'ต้องปรับปรุง',
  2: 'พอใช้',
  3: 'ปานกลาง',
  4: 'ดี',
  5: 'ดีมาก'
};

/** ไดอารี่ของน้อง 1 การจอง (หัวข้อที่กดเปิดดูได้ในหน้า Pet Profile) */
export interface PetDiaryGroup {
  bookingId: string;
  shopId: string;
  shopName: string;
  serviceLabel: string;
  serviceDate: string | null;
  entryCount: number;
  mediaCount: number;
  entries: DiaryUpdate[];
}
