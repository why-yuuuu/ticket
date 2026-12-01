# 学习与复现指南

## 1. 从课程项目到“幕间”的迁移

| 课程能力 | 本项目落点 | 需要自己讲清楚的地方 |
| --- | --- | --- |
| 苍穹外卖 JWT、拦截器 | Spring Security 认证链、JWT Filter | 为什么权限判断要在服务层再校验影院范围 |
| 苍穹外卖订单 CRUD | 订单聚合、状态机、支付与出票 | 为什么订单状态不能由前端直接更新 |
| 黑马点评 Redis 缓存 | 座位图查询、场次锁 | 缓存不是库存事实，数据库条件更新才是最终防线 |
| 黑马点评秒杀 | 多座位占座、超时释放 | 多座位请求如何原子处理，失败如何释放 |
| 黑马点评秒杀券 | 优惠券库存、个人限领、Redis Lua | Lua 负责高并发前置判断，MySQL 条件扣减和唯一约束兜底 |
| 黑马点评异步订单 | 定时清理、订单超时关闭 | 第一版为何先不引入消息队列 |
| 黑马点评点评 | 核销票一票一评、评分聚合 | 为什么评价资格来自交易事实而不是前端按钮 |
| 苍穹外卖商家工作台 | 独立运营端、经营指标、订单筛选、影片/影厅/排片维护 | 为什么运营端不复用观众页面，服务层如何限制影院范围 |

重点是掌握交易正确性，不需要在原课程代码上硬拼页面。新项目独立在 `ticket/`，避免把课程 demo 的配置和提交历史带进公开仓库。

## 2. 环境变量与启动

最省事的本地演示方式是直接运行：

```powershell
.\scripts\run-backend.ps1 -Demo
```

如果还没有 `.env`，脚本会从模板创建一个仅用于本地的文件，并为当前进程生成临时 JWT 与支付回调密钥，不需要填写演示密码。演示登录仍只接受两个固定手机号，前端按钮点击即进入。首次启动前需要准备 MySQL/Redis，或用 Docker Compose 启动基础设施。

登录弹窗会显示“本机快捷登录”，其中两个入口是“观众演示”和“运营演示”，点击角色即可进入。不加 `-Demo` 时快捷入口不显示，普通账号仍按注册时设置的手机号和密码登录，并需要按 `.env.example` 显式配置本地随机密钥。

启动基础设施：

```powershell
docker compose up -d mysql redis
docker compose ps
```

运行后端：

```powershell
.\scripts\run-backend.ps1
```

另开终端启动前端：

```powershell
cd frontend
npm install
npm run dev
```

打开 <http://localhost:5173>，接口文档在 <http://localhost:8080/swagger-ui.html>。

## 3. 每次开工的固定动作

```powershell
git pull --ff-only
git status --short
```

先确认工作树干净，再开始一个小目标。每个提交只解决一个问题，提交信息直接描述业务结果。

## 4. 推荐学习顺序

1. 先读 `docs/PRD.md` 的“核心业务规则”，用自己的话复述锁座和订单流转。
2. 读 `docs/DOMAIN.md`，手画 `hall_seat -> screening_seat -> order_item -> ticket` 关系。
3. 启动后端，用 Swagger 调通一条只读链路。
4. 阅读 `SeatHoldService`，沿着“校验 -> Redisson 锁 -> 条件更新 -> 写占座记录”的顺序理解锁座。
5. 阅读 `OrderService.create`，理解确认选座如何一次完成占座消费与建单；再读 `PaymentService`，看支付幂等和出票。
6. 阅读 `TicketingService`，理解核销为何同时检查票状态和影院范围。
7. 阅读 `CouponService.claim`，按“Redis Lua 预占 -> MySQL 扣库存 -> 插入领取记录 -> 失败补偿”复述领券链路。
8. 阅读 `OrderService.updateCoupon` 与 `CouponService.release`，理解待支付页选券、券的 `AVAILABLE/LOCKED/USED` 状态机和取消释放。
9. 阅读 `ReviewService`，理解为何只有 `USED` 票能评价，以及唯一索引如何阻止一票多评。
10. 阅读 `AdminService.createScreening`，按“影院范围 -> 影厅归属 -> 时间冲突 -> 座位快照”理解排片新增。
11. 阅读 `CatalogService.assertOperatorHasCinema`，理解共享影片目录为什么仍要求运营账号绑定至少一家影院。
12. 每完成一个阶段，补对应测试，再更新 README 与文档。
13. 阅读 `MediaStorageService`，理解为什么上传要同时检查 MIME、真实解码结果和大小，而不是只信浏览器扩展名。

## 5. 接口复现脚本

