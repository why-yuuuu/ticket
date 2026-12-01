# 领域模型与数据库设计

## 1. 限界上下文

| 上下文 | 职责 |
| --- | --- |
| identity | 用户、角色、权限、登录 |
| catalog | 影片、影院、影厅、座位模板 |
| scheduling | 场次、场次座位快照、排片 |
| booking | 占座、订单、订单项 |
| payment | 模拟支付、回调、退款 |
| ticketing | 出票、取票码、检票 |
| coupon | 券模板、领券、锁券、核销抵扣 |
| review | 核销票点评与评分聚合 |
| analytics | 票房与上座率查询 |
| recommendation | 只读推荐能力，后续接入 AI |

## 2. 关键实体

```mermaid
erDiagram
    USER ||--o{ USER_ROLE : has
    ROLE ||--o{ ROLE_PERMISSION : grants
    PERMISSION ||--o{ ROLE_PERMISSION : contains
    CINEMA ||--o{ HALL : owns
    HALL ||--o{ HALL_SEAT : templates
    MOVIE ||--o{ SCREENING : screened_in
    HALL ||--o{ SCREENING : hosts
    SCREENING ||--o{ SCREENING_SEAT : snapshots
    HALL_SEAT ||--o{ SCREENING_SEAT : instantiates
    USER ||--o{ TICKET_ORDER : places
    SCREENING ||--o{ TICKET_ORDER : receives
    TICKET_ORDER ||--o{ ORDER_ITEM : contains
    SCREENING_SEAT ||--o{ ORDER_ITEM : sold_as
    TICKET_ORDER ||--o{ PAYMENT : paid_by
    ORDER_ITEM ||--o| TICKET : issues
    TICKET ||--o{ CHECKIN : checked_by
    CINEMA ||--o{ COUPON_TEMPLATE : issues
    COUPON_TEMPLATE ||--o{ COUPON_CLAIM : claimed_as
    USER ||--o{ COUPON_CLAIM : owns
    COUPON_CLAIM ||--o{ TICKET_ORDER : discounts
    TICKET ||--o| MOVIE_REVIEW : reviewed_by
    USER ||--o{ MOVIE_FAVORITE : collects
    MOVIE ||--o{ MOVIE_FAVORITE : favorited_as
```

## 3. 地区与影院查询

影院使用标准行政区划编码 `city_code` 归属城市，例如上海 `310000`。前端地区选择器只负责把用户选择转换为省、市、区和标准城市编码；影院是否存在仍以 `cinema` 表为准。当前演示数据只部署上海影院，其他城市返回空列表，这是真实业务状态，不是接口故障。

## 4. 表设计

### 身份与权限

`app_user`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint PK | 用户 ID |
| phone | varchar(20) unique | 手机号 |
| password_hash | varchar(100) | BCrypt |
| nickname | varchar(50) | 昵称 |
| status | varchar(20) | ACTIVE / DISABLED |
| created_at, updated_at | datetime | UTC |

`role`、`permission`、`user_role`、`role_permission` 构成 RBAC。影院商家的数据范围由 `cinema_admin` 关联表表达，不把 `cinema_id` 硬编码进用户表。V15/V16 两个唯一键共同保证一家影院只有一个商家账号、一个商家账号也只管理一家影院。

### 影片与影院

`movie`

- `id`、`title`、`original_title`
- `poster_url`、`backdrop_url`、`synopsis`
- `duration_minutes`、`release_date`、`rating`
- `genre`、`director`、`cast_members`
- `status`：UPCOMING / SHOWING / OFFLINE

`movie_favorite`

- `id`、`user_id`、`movie_id`、`created_at`
- 唯一约束：`(user_id, movie_id)`，重复收藏请求保持幂等
- 索引：`(user_id, created_at)`，按最近收藏读取个人列表

影片海报与背景图支持运营本地上传。`media/movies/` 是运行时目录，数据库只保存 `/media/movies/<random>.<ext>` 站内地址；上传服务校验真实可解码图片、MIME 与大小，不把用户提供的文件名直接用于落盘。

`cinema`

- `id`、`city_code`、`name`、`address`
- `longitude`、`latitude`（用于附近影院）
- `phone`、`status`

`hall`

- `id`、`cinema_id`、`name`、`seat_rows`、`seat_columns`
- `screen_type`：STANDARD / IMAX / DOLBY

`hall_seat`

- `id`、`hall_id`、`row_no`、`column_no`、`seat_label`
- `seat_type`：NORMAL / COUPLE / ACCESSIBLE
- `enabled`
- 唯一约束：`(hall_id, row_no, column_no)`

### 排片与场次座位

