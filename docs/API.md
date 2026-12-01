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
| POST | `/auth/demo-login` | 匿名，默认关闭 | 本地一键演示登录 |
| GET | `/auth/capabilities` | 匿名 | 前端探测演示登录是否开启 |
| GET | `/auth/register-cinemas` | 匿名 | 注册商家时可选影院及认领状态 |
| GET | `/me` | 登录 | 当前用户 |

登录请求：

```json
{
  "phone": "13900000000",
  "password": "注册时设置的密码"
}
```

注册请求可传 `accountType` 与 `cinemaId`：

```json
{
  "phone": "13900000000",
  "password": "自行设置的密码",
  "nickname": "影院店长",
  "accountType": "CINEMA_ADMIN",
  "cinemaId": 3
}
```

`accountType` 省略或为空时按 `USER` 处理，兼容旧客户端。`USER` 在注册事务中写入普通观众角色；`CINEMA_ADMIN` 必须选择一个 `ACTIVE` 且尚未被认领的影院。一个商家账号只绑定一家影院，一家影院也只能有一个商家账号；并发抢绑由数据库唯一键兜底，失败返回 `409 CINEMA_ALREADY_CLAIMED`。

`/auth/demo-login` 只在 `DEMO_LOGIN_ENABLED=true` 时开放，供本机快捷入口使用，请求只需传固定演示手机号：

```json
{
  "phone": "13800000001"
}
```

当前只接受 `13800000001`（观众演示）和 `13800000002`（运营演示）。接口不读取或校验演示密码，也不保存任何可直接使用的公开密码。

`/auth/capabilities` 返回：

```json
{
  "demoLoginEnabled": false
}
```

它只暴露是否开启演示登录，不返回账号密码。前端据此决定是否显示一键演示入口。

