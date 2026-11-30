# 幕间 · 多影院在线选座购票

面向 Java 全栈实习展示的多影院购票平台。它不是只做影片 CRUD，而是完整实现了一条可演示、可解释的正确性链路：

> 浏览影片与 8 家影院 -> 查询场次 -> 领券 -> 查看座位快照 -> 原子锁座 -> 创建订单（选券） -> 模拟支付 -> 出票 -> 取票码核销 -> 写观后感

第一版采用模块化单体，优先把并发占座、优惠券抢购、金额权威计算、支付/出票幂等、角色与影院数据范围做扎实。推荐能力已经抽象成只读接口，后续可以替换为 AI，但 AI 不进入锁座、订单和支付写链路。

仓库：<https://github.com/why-yuuuu/ticket>

## 已实现

- 注册、登录、JWT 鉴权、BCrypt 密码存储。
- 观众端：热映、影片详情、日期/影院筛选排片、选座、下单、模拟支付、票夹。
- 6 部影片、8 家影院、24 个影厅、96 个基础场次；Flyway 额外补充未来四天日间/晚间场次。
- 场次座位快照、Redisson 场次锁、MySQL 条件更新防超卖。
- 订单状态流转、取消释放座位、超时关单、模拟支付、HMAC 回调、出票、取票码核销。
- 优惠券：运营按授权影院发券、Redis Lua 原子判断库存与个人限领、MySQL 条件扣减兜底、下单抵扣、取消/超时退回卡包。
- 观后感：核销票一票一评、影片/影院筛选、分页列表与评分聚合。
- RBAC 与影院数据范围：观众、影院运营。核销是影院运营工作台的一部分。
- 运营工作台：授权影院列表、票房/售出座位统计、当日订单、取票码核销、发券与本影院券库存。
- 响应式观众端与运营端，390px 手机宽度检查无页面级横向溢出。
- 推荐边界：`RecommendationEngine` + 当前 `rules-v1` 规则实现，响应带算法版本。
- Flyway 数据迁移、JUnit 5 测试、OpenAPI、Docker Compose、密钥扫描脚本、GitHub Actions。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 21, Spring Boot 3.5.7, Spring Security, MyBatis-Plus, Flyway |
| 数据 | MySQL 8, Redis, Redisson |
| 前端 | Vue 3, TypeScript, Vite, Pinia, Vue Router |
| 接口与测试 | REST, OpenAPI, JUnit 5, Mockito, H2, Redis Lua, Playwright |
| 运维 | Docker Compose, Maven Wrapper, GitHub Actions |

## 快速开始

需要 JDK 21、Node.js 20+、Docker Desktop，或本机已有的 MySQL 8 与 Redis。

### 1. 配置基础设施

```powershell
Copy-Item .env.example .env
```

打开 `.env`，把占位密码换成仅用于本机的随机值。`.env` 已加入 `.gitignore`，不要提交。

```powershell
docker compose up -d mysql redis
docker compose ps
```

MySQL 映射到 `3307`，Redis 映射到 `6379`。若本机没有 Docker，可参考 `scripts/dev-infra.ps1` 和 `backend/src/main/resources/application.yml` 使用本地实例。

### 2. 启动后端

把 `.env` 中的占位密码换成仅用于本机的随机值。需要体验演示登录时，在同一个 PowerShell 窗口先设置一次这次会话专用的凭据：

```powershell
$env:DEMO_LOGIN_ENABLED = 'true'
$env:DEMO_LOGIN_CREDENTIAL = '<这次本地演示使用的临时凭据>'
.\scripts\run-backend.ps1
```

脚本会读取被 `.gitignore` 忽略的 `.env`，并启动后端。首次启动会执行 Flyway，建表并写入演示数据与本地演示账号。每次修改 `DEMO_LOGIN_CREDENTIAL` 后都要重启后端；旧进程不会热加载环境变量。

- 后端：<http://localhost:8080>
- Swagger：<http://localhost:8080/swagger-ui.html>
- 健康检查：<http://localhost:8080/actuator/health>

### 3. 启动前端

另开一个终端：

```powershell
cd frontend
npm install
npm run dev
```

打开 <http://localhost:5173>。排片页默认选中“明天”，避免晚上打开时当天场次已结束。

## 演示账号