影院运营新增场次时，服务端先校验影院范围、影片和影厅归属，再按影片时长计算散场时间并检查同影厅时间重叠。只有校验通过才写入 `screening`，随后从 `hall_seat` 模板复制 `screening_seat` 快照。停售只更新场次状态；存在 `SOLD` 座位时拒绝，避免留下“场次已关闭但订单仍需履约”的未定义状态。

`screening`

- `id`、`movie_id`、`cinema_id`、`hall_id`
- `starts_at`、`ends_at`、`language`、`format`
- `base_price`、`status`
- 索引：`(cinema_id, starts_at)`、`(movie_id, starts_at)`

`screening_seat`

- `id`
- `screening_id`、`hall_seat_id`
- `row_no`、`column_no`、`seat_label`（快照，避免模板修改影响历史订单）
- `price`
- `status`：AVAILABLE / HELD / SOLD / DISABLED
- `hold_token`、`hold_expires_at`
- `version`
- 唯一约束：`(screening_id, hall_seat_id)`
- 索引：`(screening_id, status)`

> 为什么拆模板和快照：影厅装修或调价后，历史场次仍必须保留当时的座位布局与价格。直接修改模板会污染已售订单。

### 订单

`ticket_order`

- `id`、`order_no`（唯一）、`user_id`、`screening_id`
- `status`
- `original_amount`、`discount_amount`、`total_amount`（分）
- `coupon_claim_id`（可空，引用领取记录；不唯一，因为取消后的同一张券可以复用于新订单）
- `expires_at`
- `paid_at`、`closed_at`
- `idempotency_key`（用户提交维度的唯一键）

`order_item`

- `id`、`order_id`、`screening_seat_id`
- `seat_label`、`unit_price`
- 唯一约束：`(order_id, screening_seat_id)`

### 支付、票券与检票

`payment`

- `id`、`order_id`、`provider`、`provider_trade_no`（唯一）
- `amount`、`status`、`paid_at`

`ticket`

- `id`、`order_item_id`（唯一）、`screening_id`、`user_id`
- `ticket_no`（唯一）、`pickup_code`（唯一）
- `status`：ISSUED / USED / VOID
- `issued_at`、`used_at`

`checkin`

- `id`、`ticket_id`、`operator_id`、`cinema_id`
- `checked_at`、`result`

### 优惠券

`coupon_template`

- `id`、`cinema_id`、`name`
- `discount_amount`、`min_spend`（分）
- `total_stock`、`remaining_stock`
- `starts_at`、`ends_at`、`status`
- `created_by`、创建/更新时间
- 检查约束：面额大于 0、库存非负且不超过总量

`coupon_claim`

- `id`、`coupon_template_id`、`user_id`
- `status`：AVAILABLE / LOCKED / USED
- `claimed_at`、`used_at`
- 唯一约束：`(user_id, coupon_template_id)`，保证个人限领

### 观后感

`movie_review`

- `id`、`ticket_id`（唯一）、`user_id`、`movie_id`、`cinema_id`
- `rating`（1-5）、`content`（最多 1000 字）、`status`
- `created_at`、`updated_at`
- 索引：影片 + 状态 + 创建时间，影院 + 状态 + 创建时间，用户 + 创建时间

`movie_review.ticket_id` 是业务事实来源：只有已核销票券可以写入，且一张票只能形成一条点评。

### 推荐预留

`recommendation_request`

- 记录匿名或登录用户的只读推荐请求。
- 保存筛选条件、返回的影片 ID 列表、算法版本和耗时。
- 不保存支付信息，不允许直接产生订单副作用。

## 5. 一致性策略

### 锁座

1. 校验场次可售、座位属于该场次且状态可售。
2. 使用 Redisson 的 `seat-lock:{screeningId}` 锁串行化同一场次的锁座事务。
3. MySQL 以 `status = 'AVAILABLE'` 条件更新为 `HELD`，并写入持有 token 和过期时间。
4. 任一座位更新失败则回滚整笔占座，并在新事务中释放已写 token。
5. 创建订单时把占座记录消费一次，并把座位条件更新为订单占用；待支付期间不会被占座清理任务释放。取消、超时关单和退款才恢复为可售。

一次请求会锁定多个座位，需要在同一临界区完成多条数据库条件更新，因此使用场次锁比逐座位脚本更直观。数据库条件更新仍是防止超卖的最终事实防线。当前实现不使用 Redis Lua。

### 支付

1. 创建支付单时写入业务幂等键。
2. 回调在唯一约束和订单状态条件更新下处理。
3. 先落支付成功事实，再出票；座位已在建单时归属订单，支付不再改变座位状态。出票使用订单项唯一约束防重。
4. 任何重复回调直接返回成功，不重复改变业务状态。

