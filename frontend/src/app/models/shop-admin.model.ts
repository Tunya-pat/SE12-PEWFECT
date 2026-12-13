// ชนิดข้อมูลของ S9: ระบบจัดการร้านค้า + Dashboard รายได้ + ระบบสินค้าหน้าร้าน (ตรงกับ JSON ของ Backend แพ็กเกจ shop / product / dashboard)

export type ShopStatus = 'OPEN' | 'CLOSED';

export interface Shop {
  id?: string;
  name: string;
  description: string;
  address: string;
  phone: string;
  openingHours: string;
  category?: 'grooming' | 'boarding';
  maxQueue?: number;
  openTime?: string;
  endTime?: string;
  imageUrl?: string;
  status: ShopStatus;
  createdAt?: string;
}

/** ร้านสำหรับหน้า "ร้านค้าทั้งหมด" ของลูกค้า: ข้อมูลร้าน + สรุปบริการ ห้อง สินค้าที่เปิดขาย */
export interface ShopSummary {
  id: string;
  name: string;
  description: string | null;
  address: string;
  phone: string | null;
  openingHours: string | null;
  status: ShopStatus;
  imageUrl: string | null;
  serviceCount: number;
  roomTypeCount: number;
  productCount: number;
  minServicePrice: number | null;
  minRoomPrice: number | null;
}

/** บริการอาบน้ำ/ตัดขน (BookingItem.serviceId อ้างถึง id นี้) */
export interface ServiceOffering {
  id?: string;
  shopId?: string;
  name: string;
  description: string;
  price: number;
  durationMinutes: number;
  active: boolean;
}

/** ประเภทห้องฝากเลี้ยง (BookingItem.roomTypeId อ้างถึง id นี้) */
export interface RoomType {
  id?: string;
  shopId?: string;
  name: string;
  description: string;
  pricePerNight: number;
  roomCount: number;
  active: boolean;
}

export type ProductCategory = 'FOOD' | 'TOY' | 'ACCESSORY' | 'GROOMING' | 'HEALTH';
export type ProductPetType = 'DOG' | 'CAT' | 'OTHER';

export interface Product {
  id?: string;
  shopId: string;
  name: string;
  category: ProductCategory;
  petType: ProductPetType;
  price: number;
  stock: number;
  description: string;
  imageUrl?: string;
  active: boolean;
}

export type ProductOrderStatus = 'PLACED' | 'PAID' | 'CANCELLED';

export interface ProductOrderLine {
  productId: string;
  shopId: string;
  name: string;
  unitPrice: number;
  quantity: number;
}

export interface ProductOrder {
  id: string;
  userId?: string | null;
  customerName: string;
  phone?: string | null;
  items: ProductOrderLine[];
  total: number;
  status: ProductOrderStatus;
  createdAt: string;
  cancelledAt?: string | null;
}

/** รายได้ของวันหนึ่ง: ยอดรวม จำนวนรายการ และแยกตามประเภท */
export interface DailyPoint {
  date: string;
  amount: number;
  count: number;
  bySource: Record<string, number>;
}

/** รายการขายหนึ่งบรรทัดของวันที่เลือก */
export interface DaySale {
  txId: string;
  source: string;
  shopId: string;
  shopName: string;
  label: string;
  amount: number;
  at: string;
}

export interface DashboardSummary {
  totalRevenue: number;
  previousRevenue: number;
  transactionCount: number;
  shopCount: number;
  productCount: number;
  bySource: Record<string, number>;
  daily: DailyPoint[];
  topShops: { shopId: string; shopName: string; amount: number; count: number }[];
}

export const PRODUCT_CATEGORY_LABELS: Record<ProductCategory, string> = {
  FOOD: 'อาหารและขนม',
  TOY: 'ของเล่น',
  ACCESSORY: 'อุปกรณ์และของใช้',
  GROOMING: 'อาบน้ำและดูแลขน',
  HEALTH: 'สุขภาพและสุขอนามัย'
};

export const PRODUCT_CATEGORY_ICONS: Record<ProductCategory, string> = {
  FOOD: '🍖',
  TOY: '🎾',
  ACCESSORY: '🎀',
  GROOMING: '🛁',
  HEALTH: '💊'
};

export const PET_TYPE_LABELS: Record<ProductPetType, string> = {
  DOG: 'สุนัข',
  CAT: 'แมว',
  OTHER: 'สัตว์อื่น ๆ'
};

export const REVENUE_SOURCE_LABELS: Record<string, string> = {
  GROOMING: 'อาบน้ำตัดขน',
  BOARDING: 'รับฝากเลี้ยง',
  PRODUCT: 'ขายสินค้า'
};

export const ORDER_STATUS_LABELS: Record<ProductOrderStatus, string> = {
  PLACED: 'สั่งซื้อแล้ว',
  PAID: 'ชำระแล้ว',
  CANCELLED: 'ยกเลิก'
};