演示账号仅用于本地体验，普通登录的密码不会写入仓库。登录弹窗中的两个角色按钮通过默认关闭的演示接口进入；普通注册账号默认只有观众权限。

| 手机号 | 角色 | 可演示范围 |
| --- | --- | --- |
| `13800000001` | 观众 | 浏览、选座、购票、票夹 |
| `13800000002` | 影院运营 | 影院 1-3 的看板、订单与核销 |

在启动后端前，仅对当前 PowerShell 进程设置 `DEMO_LOGIN_ENABLED=true` 和 `DEMO_LOGIN_CREDENTIAL`。在登录框密码处输入同一个本机凭据，再点击角色按钮。凭据只存在当前终端和进程环境中，不写入源码、文档或提交记录。自行注册的账号继续通过普通登录接口进入。若启动时没有设置凭据，登录框不会显示演示账号按钮，这是预期行为。

登录弹窗通过公开只读接口 `/auth/capabilities` 判断演示登录是否开启。未开启时不显示演示账号区，避免出现按钮存在但必然失败的误导；开启后才展示观众与影院运营两个快捷入口。密码框右侧的眼睛按钮可以显示或隐藏当前输入。

## 五分钟演示

1. 首页浏览 6 部影片、8 家影院和 `rules-v1` 推荐区。
2. 打开《沙丘：第二部》，选择“明天”和任意影院，进入选座。
3. 以观众演示账号一键登录，选择两个座位，确认锁座。
4. 在账户页“优惠券”页签领取优惠券，回到选座确认页选择该券，观察原价、券减与实付金额。
5. 提交订单并点击“模拟支付”，得到票券和 8 位取票码；券状态变为已使用。
6. 打开“我的票夹”，确认电影、影院、座位、时间、取票码完整展示。
7. 退出并以“影院运营”登录，进入影院工作台，输入任一取票码完成核销。
8. 再提交同一取票码，接口返回 `409 TICKET_ALREADY_USED`。
9. 在“观影口碑”页发布点评，检查同一张核销票不能重复评价，评分聚合随列表更新。
10. 检查运营账号只能看到被授权的影院，越权访问会被服务端拒绝。

更细的接口验证步骤见 [docs/LEARNING.md](docs/LEARNING.md)。并发领券可运行：

```powershell
$env:OPS_PHONE = '<本机运营手机号>'
$env:OPS_PASSWORD = '<本机运营密码>'
$env:CINEMA_ID = '1'
$env:COUPON_STOCK = '5'
node scripts/verify-coupon-concurrency.mjs
```

## 目录

```text
backend/        Spring Boot 模块化单体，按业务上下文分包
frontend/       Vue 3 观众端与影院工作台
docs/           PRD、领域模型、接口、路线、学习与安全
scripts/        本地基础设施与提交前密钥检查
```

## 文档

- [项目任务书与稳定需求](docs/PROJECT_BRIEF.md)
- [产品目标与范围](docs/PRD.md)
- [领域模型与一致性策略](docs/DOMAIN.md)
- [接口约定](docs/API.md)
- [实施路线与下一步](docs/ROADMAP.md)
- [学习与复现指南](docs/LEARNING.md)
- [面试讲法](docs/INTERVIEW.md)
- [Git 与密钥安全](docs/SECURITY.md)
- [图片素材说明](docs/ASSETS.md)

## 开发约定

- 金额统一用整数分，服务端按座位快照计价，客户端金额不可信。
- 座位可用性以 `screening_seat` 为最终事实，Redis/Redisson 负责串行化同场次锁座请求。
- 订单、支付、出票、核销都依靠数据库约束与条件更新保证幂等。
- 优惠券库存与个人限领由 Redis Lua 原子判断，MySQL 条件扣减和 `(user_id, coupon_template_id)` 唯一约束作为最终事实；订单取消只释放券状态，不增加券池库存。
- 点评只能来自本人已核销票券，`movie_review.ticket_id` 唯一约束保证一票一评。
- 角色决定“能做什么”，`cinema_admin` 映射决定“能操作哪家影院”。
- 推送、消息队列、真实支付和 AI 推荐属于后续演进，不在第一版伪实现。
- 提交前运行 `powershell -ExecutionPolicy Bypass -File scripts/check-secrets.ps1`。