以下命令只用于本地演示。演示接口只接受固定手机号，不读取演示密码，不是生产配置。

```powershell
$base = 'http://localhost:8080/api/v1'
$login = Invoke-RestMethod -Method Post -Uri "$base/auth/demo-login" `
  -ContentType 'application/json' `
  -Body (@{ phone='13800000001' } | ConvertTo-Json)
$headers = @{ Authorization = "Bearer $($login.token)" }

$movies = Invoke-RestMethod -Uri "$base/movies?status=SHOWING"
$cinemas = Invoke-RestMethod -Uri "$base/cinemas?cityCode=310000"
$tomorrow = (Get-Date).AddDays(1).ToString('yyyy-MM-dd')
$screenings = Invoke-RestMethod -Uri "$base/screenings?movieId=1&date=$tomorrow"
$seats = Invoke-RestMethod -Uri "$base/screenings/$($screenings[0].id)/seats"
```

在 Swagger 中继续完成占座、创建订单和模拟支付。每次请求失败时，记录 `code` 和 HTTP 状态，不要只截图提示文字。

## 6. 演示脚本

1. 匿名浏览 6 部影片、8 家影院和未来四天排片。
2. 登录观众账号，选择两个相邻座位。
3. 使用另一个浏览器或直接调接口抢同一座位，展示冲突提示。
4. 确认选座生成订单，在待支付页选券并模拟支付。
5. 展示票券与取票码。
6. 切换影院运营账号，从待办或订单列表打开详情，整单核销；也可在核销页输入取票码。
7. 再次核销，展示重复核销保护和影院范围校验。
8. 展示运营端经营指标、场次排片、订单筛选和影院数据隔离；运营账号登录后只进入工作台，访问观众路由会回到 `/ops`。
9. 演示商家账号只绑定一家影院，访问其他影院会被服务层拒绝。
10. 在底部“优惠券”页抢本城市影院的券，个人页卡包确认到账；待支付页选券，观察原价、券减、实付；取消订单后确认券回到卡包。
11. 未核销订单申请退款，确认票券作废、座位恢复；再核销另一张票并在影片详情页发布点评，尝试同一票重复提交确认冲突。

## 7. 常见问题

### 排片页没有场次

演示数据依赖数据库首次迁移的日期。确认选择的是“明天”，并检查 `screening` 表的 `starts_at`。如果数据库是很多天前创建的，重建本地库并让 Flyway 重新执行。

### 后端启动提示 JWT 或数据库配置缺失

`scripts/run-backend.ps1` 会读取仓库根目录 `.env` 并把其中的配置传入 Maven 进程；如果绕过脚本直接运行 Maven，则需要先在当前 PowerShell 会话显式设置环境变量。

### 支付成功但座位图没刷新

先刷新页面并重新请求座位图。当前版本没有 WebSocket，座位状态通过重新拉取接口同步。

### 登录弹窗没有本机快捷登录

演示登录默认关闭，前端通过 `/auth/capabilities` 探测。需要本地演示时，从仓库根目录运行 `.\scripts\run-backend.ps1 -Demo` 重启后端；普通注册账号不受影响。登录框探测接口失败时会显示“确认后端已启动”和重试按钮，不再静默隐藏快捷账号。

### 首页提示无法连接服务

先访问 <http://localhost:8080/actuator/health> 确认后端为 `UP`。如果后端刚启动或刚重启，回到首页刷新一次；登录框里的快捷入口也可以点击“重试”。接口超时、服务端 5xx、登录失效和权限不足现在会显示不同提示，不再统一显示“操作失败，请稍后重试”。

### 选择其他城市后没有影院

这是正确的空状态。行政区数据覆盖全国，但第一版只在上海部署了 8 家演示影院。切换深圳等城市时，前端会按城市编码请求 `/cinemas`，不会拿上海影院冒充其他城市数据。需要增加其他城市演示数据时，应追加 Flyway 迁移，而不是修改已经执行过的种子迁移。

影片详情也读取同一份地点状态。首页选择“上海 / 静安区”后，详情页只推荐地址包含静安区的影院和对应场次；切换到深圳时显示真实空状态。详情页的地点按钮可以直接修改城市和区县，不会退回默认的“上海全城”。

### 领券后再次点击还是提示已领取

同一用户对同一券模板只能领取一次，数据库唯一约束也会拒绝重复。想重复演示，使用另一个测试账号，或让运营发布一张新券。

### 取消订单后券没有回到券池

这是正确行为。取消只把用户卡包里的 `LOCKED` 券退回 `AVAILABLE`，不会增加券模板库存。券池库存减少代表“这张券已经被某个人领走”，取消订单不应让同一张券被第二个人再抢。

