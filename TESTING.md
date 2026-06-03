# 测试说明文档

## 测试概览

| 测试类 | 类型 | 测试数 | 说明 |
|--------|------|--------|------|
| `RetryStrategyTest` | 单元测试 | 4 | 指数退避算法验证 |
| `NotificationServiceTest` | 单元测试 | 7 | 核心业务逻辑（含 Mock） |
| `NotificationControllerTest` | Controller 测试 | 5 | REST API 层验证 |
| `NotificationWorkerIntegrationTest` | 集成测试 | 3 | Worker 投递全流程 |
| `NotificationGatewayApplicationTest` | 冒烟测试 | 1 | Spring 上下文启动 |

**总计：20 个测试**

## 运行方式

```bash
# 全部测试
mvn test

# 仅单元测试（排除集成测试）
mvn test -Dtest="*Test" -DfailIfNoTests=false

# 仅集成测试
mvn test -Dtest="*IntegrationTest"

# 单个测试类
mvn test -Dtest="RetryStrategyTest"
```

## 测试详情

### 1. RetryStrategyTest（单元测试）

验证指数退避重试策略的正确性。

| 用例 | 验证点 |
|------|--------|
| `shouldRetry_withinLimit_returnsTrue` | 重试次数未达上限时允许重试 |
| `shouldRetry_atLimit_returnsFalse` | 重试次数达到或超过上限时拒绝重试 |
| `calculateNextExecuteTime_exponentialBackoff` | 退避间隔按 2^n 递增（10s, 20s, 40s, 80s） |
| `calculateNextExecuteTime_cappedAtMaxDelay` | 退避间隔不超过最大延迟（3600s） |

### 2. NotificationServiceTest（单元测试）

核心业务逻辑的单元测试，使用 Mockito 隔离依赖。

| 用例 | 验证点 |
|------|--------|
| `submitNotification_newTask_createsAndReturnsPending` | 正常创建任务，状态为 PENDING |
| `submitNotification_duplicateTaskId_returnsExisting` | 幂等处理：重复 taskId 返回已有任务，不重复创建 |
| `submitNotification_unknownSupplier_throwsException` | 未知供应商编码抛出异常 |
| `submitNotification_noTargetUrlAndNoBaseUrl_throwsException` | 未指定目标 URL 且供应商无默认 URL 时抛出异常 |
| `submitNotification_usesSupplierBaseUrl_whenNoTargetUrl` | 请求未指定 URL 时使用供应商默认 URL |
| `getTask_existing_returnsResponse` | 查询存在的任务返回正确状态 |
| `getTask_nonExisting_returnsEmpty` | 查询不存在的任务返回空 |

### 3. NotificationControllerTest（Controller 测试）

使用 `@WebMvcTest` + `MockMvc` 测试 REST API 层，不启动完整上下文。

| 用例 | 验证点 |
|------|--------|
| `submit_validRequest_returns201` | 正常请求返回 201 Created |
| `submit_missingTaskId_returns400` | 缺少 taskId 返回 400 |
| `submit_missingBody_returns400` | 缺少 body 返回 400 |
| `getStatus_existing_returns200` | 查询存在的任务返回 200 |
| `getStatus_notFound_returns404` | 查询不存在的任务返回 404 |

### 4. NotificationWorkerIntegrationTest（集成测试）

端到端测试 Worker 投递流程，使用内嵌 Mock 供应商服务器。

| 用例 | 验证点 |
|------|--------|
| `worker_deliversSuccessfully` | 投递成功：状态变为 SUCCESS，记录响应码 200 |
| `worker_retriesOnFailure_thenMarksDead` | 持续失败后标记为 DEAD，验证重试次数 |
| `worker_idempotent_duplicateTaskId` | 任务 ID 唯一性保证 |

**测试环境：**
- 使用 H2 内存数据库
- Mock 供应商运行在 `localhost:9091`
- Worker 轮询间隔缩短为 500ms（加速测试）
- 重试基础延迟缩短为 1s（加速测试）

## 测试覆盖的核心场景

```
┌─────────────────────────────────────────────────┐
│              测试金字塔                           │
├─────────────────────────────────────────────────┤
│                                                 │
│          ┌───────────────┐                      │
│          │  集成测试 (3)  │  ← 全流程验证        │
│          └───────┬───────┘                      │
│          ┌───────┴───────────────┐              │
│          │   Controller 测试 (5)  │  ← API 契约  │
│          └───────┬───────────────┘              │
│     ┌────────────┴────────────────────┐         │
│     │       单元测试 (11)              │  ← 逻辑 │
│     └─────────────────────────────────┘         │
└─────────────────────────────────────────────────┘
```

## 未覆盖 & 后续可补充

| 场景 | 原因 |
|------|------|
| 并发提交竞争 | 需要多线程测试框架，MVP 阶段暂不覆盖 |
| 数据库连接异常 | 使用 H2 内存库不易模拟 |
| HTTP 超时场景 | Mock 服务的 `/callback/slow` 端点已准备好，可手动验证 |
| 大批量压力测试 | 属于性能测试范畴，不在单元测试范围 |
