# 幕间项目协作约定

本文件适用于整个 `ticket` 仓库。新会话开始前先读本文件、`docs/HANDOFF.md` 和 `docs/PROJECT_BRIEF.md`，然后检查 `git status`、最近提交与远程分支。

## 工作目标

这个仓库用于 Java 全栈实习作品，首要目标是“能演示、能解释、能复现、能持续迭代”。优先保证交易正确性和业务闭环，不为展示堆砌技术名词。

当前产品范围：

- 观众可以浏览影片、选择影院与场次、锁座、下单、模拟支付、查看票券。
- 影院运营可以查看授权影院的经营概览、场次排片、订单与核销流水，创建新场次，并核销取票码。
- 第一版不接 AI。`recommendation` 保持只读引擎接口，当前实现为 `rules-v1`，后续模型不得进入锁座、订单、支付、出票或核销写链路。
- 运营端是独立桌面工作台，不重复观众端的“热映、口碑、我的”页面。第一版不伪装成真实支付、WebSocket 推送或微服务系统。

## 每次任务必须完成

1. 先读 `docs/HANDOFF.md`，检查 `git status` 和远程最新提交；保留用户或上一会话留下的未提交改动，不擅自回退。
2. 改动业务行为时，同步更新受影响文档：`README.md`、`docs/PROJECT_BRIEF.md`、`docs/API.md`、`docs/DOMAIN.md`、`docs/PRD.md`、`docs/ROADMAP.md`、`docs/LEARNING.md`、`docs/INTERVIEW.md`。
3. 新增数据库变更时只追加新的 Flyway 迁移，不修改已经在任何环境执行过的旧迁移。
4. 完成后至少运行相关后端测试和 `npm run build`；涉及交易链路时补做接口级回归。
5. 运行 `scripts/check-secrets.ps1` 和 `git diff --cached --check`，确认暂存区不含 `.env`、`application-local.yml`、日志、构建产物或本地数据库目录。
6. 除非用户明确要求暂停，代码与文档验证通过后自动提交并推送 `main`。不要强推远程历史。
7. 推送后检查 GitHub Actions；若失败，修复后再次提交、推送并复查。
8. 每个阶段结束前更新 `docs/HANDOFF.md` 的“当前状态”“最近验证”“下一步”，让下一会话无需依赖聊天记录。

推送命令优先使用 `scripts/push-main.ps1`。它先复用 Git 凭据管理器，凭据失效时读取本地、已忽略的
`github自动提交token.md`，不会把 Token 写入仓库或输出到终端。远程历史发生分歧时仍须先拉取处理，
不得改为强推。

## Git 约定

- 远端：`https://github.com/why-yuuuu/ticket.git`，默认分支 `main`。
- 每个提交只表达一个完整业务结果，提交信息使用简短英文前缀，例如 `feat: add screening management`。
- 推送前必须确认本地 `main` 与 `origin/main` 的关系；远程有他人提交时先拉取并妥善合并，禁止 `git reset --hard` 和强推。
- 若没有 GitHub CLI，可通过 GitHub REST API 检查 Actions 状态。
- 自动提交只针对已经验证通过、属于当前任务的改动；不要把未完成的实验混入提交。

## 安全边界

- 仓库是公开仓库。不得提交任何可直接使用的密码、JWT、支付密钥、私钥、真实手机号或本地数据库数据。
- `.env`、`application-local.yml`、`*.local`、`target/`、`node_modules/`、`dist/`、日志与 `.local-mysql*` 必须保持忽略。
- 演示登录默认关闭，只在本地显式开启。开启后前端只允许两个固定演示手机号一键登录，不读取或保存演示密码。
- 普通注册必须持久化 `USER` 角色；影院运营必须同时有 `CINEMA_ADMIN` 角色和 `cinema_admin` 影院映射。
- 前端隐藏按钮不是授权。所有运营与核销接口都要在服务层校验影院范围。

## 技术与产品边界

- 后端：Java 21、Spring Boot 3.5、MyBatis-Plus、MySQL、Redis/Redisson、Flyway。
- 前端：Vue 3、TypeScript、Vite、Pinia、Vue Router。
- 金额用整数分，服务端按 `screening_seat.price` 重新计算，不接受客户端金额。
- 座位最终事实在 MySQL；Redisson 场次锁负责减少并发冲突，条件更新负责防超卖。
- 支付、出票、核销必须保持幂等，依靠唯一约束与条件更新，不只靠先查后改。
- 不把规划中的能力写进 README、简历或面试材料；当前未实现项以 `docs/HANDOFF.md` 为准。

## 复现命令

```powershell
docker compose up -d mysql redis
.\scripts\run-backend.ps1 -Demo
```

另开终端：

```powershell
cd frontend
npm install
npm run dev
```

验证：

```powershell
cd backend
.\mvnw.cmd -B clean test
cd ..\frontend
npm run build
cd ..
powershell -ExecutionPolicy Bypass -File scripts/check-secrets.ps1
```
