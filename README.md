# travel-server

基于 Spring Boot + Vue 3 的 AI 旅行规划服务：输入城市、天数、预算，由 LLM 生成结构化行程，并支持 SSE 流式对话。

项目定位为 Java 后端练手 / 简历展示项目，正在按 [TODO.md](TODO.md) 逐步补齐用户体系、持久化、缓存限流、测试与部署。

## 技术栈

| 层次 | 选型 |
|---|---|
| 后端 | Spring Boot 3.5.16 / Java 17 / Maven |
| ORM | MyBatis-Plus（MySQL） |
| 鉴权 | Spring Security + JWT（jjwt，接入中） |
| 前端 | Vue 3 + Vite（`travel-web/`） |
| 部署 | nginx 静态托管前端 + 反向代理后端（`deploy/`） |
| LLM | DeepSeek API（OkHttp 调用） |

## 架构

```text
开发环境                          生产环境（nginx 分离部署）
┌──────────────┐                 ┌───────────────────────────┐
│ Vite :5173   │                 │ nginx :80                 │
│ /api 代理 ───┼──┐              │ ├─ /     → travel-web/dist│
└──────────────┘  │              │ └─ /api/ → 反向代理        │
                  │              └─────────────┬─────────────┘
                  ▼                            ▼
           ┌─────────────────────────────────────────────┐
           │ Spring Boot :8080                           │
           │ Controller → Service → LlmClient            │
           │            └→ MyBatis-Plus → MySQL（待接入）│
           └────────────────────┬────────────────────────┘
                                ▼
                          DeepSeek API
```

## 目录结构

```text
travel-server/
├── src/main/java/ermiao/travelserver/
│   ├── controller/      # 接口层
│   ├── service/         # 业务逻辑（SSE、LLM 编排）
│   ├── entity/          # 请求/响应对象
│   ├── config/          # Spring Security 等配置
│   ├── common/          # 统一返回、全局异常
│   └── utils/           # LLM 调用工具
├── src/main/resources/
│   └── application.yaml # 主配置（密钥走环境变量 / local profile）
├── travel-web/          # Vue 3 + Vite 前端
├── deploy/              # nginx 分离部署配置与说明
├── application-example.yaml  # 本地配置模板
└── TODO.md              # 改造计划与进度
```

## 本地启动

### 1. 准备配置

```bash
cp application-example.yaml application-local.yaml
# 编辑 application-local.yaml，填入 DeepSeek API Key（需要时再加本地 MySQL 账号）
```

默认激活 `local` profile，会从**项目根目录**读取 `application-local.yaml`（已 gitignore，不会提交）。

### 2. 启动后端

```bash
./mvnw spring-boot:run
# 默认监听 http://127.0.0.1:8080
```

> 数据库表结构尚未接入（Flyway 待做），未建库不影响应用启动；涉及数据库的接口需等对应功能完成。

### 3. 启动前端

```bash
cd travel-web
npm install
npm run dev
# http://127.0.0.1:5173 ，/api 由 Vite 代理到 8080
```

## 配置项

| 环境变量 | 说明 | 默认值 |
|---|---|---|
| `LLM_API_KEY` | DeepSeek API Key（也可写在 `application-local.yaml`） | 空 |
| `DB_URL` | MySQL 连接串 | `jdbc:mysql://127.0.0.1:3306/travel?...` |
| `DB_USERNAME` | 数据库用户名 | `root` |
| `DB_PASSWORD` | 数据库密码 | 空 |
| `SPRING_PROFILES_ACTIVE` | 激活的配置 profile（生产建议 `prod`） | `local` |

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/travel/recommend` | 根据城市 / 天数 / 预算生成行程 |
| POST | `/api/travel/chat` | SSE 流式 AI 对话 |

请求示例：

```bash
curl -X POST http://127.0.0.1:8080/api/travel/recommend \
  -H "Content-Type: application/json" \
  -d '{"city":"杭州","days":3,"budget":3000}'

curl -N -X POST http://127.0.0.1:8080/api/travel/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"帮我规划一个杭州三日游"}'
```

## 部署

nginx 分离部署（前端静态托管 + `/api` 反代，SSE 关闭缓冲）见 [deploy/README.md](deploy/README.md)。

## 开发计划

见 [TODO.md](TODO.md)：P0 安全与工程基线 → P1 分层与基础设施 → P2 核心业务 → P3 测试 / 部署 / 文档。
