# Git 与密钥安全

这个仓库是公开仓库，默认假设任何提交都会被长期检索。

## 1. 绝对不要提交

- 数据库密码、Redis 密码、JWT 私钥。
- 微信/支付宝 AppSecret、商户私钥、证书。
- 对象存储 AccessKey、短信服务密钥。
- `.env`、`application-local.yml`、IDE 运行配置。
- 真实用户手机号、订单或支付流水。

## 2. 本地配置

复制 `.env.example` 为 `.env`，只在本机填写。后端通过环境变量读取：

```text
DB_URL
DB_USERNAME
DB_PASSWORD
REDIS_HOST
REDIS_PORT
REDIS_PASSWORD
JWT_SECRET
```

示例配置只允许使用明显的占位值，例如 `change-me`。

`scripts/run-backend.ps1` 会把 `.env` 读入当前进程并映射数据库变量；加上 `-Demo` 时只为本次后端进程开启本地一键演示登录。其他启动方式需要在当前 PowerShell 会话另外设置同名变量。

## 3. 提交前检查

```powershell
powershell -ExecutionPolicy Bypass -File scripts/check-secrets.ps1
git diff --cached
```

检查脚本会扫描 Git 已跟踪文件中的高风险模式，并在发现敏感文件名或疑似凭据时失败。新增文件先 `git add`，再运行检查。

## 4. 如果不慎提交了密钥

1. 立即在服务商后台轮换或吊销密钥，不要只删除文件。
2. 使用 `git filter-repo` 清理历史。
3. 强制推送清理后的历史，并通知协作者重新克隆。
4. 检查 Actions、部署平台和日志中是否仍有泄漏。

删除最新提交中的文件并不能让公开历史真正消失。

## 5. 依赖与接口

- 生产环境关闭 Swagger 或加访问控制。
- CORS 只允许明确的前端域名。
- 不在日志中打印密码、JWT、支付签名。
- 所有管理接口在服务层再次校验影院归属。
- 支付回调必须验签，不能仅凭订单号确认成功。
- 生产环境必须显式设置 `JWT_SECRET` 和 `PAYMENT_CALLBACK_SECRET`，禁止沿用开发默认值。
- 如果仓库以后引入对象存储、短信或第三方支付，密钥只能从环境变量或密钥管理服务读取。

