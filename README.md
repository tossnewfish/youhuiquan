# Java 优惠券秒杀平台 v1

基于 `Java 17 + Spring Boot + MySQL + Redis + RabbitMQ` 的优惠券秒杀后端，支持完整链路：

- 用户注册/登录（JWT）
- 活动创建/发布/关闭（管理员）
- 活动浏览
- 秒杀抢购（Redis Lua 原子扣减 + 一人一单）
- 异步创建订单
- 支付模拟
- 订单超时（5 分钟）自动取消
- 库存回补（Redis + MySQL）
- Outbox 消息失败重试

## 1. 快速启动

### 1.1 一键启动（推荐）

```bash
docker compose up --build
```

启动后：

- 应用: `http://localhost:8080`
- Swagger: `http://localhost:8080/swagger-ui.html`
- RabbitMQ 管理台: `http://localhost:15672` (`guest/guest`)

### 1.2 本地启动

先准备：MySQL / Redis / RabbitMQ。

```bash
mvn spring-boot:run
```

## 2. 默认账号

系统启动时自动初始化管理员：

- username: `admin`
- password: `admin123`

## 3. 主要 API

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/activities`
- `GET /api/activities/{id}`
- `POST /api/seckill/{activityId}/attempt`
- `GET /api/orders/{orderNo}`
- `POST /api/orders/{orderNo}/pay`
- `POST /api/admin/activities`
- `POST /api/admin/activities/{id}/publish`
- `POST /api/admin/activities/{id}/close`

## 4. 流程说明

1. 管理员创建活动并发布。
2. 发布时库存预热到 Redis。
3. 用户秒杀请求通过 Lua 保证原子扣减与一人一单。
4. 秒杀成功写入 `order.create` 事件（Outbox + RabbitMQ）。
5. 消费者创建 `UNPAID` 订单，并发送 5 分钟超时检查消息。
6. 用户支付成功后订单转 `PAID`。
7. 到期仍未支付则转 `CANCELED` 并回补库存。

## 5. 自动化验证

### 5.1 集成测试

```bash
mvn test
```

### 5.2 冒烟脚本

```powershell
./scripts/smoke.ps1
```

### 5.3 1000 并发压测（k6）

```bash
k6 run -e BASE_URL=http://localhost:8080 -e ACTIVITY_ID=1 -e TOKEN=<your_jwt> scripts/loadtest.js
```

> 压测前请先准备活动与用户 Token。

## 6. 关键设计

- Redis Lua 保证秒杀库存与用户限购校验原子执行。
- MySQL 唯一约束：`(user_id, activity_id)` + `order_no`。
- Outbox 持久化消息，失败重试避免事件丢失。
- 订单、支付、超时取消都按 `orderNo` 幂等处理。
