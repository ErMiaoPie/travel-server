# 漫游计划 · 前端（travel-web）

Vue 3 + Vite 实现的移动端风格旅行应用，与同目录的 Spring Boot 后端联动：

- `POST /api/travel/recommend`：选择城市 + 预算 + 天数，生成行程并跳转详情页（预算构成 + 每日行程）
- `POST /api/travel/chat`：SSE 流式 AI 旅行问答
- 「我的」页面为纯静态个人中心，暂未接入后端

## 启动方式

1. 先启动后端（端口 8080）：

   ```bash
   cd ..
   # Windows
   mvnw.cmd spring-boot:run
   # macOS / Linux
   ./mvnw spring-boot:run
   ```

2. 启动前端：

   ```bash
   cd travel-web
   npm install
   npm run dev
   ```

3. 浏览器访问 <http://localhost:5173>

开发服务器已将 `/api` 代理到 `http://127.0.0.1:8080`，无需额外配置跨域；`npm run preview` 同理。

## 其他命令

```bash
npm run build    # 构建，产物在 dist/
```

## 目录结构

```
src/
├── api/travel.js        # recommend / chat(SSE) 请求封装
├── components/          # 图标、底部 TabBar
├── router/index.js      # 路由（主页 / 对话 / 我的 / 详情）
├── stores/              # 行程结果、对话消息状态
├── styles/main.css      # 全局样式与移动端布局
└── views/               # 四个页面
```
