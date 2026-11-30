# 幕间前端

Vue 3 + TypeScript + Vite 实现的观众端和影院工作台。

```powershell
npm install
npm run dev
```

默认地址为 <http://localhost:5173>。开发服务器会把 `/api` 代理到 `http://localhost:8080`。

生产构建：

```powershell
npm run build
```

页面入口：

- `/`：热映、推荐与影院列表
- `/movies/:id`：影片详情与排片
- `/booking/:screeningId`：选座、订单与支付
- `/account`：我的订单与票夹
- `/ops`：影院运营和取票核销

完整启动说明见仓库根目录的 [README.md](../README.md)。
