export type AppRole = 'Admin' | 'Operator' | 'Customer' | 'Auditor';

export type OrderStatus =
  | 'CREADO'
  | 'ACEPTADO'
  | 'EN_PREPARACION'
  | 'DESPACHADO'
  | 'ENTREGADO'
  | 'CANCELADO';

export interface ApiResponse<T> {
  ok: boolean;
  statusCode: number;
  message: string;
  data: T;
  count: number;
}

export interface UserProfile {
  sub: string;
  username: string;
  email: string;
  roles: AppRole[];
}

export interface Product {
  id: number;
  name: string;
  description?: string | null;
  price: number;
  stock: number;
  active: boolean;
}

export interface ProductCreatePayload {
  name: string;
  description?: string;
  price: number;
  stock: number;
  active: boolean;
}

export interface ProductUpdatePayload {
  name?: string;
  description?: string;
  price?: number;
  stock?: number;
  active?: boolean;
}

export interface OrderItem {
  id?: number;
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  subtotal?: number;
}

export interface Order {
  id: number;
  customerEmail: string;
  status: OrderStatus;
  items: OrderItem[];
  totalAmount: number;
  notes?: string | null;
  createdAt: string;
  acceptedAt?: string | null;
  deliveredAt?: string | null;
}

export interface OrderCreatePayload {
  customerEmail: string;
  items: Array<{
    productId: number;
    productName: string;
    quantity: number;
    unitPrice: number;
  }>;
  notes?: string;
}

export interface HourlySales {
  hour: string;
  ordersCount: number;
  totalSales: number;
}

export interface KpiReport {
  range: string;
  from?: string | null;
  to: string;
  totalSales: number;
  totalOrders: number;
  deliveredOrdersCount: number;
  averageLeadTimeMinutes: number;
  activeOrdersByStatus: Record<string, number>;
  ordersByStatus: Record<string, number>;
  salesByHour: HourlySales[];
}

export interface TopProduct {
  productId: number;
  productName: string;
  totalQuantitySold: number;
  totalRevenue: number;
  ordersCount: number;
}

export interface AuditRecord {
  id: number;
  eventId: string;
  sourceTopic: string;
  orderId?: number | null;
  actorEmail?: string | null;
  action: string;
  previousStatus?: string | null;
  newStatus?: string | null;
  sourceIp?: string | null;
  traceId?: string | null;
  correlationId?: string | null;
  details?: string | null;
  timestamp: string;
}

export interface RabbitQueueInfo {
  name: string;
  durable: boolean;
  messages: number;
  consumers: number;
  dlqName?: string | null;
  exchangeName?: string | null;
  routingKey?: string | null;
  arguments?: Record<string, unknown>;
}

export interface RabbitExchangeInfo {
  name: string;
  type: string;
  durable: boolean;
}

export interface RabbitBindingInfo {
  sourceExchange: string;
  destinationQueue: string;
  routingKey: string;
}

export interface KafkaPartitionInfo {
  partition: number;
  leader: number;
  replicas: number[];
  isr: number[];
}

export interface KafkaTopicDetail {
  name: string;
  partitionsCount: number;
  replicationFactor: number;
  internal: boolean;
  configs: Record<string, string>;
  partitions: KafkaPartitionInfo[];
}

export interface KafkaConsumerGroup {
  groupId: string;
  state: string;
  coordinator: string;
  membersCount: number;
  members: Array<{
    consumerId: string;
    clientId: string;
    host: string;
    assignedPartitions: string[];
  }>;
  offsets: Array<{
    topic: string;
    partition: number;
    currentOffset: number;
    logEndOffset: number;
    lag: number;
  }>;
}