### 退款

1. 校验订单属于当前用户且状态为 `TICKET_ISSUED`。
2. 读取订单全部票券，任何一张不是 `ISSUED` 立即拒绝；已核销订单已是 `USED`，同样不可退。
3. 条件更新所有 `ISSUED` 票券为 `VOID`，受影响行数必须等于票券数。
4. 条件更新订单为 `REFUNDED` 并记录 `refunded_at`，释放订单座位，把已使用优惠券恢复为 `AVAILABLE`。
5. 重复退款直接返回既有退款结果；这是本地模拟退款状态机，不是第三方支付渠道退款。

### 优惠券

1. 运营发券时写入模板，并把剩余库存同步到 `coupon:stock:{templateId}`。
2. 领券先用 Redis Lua 原子检查库存和个人领取集合，避免高并发下大量请求穿透到 MySQL。
3. Lua 通过后执行 `remaining_stock > 0` 条件扣减并插入领取记录；数据库唯一约束仍负责最终限领。
4. 任一步失败会补偿 Redis 库存和领取集合；MySQL 仍是事实来源。
5. 下单时把券从 `AVAILABLE` 条件更新为 `LOCKED`，订单保存原价、优惠额和实付额。
6. 支付成功把券改为 `USED`；取消或超时关单把 `LOCKED` 退回 `AVAILABLE`，不返还券池库存。

### 排片

1. 服务层校验当前账号对该影院存在 `cinema_admin` 映射。
2. 校验影片存在、影厅属于该影院、开场时间晚于当前时刻。
3. 按影片时长计算散场时间，检查该影厅与其他未关闭场次是否重叠。
4. 写入 `screening` 后，从 `hall_seat` 模板生成 `screening_seat` 快照。
5. 停售前检查该场次没有 `SOLD` 座位；停售后的批量退款仍属于后续迭代。

影片目录由多影院共享，不归属于某一家影院；运营仍必须至少绑定一家影院才能新增、编辑或上下架影片，未绑定影院的运营账号返回 `403 CINEMA_SCOPE_DENIED`。下架影片不能创建新场次，但不影响历史排片与订单。

同一张券可以随历史取消订单保留引用，再由新订单复用；真正的单次使用由 `coupon_claim.status` 条件更新保证，而不是订单表唯一索引。

### 点评

1. 发布前校验票券属于当前用户且状态为 `USED`。
2. 写入时依赖 `ticket_id` 唯一约束阻止重复评价。
3. 列表按影片/影院筛选后分页，并在同一查询条件下计算平均分与 1-5 星分布。
4. 点评不修改订单、支付或票券状态，只消费已核销事实。

### 检票

单票核销使用 `UPDATE ticket SET status = 'USED' WHERE id = ? AND status = 'ISSUED'`，受影响行数为 1 才记录核销成功。运营端的整单核销只是将订单内仍为 `ISSUED` 的票券放到同一事务里逐张执行相同条件更新；任何一票失败都会整体回滚，不会留下部分票已核销、部分未核销的状态。订单详情与整单核销均先校验影院的 `cinema_admin` 映射和订单所属影院。

### 影院数据范围

角色权限与影院范围分开建模：

- `user_role` 决定账号是观众还是影院运营。
- `cinema_admin` 决定影院运营账号能访问哪些影院。
- 控制器使用方法级角色校验，服务层再次校验影院归属。
- 共享影片目录的维护接口除角色校验外，还要求当前运营账号至少存在一条 `cinema_admin` 映射。

关联表保留清晰的授权边界，同时由唯一键把当前产品收紧为“一家影院一个商家账号、一个商家账号只管理一家影院”。这样避免把 `cinema_id` 直接写进用户表，也不需要在前端拼权限规则。

## 6. 索引与约束原则

- 所有金额使用 `bigint` 或 `int` 分。
- 所有对外编号唯一并有索引。
- 订单、票券、支付回调均有数据库唯一约束，不能只靠应用判断。
- 高频查询按“影院 + 时间”“影片 + 时间”“场次 + 状态”建组合索引。
- 不在第一版引入逻辑删除；使用明确状态字段。

## 7. 当前未实现

- 已开售场次修改时间/票价，以及停售后的自动退款。
- 座位模板中的禁用座位维护；已有场次座位快照时禁止改影厅行列规模。
- WebSocket 座位变化广播。
- 真实第三方支付和支付渠道退款回调。
- 推荐日志写入。表已预留，当前规则接口尚未落日志。
- 优惠券叠加、转赠、券池库存返还与过期清理任务。
- 点评回复、点赞、举报和点评正文配图上传；影片海报与背景图上传已实现。

