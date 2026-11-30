# 接口约定

## 1. 通用约定

- Base URL：`/api/v1`
- 鉴权：`Authorization: Bearer <jwt>`
- 金额单位：分
- 时间：接口返回 ISO-8601；数据库按运行环境的 UTC 时区写入。
- 请求追踪：错误响应包含 `requestId`。
- 错误响应：

```json
{
  "code": "SEAT_ALREADY_HELD",
  "message": "所选座位已被占用",
  "requestId": "4a2f..."
}
```

## 2. 身份

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/register` | 匿名 | 注册 |
| POST | `/auth/login` | 匿名 | 登录并返回 JWT |
| POST | `/auth/demo-login` | 匿名，默认关闭 | 本地演示一键登录 |
| GET | `/me` | 登录 | 当前用户 |

登录请求：

```json
{
  "phone": "13800000001",
  "password": "你的本地密码"
}
```

`/auth/demo-login` 只在 `DEMO_LOGIN_ENABLED=true` 时开放，并要求请求中的密码等于本机 `DEMO_LOGIN_CREDENTIAL`。它不参与生产登录，也不会在前端源码中保存密码。

## 3. 影片、影院、场次

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/movies?status=SHOWING` | 匿名 | 热映/即将上映/已下映 |
| GET | `/movies/{id}` | 匿名 | 影片详情 |
| GET | `/cinemas?cityCode=&lat=&lng=` | 匿名 | 影院列表与距离 |
| GET | `/cinemas/{id}` | 匿名 | 影院详情与影厅 |
| GET | `/screenings?movieId=&cinemaId=&date=` | 匿名 | 场次查询 |
| GET | `/screenings/{id}` | 匿名 | 场次详情 |
| GET | `/screenings/{id}/seats` | 匿名 | 座位图快照 |

`date` 使用 `YYYY-MM-DD`。当天只返回尚未开场的 `ON_SALE` 场次。

## 4. 锁座

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/screenings/{id}/seat-holds` | 登录 | 原子占用多个座位 |
| DELETE | `/seat-holds/{token}` | 登录 | 主动释放自己的占座 |

占座请求：

```json
{
  "seatIds": [101, 102],
  "clientRequestId": "01J8..."
}
```

占座响应：

```json
{
  "holdToken": "hld_...",
  "screeningId": 11,
  "seatIds": [101, 102],
  "expiresAt": "2026-12-01T02:40:00",
  "totalAmount": 8600
}
```

最多 8 个座位。重复座位、跨场次座位、已占用座位会返回 4xx；同场次锁座请求由 Redisson 锁串行化，数据库条件更新是最终防线。

## 5. 订单

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/orders` | 登录 | 使用占座 token 创建订单 |
| GET | `/orders/{orderNo}` | 本人 | 订单详情 |
| GET | `/me/orders` | 登录 | 当前用户全部订单 |
| POST | `/orders/{orderNo}/cancel` | 本人 | 取消未支付订单 |

创建订单请求：

```json
{
  "holdToken": "hld_...",
  "contactName": "张三",
  "contactPhone": "13800000000",
  "idempotencyKey": "01J8..."
}
```

金额不接受客户端传入，由服务端按 `screening_seat.price` 汇总。`idempotencyKey` 在同一用户内唯一，重复请求返回已有订单。

订单状态：

```text
PENDING_PAYMENT -> PAID -> TICKET_ISSUED
                              |
                              v
                            USED
PENDING_PAYMENT -> CLOSED
```

## 6. 支付与回调

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/orders/{orderNo}/pay` | 本人 | 本地演示支付，立即成功并出票 |
| POST | `/payments/callback/mock` | 签名校验 | 模拟支付成功回调 |

回调必须携带 `providerTradeNo`、`orderNo`、`amount`、`signature`。签名是 `HMAC-SHA256(orderNo|providerTradeNo|amount)`，密钥来自 `PAYMENT_CALLBACK_SECRET`。同一支付流水或已支付订单的重复调用返回既有结果，不重复出票。

支付响应示例：

```json
{
  "providerTradeNo": "MOCK_...",
  "status": "SUCCESS",
  "tickets": [
    { "ticketNo": "TK...", "pickupCode": "63817447", "status": "ISSUED" }
  ]
}
```

## 7. 票券与检票

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/me/tickets` | 登录 | 我的票券及展示字段 |
| GET | `/tickets/{ticketNo}` | 本人 | 单张票券详情 |
| POST | `/checkins` | 检票员/影院运营/平台管理员 | 核销 |

核销请求：

```json
{
  "pickupCode": "74185296",
  "cinemaId": 3
}
```

核销服务会校验影院状态、票券状态、票券所属影院和操作员影院范围。成功返回 200；已使用返回 `409 TICKET_ALREADY_USED`；不属于当前影院返回 `403 WRONG_CINEMA`；无该影院范围返回 `403 CINEMA_SCOPE_DENIED`。

## 8. 运营端

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/admin/my-cinemas` | 运营/检票员/平台管理员 | 当前账号可访问的影院 |
| GET | `/admin/cinemas/{id}/orders` | CINEMA_ADMIN | 本影院订单 |
| GET | `/admin/cinemas/{id}/dashboard` | CINEMA_ADMIN | 票房与上座率 |

`dashboard` 返回 `screeningCount`、`soldSeatCount`、`revenueAmount`。平台管理员可访问全部影院，其他角色必须存在 `cinema_admin` 映射。越权返回 `403 CINEMA_SCOPE_DENIED`。

第一版暂未实现排片新增/编辑接口，排片由 Flyway 演示数据提供。

## 9. 推荐预留

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/recommendations` | 匿名/登录 | 规则推荐，后续可替换 AI |

该接口只返回推荐与场次引用，不提供锁座、下单等写操作。响应中包含 `algorithmVersion`，便于对比规则与 AI 效果。

请求：

```json
{
  "preferredGenre": "科幻",
  "limit": 4
}
```

响应：

```json
{
  "algorithmVersion": "rules-v1",
  "reason": "优先匹配你偏好的科幻题材，再按口碑排序",
  "movies": []
}
```

## 10. 尚未实现

- 座位变化 WebSocket 推送。
- 影院运营新增/编辑/下架排片。
- 退款、真实支付、消息队列和短信通知。

这些能力在路线图中单独列出，不应在简历或答辩中描述为已完成。

