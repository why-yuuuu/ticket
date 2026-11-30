# 幕间 · 多影院在线选座购票

面向 Java 全栈实习展示的多影院购票平台。它不是只做影片 CRUD，而是完整实现了一条可演示、可解释的正确性链路：

> 浏览影片与 8 家影院 -> 查询场次 -> 查看座位快照 -> 原子锁座 -> 创建订单 -> 模拟支付 -> 出票 -> 取票码核销

第一版采用模块化单体，优先把并发占座、金额权威计算、支付/出票幂等、角色与影院数据范围做扎实。推荐能力已经抽象成只读接口，后续可以替换为 AI，但 AI 不进入锁座、订单和支付写链路。

仓库：<https://github.com/why-yuuuu/ticket>

## 已实现

- 注册、登录、JWT 鉴权、BCrypt 密码存储。
- 观众端：热映、影片详情、日期/影院筛选排片、选座、下单、模拟支付、票夹。
- 6 部影片、8 家影院、24 个影厅、96 个基础场次；Flyway 额外补充未来四天日间/晚间场次。
- 场次座位快照、Redisson 场次锁、MySQL 条件更新防超卖。
- 订单状态流转、取消释放座位、超时关单、模拟支付、HMAC 回调、出票、取票码核销。
- RBAC 与影院数据范围：观众、影院运营、检票员、平台管理员。
- 运营工作台：授权影院列表、票房/售出座位统计、当日订单、取票码核销。
- 推荐边界：`RecommendationEngine` + 当前 `rules-v1` 规则实现，响应带算法版本。
- Flyway 数据迁移、JUnit 5 测试、OpenAPI、Docker Compose、密钥扫描脚本、GitHub Actions。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 21, Spring Boot 3.5.7, Spring Security, MyBatis-Plus, Flyway |
| 数据 | MySQL 8, Redis, Redisson |
| 前端 | Vue 3, TypeScript, Vite, Pinia, Vue Router |
| 接口与测试 | REST, OpenAPI, JUnit 5, Mockito, H2 |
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

把 `.env` 中的占位密码换成仅用于本机的随机值，然后运行：

```powershell
.\scripts\run-backend.ps1
```

脚本会读取被 `.gitignore` 忽略的 `.env`，并启动后端。首次启动会执行 Flyway，建表并写入演示数据。若需要测试一键体验，请在启动前只对当前 PowerShell 进程设置 `DEMO_LOGIN_ENABLED=true` 和 `DEMO_LOGIN_CREDENTIAL`；脚本不会覆盖已经设置的值。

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

四个演示账号用于“一键体验”，其入口仅在本地开启的演示登录接口中可用。普通登录适用于自行注册的账号；仓库不保存任何可直接使用的演示密码。

| 手机号 | 角色 | 可演示范围 |
| --- | --- | --- |
| `13800000001` | 观众 | 浏览、选座、购票、票夹 |
| `13800000002` | 影院运营 | 影院 1-3 的看板与订单 |
| `13800000003` | 检票员 | 影院 1-3 的看板与核销 |
| `13800000004` | 平台管理员 | 8 家影院全局数据 |

一键体验需要同时设置 `DEMO_LOGIN_ENABLED=true` 和 `DEMO_LOGIN_CREDENTIAL`。演示接口只校验本机环境变量中的凭据，不读取或回显种子数据里的密码。普通登录仍走 `/auth/login`。

## 五分钟演示

1. 首页浏览 6 部影片、8 家影院和 `rules-v1` 推荐区。
2. 打开《沙丘：第二部》，选择“明天”和任意影院，进入选座。
3. 以观众演示账号一键登录，选择两个座位，确认锁座。
4. 提交订单，点击“模拟支付”，得到两张票券和两个 8 位取票码。
5. 打开“我的票夹”，确认电影、影院、座位、时间、取票码完整展示。
6. 退出并以“检票员”登录，进入影院工作台，输入任一取票码完成核销。
7. 再提交同一取票码，接口返回 `409 TICKET_ALREADY_USED`。
8. 用影院 3 的票在影院 1 核销，接口返回 `403 WRONG_CINEMA`。
9. 换平台管理员账号，确认工作台可选择全部 8 家影院。

更细的接口验证步骤见 [docs/LEARNING.md](docs/LEARNING.md)。

## 目录

```text
backend/        Spring Boot 模块化单体，按业务上下文分包
frontend/       Vue 3 观众端与影院工作台
docs/           PRD、领域模型、接口、路线、学习与安全
scripts/        本地基础设施与提交前密钥检查
```

## 文档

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
- 角色决定“能做什么”，`cinema_admin` 映射决定“能操作哪家影院”。
- 推送、消息队列、真实支付和 AI 推荐属于后续演进，不在第一版伪实现。
- 提交前运行 `powershell -ExecutionPolicy Bypass -File scripts/check-secrets.ps1`。

