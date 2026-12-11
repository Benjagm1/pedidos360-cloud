import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  ApiResponse,
  AuditRecord,
  KafkaConsumerGroup,
  KafkaTopicDetail,
  KpiReport,
  Order,
  OrderCreatePayload,
  OrderStatus,
  Product,
  ProductCreatePayload,
  ProductUpdatePayload,
  RabbitBindingInfo,
  RabbitExchangeInfo,
  RabbitQueueInfo,
  TopProduct,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class Pedidos360ApiService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl.replace(/\/+$/, '');

  // ===========================================================================
  // Catálogo (/api/catalog/products)
  // ===========================================================================
  getProducts(onlyActive = false): Observable<ApiResponse<Product[]>> {
    const params = new HttpParams().set('onlyActive', String(onlyActive));
    return this.http.get<ApiResponse<Product[]>>(`${this.base}/api/catalog/products`, { params });
  }

  createProduct(payload: ProductCreatePayload): Observable<ApiResponse<Product>> {
    return this.http.post<ApiResponse<Product>>(`${this.base}/api/catalog/products`, payload);
  }

  updateProduct(id: number, payload: ProductUpdatePayload): Observable<ApiResponse<Product>> {
    return this.http.put<ApiResponse<Product>>(`${this.base}/api/catalog/products/${id}`, payload);
  }

  // ===========================================================================
  // Pedidos (/api/orders)
  // ===========================================================================
  getOrders(filters?: {
    status?: string;
    from?: string;
    to?: string;
  }): Observable<ApiResponse<Order[]>> {
    let params = new HttpParams();
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.from) params = params.set('from', filters.from);
    if (filters?.to) params = params.set('to', filters.to);
    return this.http.get<ApiResponse<Order[]>>(`${this.base}/api/orders`, { params });
  }

  getOrderById(id: number): Observable<ApiResponse<Order>> {
    return this.http.get<ApiResponse<Order>>(`${this.base}/api/orders/${id}`);
  }

  createOrder(payload: OrderCreatePayload): Observable<ApiResponse<Order>> {
    return this.http.post<ApiResponse<Order>>(`${this.base}/api/orders`, payload);
  }

  updateOrderStatus(
    id: number,
    status: OrderStatus,
    notes?: string
  ): Observable<ApiResponse<Order>> {
    return this.http.put<ApiResponse<Order>>(`${this.base}/api/orders/${id}/status`, {
      status,
      ...(notes ? { notes } : {}),
    });
  }

  // ===========================================================================
  // Reportes y KPIs (/api/report)
  // ===========================================================================
  getKpis(range = 'last24h'): Observable<ApiResponse<KpiReport>> {
    const params = new HttpParams().set('range', range);
    return this.http.get<ApiResponse<KpiReport>>(`${this.base}/api/report/kpis`, { params });
  }

  getTopProducts(range = 'last7d', limit = 10): Observable<ApiResponse<TopProduct[]>> {
    const params = new HttpParams().set('range', range).set('limit', String(limit));
    return this.http.get<ApiResponse<TopProduct[]>>(`${this.base}/api/report/top-products`, {
      params,
    });
  }

  // ===========================================================================
  // Auditoría Inmutable (/api/audit)
  // ===========================================================================
  getAuditRecords(filters?: {
    actorEmail?: string;
    orderId?: string;
    action?: string;
    from?: string;
    to?: string;
  }): Observable<ApiResponse<AuditRecord[]>> {
    let params = new HttpParams();
    if (filters?.actorEmail) params = params.set('actorEmail', filters.actorEmail);
    if (filters?.orderId) params = params.set('orderId', filters.orderId);
    if (filters?.action) params = params.set('action', filters.action);
    if (filters?.from) params = params.set('from', filters.from);
    if (filters?.to) params = params.set('to', filters.to);
    return this.http.get<ApiResponse<AuditRecord[]>>(`${this.base}/api/audit`, { params });
  }

  // ===========================================================================
  // RabbitMQ Admin (/api/admin/mq)
  // ===========================================================================
  getMqQueues(): Observable<ApiResponse<RabbitQueueInfo[]>> {
    return this.http.get<ApiResponse<RabbitQueueInfo[]>>(`${this.base}/api/admin/mq/queues`);
  }

  createMqQueue(payload: {
    queueName: string;
    createDlq: boolean;
    exchangeName?: string;
    routingKey?: string;
  }): Observable<ApiResponse<RabbitQueueInfo>> {
    return this.http.post<ApiResponse<RabbitQueueInfo>>(
      `${this.base}/api/admin/mq/queues`,
      payload
    );
  }

  deleteMqQueue(name: string, deleteDlq = false): Observable<ApiResponse<void>> {
    const params = new HttpParams().set('deleteDlq', String(deleteDlq));
    return this.http.delete<ApiResponse<void>>(
      `${this.base}/api/admin/mq/queues/${encodeURIComponent(name)}`,
      { params }
    );
  }

  getMqExchanges(): Observable<ApiResponse<RabbitExchangeInfo[]>> {
    return this.http.get<ApiResponse<RabbitExchangeInfo[]>>(`${this.base}/api/admin/mq/exchanges`);
  }

  createMqExchange(payload: {
    name: string;
    type: string;
    durable: boolean;
  }): Observable<ApiResponse<RabbitExchangeInfo>> {
    return this.http.post<ApiResponse<RabbitExchangeInfo>>(
      `${this.base}/api/admin/mq/exchanges`,
      payload
    );
  }

  deleteMqExchange(name: string): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(
      `${this.base}/api/admin/mq/exchanges/${encodeURIComponent(name)}`
    );
  }

  getMqBindings(): Observable<ApiResponse<RabbitBindingInfo[]>> {
    return this.http.get<ApiResponse<RabbitBindingInfo[]>>(`${this.base}/api/admin/mq/bindings`);
  }

  createMqBinding(payload: {
    exchangeName: string;
    queueName: string;
    routingKey: string;
  }): Observable<ApiResponse<void>> {
    return this.http.post<ApiResponse<void>>(`${this.base}/api/admin/mq/bindings`, payload);
  }

  deleteMqBinding(payload: {
    exchangeName: string;
    queueName: string;
    routingKey: string;
  }): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.base}/api/admin/mq/bindings`, {
      body: payload,
    });
  }

  // ===========================================================================
  // Apache Kafka Admin (/api/admin/kafka)
  // ===========================================================================
  getKafkaTopics(): Observable<ApiResponse<KafkaTopicDetail[]>> {
    return this.http.get<ApiResponse<KafkaTopicDetail[]>>(`${this.base}/api/admin/kafka/topics`);
  }

  createKafkaTopic(payload: {
    name: string;
    partitions: number;
    replicationFactor: number;
    retentionMs?: number;
    cleanupPolicy?: string;
  }): Observable<ApiResponse<KafkaTopicDetail>> {
    return this.http.post<ApiResponse<KafkaTopicDetail>>(
      `${this.base}/api/admin/kafka/topics`,
      payload
    );
  }

  updateKafkaTopicConfig(
    name: string,
    payload: { partitions?: number; retentionMs?: number; cleanupPolicy?: string }
  ): Observable<ApiResponse<KafkaTopicDetail>> {
    return this.http.put<ApiResponse<KafkaTopicDetail>>(
      `${this.base}/api/admin/kafka/topics/${encodeURIComponent(name)}/config`,
      payload
    );
  }

  deleteKafkaTopic(name: string): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(
      `${this.base}/api/admin/kafka/topics/${encodeURIComponent(name)}`
    );
  }

  getKafkaConsumerGroups(): Observable<ApiResponse<KafkaConsumerGroup[]>> {
    return this.http.get<ApiResponse<KafkaConsumerGroup[]>>(
      `${this.base}/api/admin/kafka/consumer-groups`
    );
  }
}
