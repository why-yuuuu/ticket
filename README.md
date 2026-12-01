# 幕间 · 多影院在线选座购票

面向 Java 全栈实习展示的多影院购票平台。它不是只做影片 CRUD，而是完整实现了一条可演示、可解释的正确性链路：

> 浏览影片与 8 家影院 -> 查询场次 -> 领券 -> 查看座位快照 -> 原子锁座 -> 创建订单（选券） -> 模拟支付 -> 出票 -> 取票码核销 -> 写观后感

第一版采用模块化单体，优先把并发占座、优惠券抢购、金额权威计算、支付/出票幂等、角色与影院数据范围做扎实。推荐能力已经抽象成只读接口，后续可以替换为 AI，但 AI 不进入锁座、订单和支付写链路。

仓库：<https://github.com/why-yuuuu/ticket>

## 已实现

- 注册、登录、JWT 鉴权、BCrypt 密码存储。
- 观众端：热映、影片详情与影评、优惠券、日期/影院筛选排片、选座、下单、模拟支付、票夹。
- 观众端交互：首页、影院页和影片详情共用全国省/市/区三级选择器，按国家标准城市编码请求影院并联动区县；影片详情的影院标签与场次分组跟随当前地点，未部署影院的城市或区县显示真实空状态。影院列表可切换排序并定位到场次，影片可收藏并在“我的”中查看。底部导航为“首页 / 影院 / 优惠券 / 我的”；领券与卡包分页，影评放在影片详情，登录头像可打开个人主页、卡包、账号信息和退出菜单。
- 6 部影片、8 家影院、24 个影厅、96 个基础场次；Flyway 额外补充未来四天日间/晚间场次。
- 场次座位快照、Redisson 场次锁、MySQL 条件更新防超卖。
- 订单状态流转、取消释放座位、超时关单、模拟支付、HMAC 回调、出票、取票码核销。
- 优惠券：运营按授权影院发券、Redis Lua 原子判断库存与个人限领、MySQL 条件扣减兜底、下单抵扣、取消/超时退回卡包。
- 观后感：核销票一票一评、影片详情页“简介 / 影评”标签、筛选、分页列表与评分聚合。
- RBAC 与影院数据范围：观众、影院运营。核销是影院运营工作台的一部分。
- 运营工作台：独立桌面侧栏，经营概览、待办、场次排片、订单筛选与详情、整单核销、取票核销流水、优惠券活动。运营账号登录后直接进入工作台，访问观众端页面会回到 `/ops`；侧栏不提供返回观众端入口，后端权限校验仍是安全边界。
- 运营维护：影片新增/编辑/上下架、影厅座位模板、未售票场次编辑、排片冲突校验、按片长计算散场和座位快照生成；已有售出座位的场次只能保留，不能改关键信息或直接停售。共享影片目录的维护接口要求运营账号至少绑定一家影院。
- 影片媒体：运营可从本地导入海报与详情背景图；服务端校验真实图片内容和 8 MB 上限，文件保存到被忽略的 `media/movies/`，数据库只保存 `/media/movies/...` 站内地址。
- 响应式观众端：参考购票小程序原型组织影片、影院、个人页与场次列表；运营端保留完整桌面工作台并适配手机宽度。
- 推荐边界：`RecommendationEngine` + 当前 `rules-v1` 规则实现，响应带算法版本。
- Flyway 数据迁移、JUnit 5 测试、OpenAPI、Docker Compose、密钥扫描脚本、GitHub Actions。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 21, Spring Boot 3.5.7, Spring Security, MyBatis-Plus, Flyway |
| 数据 | MySQL 8, Redis, Redisson |
| 前端 | Vue 3, TypeScript, Vite, Pinia, Vue Router, Lucide Icons, china-area-data |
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

把 `.env` 中的占位密码换成仅用于本机的随机值。需要体验本机快捷登录时，给启动脚本加 `-Demo` 参数：

```powershell
.\scripts\run-backend.ps1 -Demo
```

脚本会读取被 `.gitignore` 忽略的 `.env`。首次使用 `-Demo` 且还没有 `.env` 时，脚本会从模板创建一个仅用于本地的文件，并为本次进程生成临时 JWT 与支付回调密钥；你不需要配置演示密码。不加 `-Demo` 时仍要求显式准备配置。演示模式只用于本机。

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

## 本机演示入口

本机演示入口仅用于验收，没有需要你配置的演示密码。普通注册账号在注册时自己设置密码；登录时使用该手机号和密码。演示模式下，登录弹窗会额外出现两个快捷入口，点击角色直接进入，不需要填写手机号或密码。普通注册账号默认只有观众权限。去掉 `-Demo` 后，登录框会隐藏快捷入口，只保留普通登录和注册。

| 本地数据手机号 | 快捷入口 | 可演示范围 |
| --- | --- | --- |
| `13800000001` | 观众演示 | 浏览、选座、购票、票夹 |
| `13800000002` | 运营演示 | 影院 1-3 的看板、订单与核销 |

启动后端时使用 `.\scripts\run-backend.ps1 -Demo`，然后在登录弹窗点击“观众演示”或“运营演示”。快捷入口只在本地开关开启时出现在登录框里，不读取或保存任何演示密码。自行注册的账号继续通过普通登录方式进入。若启动时没有加 `-Demo`，登录框不会显示快捷入口，这是预期行为。

登录弹窗通过公开只读接口 `/auth/capabilities` 判断本机快捷登录是否开启。未开启时给出启动命令，不显示必然失败的入口；探测失败时显示“确认后端已启动”和重试按钮。普通账号的手机号不会被预填；密码框右侧的眼睛按钮用于显示或隐藏输入。

## 五分钟演示

1. 首页浏览 6 部影片、8 家影院和首页移动端分区。
2. 打开《沙丘：第二部》，选择“明天”和任意影院，进入选座。
3. 用本机快捷入口进入观众演示，或注册一个普通账号登录；选择两个座位，确认锁座。
4. 在底部“优惠券”页领取优惠券，个人页卡包确认已到账，回到选座确认页选择该券，观察原价、券减与实付金额。
5. 提交订单并点击“模拟支付”，得到票券和 8 位取票码；券状态变为已使用。
6. 打开“我的票夹”，确认电影、影院、座位、时间、取票码完整展示。
7. 退出并以本机运营快捷入口进入工作台；可直接点击待核销订单，在详情中一次核销整单票券，也可手输取票码。
8. 再提交同一取票码或同一订单，接口返回 `409`，不会重复写入核销流水。
9. 在影片详情页切到“影评”标签发布点评，检查同一张核销票不能重复评价，评分聚合随列表更新。
10. 检查运营账号只能看到被授权的影院，越权访问会被服务端拒绝；在“场次排片”新增一场后确认座位快照已生成。

更细的接口验证步骤见 [docs/LEARNING.md](docs/LEARNING.md)。并发领券可运行：

```powershell
$env:CINEMA_ID = '1'
$env:COUPON_STOCK = '5'
node scripts/verify-coupon-concurrency.mjs
```

运营端的影片、影厅、排片和统计写入链路可运行：

```powershell
$env:CINEMA_ID = '1'
node scripts/verify-admin-workflow.mjs
```

热路径本地基准（3 轮取中位数，记录座位图读取 P50/P95 与领券并发结果）：

```powershell
$env:CINEMA_ID = '1'
node scripts/benchmark-hot-paths.mjs
```

基准结果写入忽略目录 `artifacts/benchmarks/latest.json`。该脚本使用本机回环，不代表生产 SLA。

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
- [含性能数据的简历素材](docs/RESUME.md)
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

