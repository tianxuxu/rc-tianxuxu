# API Notification Gateway (MVP)

一个内部服务，接收业务系统提交的外部 HTTP 通知请求，并尽可能可靠地投递到目标地址。

## 快速启动

### 前置条件

- JDK 17+
- Maven 3.8+

### 运行

```bash
mvn spring-boot:run
```

启动后：
- 服务端口：`http://localhost:8080`
- H2 控制台：`http://localhost:8080/h2-console`（JDBC URL: `jdbc:h2:mem:notification`）
- Mock 供应商服务：`http://localhost:9090`（自动启动）

### 预置供应商

启动时会自动创建以下 mock 供应商配置：

| supplierCode | 行为 | Mock 端点 |
|---|---|---|
| `ad_platform` | 始终成功 (200) | `/callback/success` |
| `crm_system` | 30% 失败率 | `/callback/flaky` |
| `inventory_service` | 始终成功 (200) | `/callback/success` |
| `failing_service` | 始终失败 (503) | `/callback/fail` |

## API 使用示例

### 提交通知

```bash
curl -X POST http://localhost:8080/api/v1/notifications \
  -H "Content-Type: application/json" \
  -d '{
    "taskId": "order-12345-notify",
    "supplierCode": "ad_platform",
    "body": "{\"event\":\"user_registered\",\"userId\":\"u_001\"}"
  }'
```

### 查询状态

```bash
curl http://localhost:8080/api/v1/notifications/order-12345-notify
```

### 批量提交

```bash
curl -X POST http://localhost:8080/api/v1/notifications/batch \
  -H "Content-Type: application/json" \
  -d '{
    "notifications": [
      {"taskId": "batch-001", "supplierCode": "ad_platform", "body": "{\"event\":\"a\"}"},
      {"taskId": "batch-002", "supplierCode": "crm_system", "body": "{\"event\":\"b\"}"}
    ]
  }'
```

### 查看统计

```bash
curl http://localhost:8080/api/v1/stats
```

### 重试死信任务

```bash
curl -X POST http://localhost:8080/api/v1/notifications/dead/retry
```

## 运行测试

```bash
mvn test
```

## 项目结构

```
src/main/java/com/rcTxx/notification/
├── NotificationGatewayApplication.java   # 启动类
├── controller/
│   ├── NotificationController.java       # 通知 API
│   ├── SupplierConfigController.java     # 供应商配置 API
│   ├── StatsController.java             # 统计 API
│   ├── GlobalExceptionHandler.java       # 全局异常处理
│   └── dto/                             # 请求/响应 DTO
├── model/
│   ├── NotificationTask.java            # 通知任务实体
│   ├── TaskStatus.java                  # 状态枚举
│   └── SupplierConfig.java             # 供应商配置实体
├── repository/                          # JPA 数据访问
├── service/
│   ├── NotificationService.java         # 核心业务逻辑
│   └── RetryStrategy.java              # 指数退避策略
├── client/
│   └── HttpDeliveryClient.java          # HTTP 投递客户端
├── worker/
│   └── NotificationWorker.java          # 轮询调度 Worker
└── config/
    └── MockSupplierServer.java          # Mock 外部供应商（开发用）
```

## 设计要点

- **投递语义**：At-least-once（至少一次）
- **任务队列**：MySQL/H2 表轮询（V1 不引入 MQ）
- **重试策略**：指数退避（10s → 20s → 40s → 80s → 160s），上限 1h
- **幂等**：taskId 唯一约束，重复提交返回已有任务
- **故障恢复**：EXECUTING 状态超过 5 分钟自动重置为 PENDING