## 3. 影片、影院、场次

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/movies?status=SHOWING` | 匿名 | 热映/即将上映/已下映 |
| GET | `/movies/{id}` | 匿名 | 影片详情 |
| GET | `/movies/{id}/favorite` | 登录 | 当前用户是否已收藏 |
| POST | `/movies/{id}/favorite` | 登录 | 收藏影片，重复调用幂等 |
| DELETE | `/movies/{id}/favorite` | 登录 | 取消收藏 |
| GET | `/me/favorites` | 登录 | 我的收藏影片 |
| POST | `/admin/movies` | CINEMA_ADMIN | 新增影片资料 |
| PUT | `/admin/movies/{id}` | CINEMA_ADMIN | 编辑影片资料 |
| POST | `/admin/movies/{id}/status` | CINEMA_ADMIN | 上架、下架或设为即将上映 |
| GET | `/cinemas?cityCode=&lat=&lng=` | 匿名 | 影院列表与距离 |
| GET | `/cinemas/{id}` | 匿名 | 影院详情与影厅 |
| GET | `/screenings?movieId=&cinemaId=&date=` | 匿名 | 场次查询 |
| GET | `/screenings/{id}` | 匿名 | 场次详情 |
| GET | `/screenings/{id}/seats` | 匿名 | 座位图快照 |
| POST | `/admin/media/movies` | CINEMA_ADMIN | 上传影片海报或背景图（multipart `file`） |

`date` 使用 `YYYY-MM-DD`。当天只返回尚未开场的 `ON_SALE` 场次。

`cityCode` 使用国家标准行政区划编码，例如上海 `310000`、深圳 `440300`。不传时返回全部城市影院；前端只把当前选择的城市编码传给接口，未部署影院的城市返回空数组，不回退展示其他城市数据。

影片目录由影院共享，但三个 `/admin/movies/**` 写接口还要求运营账号至少绑定一家影院；只有 `CINEMA_ADMIN` 角色却没有 `cinema_admin` 映射时返回 `403 CINEMA_SCOPE_DENIED`。下架影片不影响历史场次，但不能创建或编辑成新排片。

图片上传接受 JPG、PNG、WebP，单文件最大 8 MB。服务端实际解码图片并校验文件类型，成功返回：

```json
{
  "url": "/media/movies/4e2f....jpg"
}
```

前端把返回地址写入影片的 `posterUrl` 或 `backdropUrl` 后再保存影片资料。上传文件存放在被忽略的 `media/movies/`，不进入公开仓库。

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
| POST | `/orders/{orderNo}/coupon` | 本人 | 待支付订单选择或取消优惠券 |
| POST | `/orders/{orderNo}/refund` | 本人 | 未核销已出票订单退款 |

创建订单请求：

```json
{
  "holdToken": "hld_...",
  "contactName": "张三",
  "contactPhone": "13800000000",
  "idempotencyKey": "01J8..."
}
```

选座确认与建单是一个动作：前端先占座，再立即用占座 token 创建订单并跳到待支付页。金额不接受客户端传入，由服务端按 `screening_seat.price` 汇总。`idempotencyKey` 在同一用户内唯一，重复请求返回已有订单；同一个占座 token 只能消费一次。座位在建单时就固定为该订单占用，待支付期间不会被占座清理任务释放。

待支付页通过 `POST /orders/{orderNo}/coupon` 选择券：

```json
{
  "couponClaimId": 12
}
```

传 `null` 表示不使用优惠券。服务端校验券属于当前用户、适用于当前影院、仍在有效期且达到门槛后锁定券，并重新计算 `discountAmount` 与 `totalAmount`。

取消待支付订单会释放座位，并把 `LOCKED` 券退回 `AVAILABLE`；券池库存不增加。同一张券取消订单后可以再次用于新订单，支付成功后变为 `USED`，不能再用。

退款只允许 `TICKET_ISSUED` 且所有票券仍为 `ISSUED` 的订单。成功后票券改为 `VOID`、订单改为 `REFUNDED`、座位释放、已使用优惠券恢复为 `AVAILABLE`；重复退款幂等返回已退款订单。票券一旦核销，订单进入 `USED`，退款返回 `409 ORDER_NOT_REFUNDABLE`。

交易订单状态：

```text
PENDING_PAYMENT -> PAID -> TICKET_ISSUED -> USED
                                     |
                                     v
                                 REFUNDED
PENDING_PAYMENT -> CLOSED
```

这里的 `USED` 是订单随票券核销后的汇总状态，与优惠券自身的 `USED` 是两个不同实体的状态。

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

## 6.1 优惠券

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/coupons/offers?cinemaId=&cityCode=` | 匿名 | 当前城市/影院可领取券 |
| POST | `/coupons/{templateId}/claims` | 登录 | 抢券 |
| GET | `/me/coupons` | 登录 | 我的卡包 |
| GET | `/coupons/available?cinemaId=` | 登录 | 当前影院仍可新选用的券 |

抢券使用 Redis Lua 原子判断库存与个人是否已领，成功后再执行 MySQL 条件扣减并插入领取记录。失败会补偿 Redis 预扣。`(user_id, coupon_template_id)` 唯一约束保证一个用户对同一模板只能领取一次。

券状态：

```text
AVAILABLE -> LOCKED -> USED
     ^          |
     +----------+  订单取消 / 超时关单
```

`cityCode` 用于按当前地区刷新领券列表，只返回该城市影院的券；不传时保持旧的全量列表兼容。待支付页读取完整卡包，只展示本影院、满足订单门槛且可新选用的券，并保留当前订单已锁定的那张券以供取消或切换。领券错误包括 `COUPON_SOLD_OUT`、`COUPON_ALREADY_CLAIMED`、`COUPON_NOT_ACTIVE`。下单用券错误包括 `COUPON_NOT_AVAILABLE`、`COUPON_WRONG_CINEMA`、`COUPON_MIN_SPEND`、`COUPON_EXPIRED`。

## 6.2 观后感

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/reviews?movieId=&cinemaId=&page=&size=` | 匿名 | 分页点评与评分聚合 |
| POST | `/reviews` | 登录 | 发布点评 |
| GET | `/me/reviews` | 登录 | 我的点评 |
| GET | `/me/reviewable-tickets` | 登录 | 可评价票券 |

发布请求：

```json
{
  "ticketNo": "TK...",
  "rating": 5,
  "content": "银幕和声音把这一段旅程托得很稳。"
}
```

只接受本人且状态为 `USED` 的票券。`movie_review.ticket_id` 唯一约束保证一票一评；未核销返回 `409 TICKET_NOT_USED`，重复评价返回 `409 TICKET_ALREADY_REVIEWED`，评分不在 1-5 返回 `400 INVALID_RATING`。列表响应同时返回该筛选条件下的总数、星级分布和平均分。

## 7. 票券与检票

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/me/tickets` | 登录 | 我的票券及展示字段 |
| GET | `/tickets/{ticketNo}` | 本人 | 单张票券详情 |
| POST | `/checkins` | 影院运营 | 核销 |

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
| GET | `/admin/my-cinemas` | 影院运营 | 当前账号可访问的影院 |
| GET | `/admin/cinemas/{id}/dashboard` | CINEMA_ADMIN | 票房与上座率 |
| GET | `/admin/cinemas/{id}/orders?date=&status=&q=` | CINEMA_ADMIN | 按日期、状态、订单号或手机号筛选订单 |
| GET | `/admin/cinemas/{id}/orders/{orderNo}` | CINEMA_ADMIN | 查看本影院订单详情 |
| GET | `/admin/cinemas/{id}/screenings?date=` | CINEMA_ADMIN | 场次、上座率与停售状态 |
| POST | `/admin/cinemas/{id}/screenings` | CINEMA_ADMIN | 新增场次并生成座位快照 |
| PUT | `/admin/cinemas/{id}/screenings/{screeningId}` | CINEMA_ADMIN | 编辑未售票场次、重算散场与可售座位价格 |
| POST | `/admin/cinemas/{id}/screenings/{screeningId}/close` | CINEMA_ADMIN | 停售无售出座位的场次 |
| GET | `/admin/cinemas/{id}/screenings/{screeningId}/seats` | CINEMA_ADMIN | 查看本影院场次座位图 |
| GET | `/admin/cinemas/{id}/halls` | CINEMA_ADMIN | 可用影厅与座位规模 |
| POST | `/admin/cinemas/{id}/halls` | CINEMA_ADMIN | 新增影厅并生成座位模板 |
| PUT | `/admin/cinemas/{id}/halls/{hallId}` | CINEMA_ADMIN | 修改影厅资料；已有座位快照后禁止改行列规模 |
| GET | `/admin/cinemas/{id}/checkins` | CINEMA_ADMIN | 最近 100 条核销流水 |
| GET | `/admin/cinemas/{id}/coupons` | CINEMA_ADMIN | 本影院券模板与剩余库存 |
| POST | `/admin/cinemas/{id}/coupons` | CINEMA_ADMIN | 发布优惠券 |
| GET | `/admin/cinemas/{id}/reviews?movieId=` | CINEMA_ADMIN | 查看本影院点评，可按影片筛选 |
| POST | `/admin/cinemas/{id}/reviews/{reviewId}/status` | CINEMA_ADMIN | 隐藏或恢复违规点评 |
| GET | `/admin/cinemas/{id}/statistics?from=&to=` | CINEMA_ADMIN | 区间票房、影片贡献与影厅上座率 |

`dashboard` 返回 `screeningCount`、`soldSeatCount`、`revenueAmount` 和 `metrics`（待核销、待支付、超时待支付、上座率）。`revenueAmount` 按该影院当日场次下已支付订单的实付金额汇总，优惠订单不会按座位原价高估票房。影院运营必须存在 `cinema_admin` 映射，服务端按映射限制可访问影院。商家账号只绑定一家门店，前端影院选择在单店账号下禁用；越权返回 `403 CINEMA_SCOPE_DENIED`。

新增场次请求：

```json
{
  "movieId": 1,
  "hallId": 1,
  "startsAt": "2026-12-03T19:30:00",
  "basePrice": 4600,
  "language": "国语",
  "format": "2D"
}
```

服务端按影片时长自动计算 `endsAt`，拒绝开场时间早于当前时刻、影片或影厅不属于当前影院，以及同一影厅时间重叠。创建成功后从 `hall_seat` 模板复制该场次的 `screening_seat` 快照，初始状态为 `AVAILABLE`。同一影厅冲突返回 `409 HALL_TIME_CONFLICT`。

停售只允许没有已售座位的场次；存在售出座位时返回 `409 SCREENING_HAS_SOLD_SEATS`。当前没有修改已售票场次关键信息和座位禁用编辑。

发券请求金额单位仍为分：

```json
{
  "name": "周末观影立减",
  "discountAmount": 1200,
  "minSpend": 5800,
  "totalStock": 100,
  "startsAt": "2026-12-01T00:00:00",
  "endsAt": "2026-12-15T00:00:00"
}
```

发券与查询券列表都会校验 `CINEMA_ADMIN` 角色和该影院的 `cinema_admin` 范围。

场次编辑只允许未产生售出座位的 `ON_SALE` 场次，已售票场次返回 `409 SCREENING_ALREADY_STARTED`，已停售场次返回 `409 SCREENING_NOT_EDITABLE`。下架影片不能创建或编辑成新排片，但不影响历史场次。

订单详情接口会再次校验订单所属场次的影院归属，跨影院订单号返回 `403 CINEMA_SCOPE_DENIED`。

## 8.1 按订单核销

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/checkins/order` | 影院运营 | 核销该订单全部待使用票券 |

请求：

```json
{
  "orderNo": "T261201193000ABCD1234",
  "cinemaId": 1
}
```

服务端先校验运营账号的影院范围，再确认订单内仍有 `ISSUED` 票券，并逐张确认票券所属场次属于该影院。多张票券逐张使用 `status = 'ISSUED'` 条件更新，并为每张票写入核销流水；任一票已使用会使整笔事务失败。没有待核销票券返回 `409 TICKETS_NOT_CHECKINNABLE`。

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
- 已售票场次修改时间/票价，以及停售后的批量自动退款。
- 座位模板中的禁用座位编辑。
- 真实第三方支付、支付渠道退款回调、消息队列和短信通知。
- 优惠券转赠、叠加、券池库存返还。
- 点评正文配图上传；当前只支持运营维护影片海报与背景图。

这些能力在路线图中单独列出，不应在简历或答辩中描述为已完成。

