# travel-server

基于 Spring Boot + Vue 3 的 AI 旅行规划服务：输入城市、天数、预算，由 LLM 生成结构化行程，并支持 SSE 流式对话。

项目定位为 Java 后端练手 / 简历展示项目，正在按 [TODO.md](TODO.md) 逐步补齐用户体系、持久化、缓存限流、测试与部署。

## 技术栈

| 层次 | 选型 |
|---|---|
| 后端 | Spring Boot 3.5.16 / Java 17 / Maven |
| ORM | MyBatis-Plus（MySQL） |
| 鉴权 | Spring Security + JWT（jjwt） |
| 前端 | Vue 3 + Vite（`travel-web/`） |
| 部署 | nginx 静态托管前端 + 反向代理后端（`deploy/`） |
| LLM | DeepSeek API（OkHttp 调用，Resilience4j 重试/熔断） |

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
           │            └→ MyBatis-Plus → MySQL（Flyway）│
           └────────────────────┬────────────────────────┘
                                ▼
                          DeepSeek API
```

## 功能截图

| 登录 | 首页 | AI 流式对话 |
|---|---|---|
| <img src="docs/screenshots/login.png" width="240" /> | <img src="docs/screenshots/home.png" width="240" /> | <img src="docs/screenshots/chat.png" width="240" /> |
| 我的行程 | 我的（个人中心） | 管理端数据看板 |
| <img src="docs/screenshots/plans.png" width="240" /> | <img src="docs/screenshots/profile.png" width="240" /> | <img src="docs/screenshots/admin-dashboard.png" width="360" /> |

更多截图见 [docs/screenshots](docs/screenshots)。

## 目录结构

```text
travel-server/
├── src/main/java/ermiao/travelserver/
│   ├── controller/      # 接口层
│   ├── service/         # 业务逻辑（接口 + impl 实现）
│   ├── mapper/          # MyBatis-Plus Mapper
│   ├── entity/          # 数据库实体
│   ├── request/         # 请求对象
│   ├── response/        # 响应对象（含 SSE 事件）
│   ├── config/          # CORS / MyBatis / LLM 配置属性 / OpenAPI
│   ├── security/        # JWT 签发解析、鉴权过滤器、Security 配置
│   ├── filter/          # traceId、请求日志等过滤器
│   ├── exception/       # 全局异常处理
│   ├── common/          # 统一返回 Result、错误码、用户枚举
│   └── client/          # LLM 等外部服务调用
├── src/main/resources/
│   ├── application.yaml        # 公共配置
│   ├── application-dev.yaml    # 开发环境
│   ├── application-prod.yaml   # 生产环境
│   ├── db/migration/           # Flyway 迁移脚本（V1~V7）
│   ├── prompts/                # LLM 提示词模板
│   └── logback-spring.xml      # 控制台 + 滚动文件日志
├── src/test/java/       # 单元测试 / MockMvc / SSE 异步测试（211 个用例）
├── travel-web/          # Vue 3 + Vite 前端
├── deploy/              # nginx 分离部署配置与完整部署说明
├── docs/                # 功能截图、OpenAPI 导出、Postman 集合、简历项目描述
├── application-example.yaml  # 本地配置模板
├── application-local.yaml    # 本地密钥配置（gitignore，不提交）
├── .env.example         # 生产环境变量模板
└── TODO.md              # 改造计划与进度
```

## 本地启动

### 1. 准备配置

```bash
cp application-example.yaml application-local.yaml
# 编辑 application-local.yaml：
#   1) 填入 DeepSeek API Key
#   2) 配置 jwt.secret（生成方式：openssl rand -base64 48）
#   3) 需要时补本地 MySQL 账号
```

默认激活 `local` profile，会从**项目根目录**读取 `application-local.yaml`（已 gitignore，不会提交）。

### 2. 准备数据库

```sql
CREATE DATABASE IF NOT EXISTS travel DEFAULT CHARACTER SET utf8mb4;
```

首次启动时 Flyway 会自动执行 `src/main/resources/db/migration/` 下的迁移脚本（V1~V7），依次创建用户、行程、对话、城市、足迹、LLM 调用日志等表。

### 3. 启动后端

```bash
./mvnw spring-boot:run
# 默认监听 http://127.0.0.1:8080
```

> 启动前需保证数据库可连接、账号有建表权限；数据库不可用会导致应用启动失败（Flyway 校验不通过）。

### 4. 启动前端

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
| `JWT_SECRET` | JWT 签名密钥（Base64，解码后至少 32 字节） | 空（local 在 `application-local.yaml` 配置） |
| `REDIS_HOST` | Redis 地址 | `127.0.0.1` |
| `REDIS_PORT` | Redis 端口 | `6379` |
| `REDIS_PASSWORD` | Redis 密码 | 空 |
| `SPRING_PROFILES_ACTIVE` | 激活的配置 profile（生产建议 `prod`） | `local` |

配置 profile：

- `local`（默认）：个人本地开发，密钥/数据库密码放在根目录 `application-local.yaml`（已 gitignore）
- `dev`：开发环境，业务包 DEBUG 日志、health 展示详情
- `prod`：生产环境，数据库配置强制从环境变量读取，仅监听 `127.0.0.1`

生产环境变量模板见根目录 [`.env.example`](.env.example)：复制为 `.env` 后填写真实值即可（`.env` 已被 gitignore 忽略）。

Redis 用于缓存城市列表 / 热门城市（默认 TTL 30 分钟，可通过 `city.cache-ttl` 调整）、每日 LLM 配额与接口限流；Redis 不可用时城市缓存和限流自动降级，配额改为统计 `llm_call_log` 当日记录数，不影响启动和访问。

## LLM 用量与防护

- **每日配额**：每个用户每天最多调用 LLM 3 次（`POST /api/travel/recommend` 与 `POST /api/travel/chat` 共用），通过 `llm.daily-quota` 调整（`<= 0` 表示不限制）。Redis Lua 原子计数按自然日（Asia/Shanghai）过期，超限返回 HTTP 429；会话校验失败、线程池拒绝等未发起 LLM 调用的请求会归还配额。**管理员账号（`role = ADMIN`）不受该配置限制**，调用仍正常写入 `llm_call_log`（接口限流、输入长度上限与场景白名单仍生效）。
- **接口限流**：`/api/**` 统一走 Redis + Lua 滑动窗口限流，默认单用户（未登录按 IP）每分钟 60 次，通过 `rate-limit.enabled` / `rate-limit.limit` / `rate-limit.window` 调整，超限返回 HTTP 429。
- **调用日志**：每次 LLM 调用写入 `llm_call_log`（场景、模型、输入/输出 token 估算、耗时、成功状态、失败原因）。
- **重试与熔断**：Resilience4j Retry 仅对非流式调用网络异常重试（`llm.max-retries`、`llm.retry-wait-duration`）；CircuitBreaker 保护流式与非流式调用（`llm.circuit-breaker.*`，默认 10 次窗口失败率 50% 熔断 30 秒）。客户端取消/SSE 超时不计入熔断失败。
- **输入与场景防护**：`llm.max-input-chars` 限制单次请求总输入字符数（对话超长时从最旧消息开始裁剪上下文），`llm.allowed-scenes` 控制允许调用的场景白名单（默认 `RECOMMEND`、`CHAT`）。

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | 注册（成功后直接返回 JWT） |
| POST | `/api/auth/login` | 登录，返回 JWT 与用户信息 |
| GET | `/api/users/me` | 当前登录用户（需登录） |
| PUT | `/api/users/me` | 修改昵称 / 头像 URL（需登录） |
| GET | `/api/users/me/stats` | 个人统计：足迹城市数、生成行程数、等级（需登录） |
| GET | `/api/users/me/footprints` | 我的足迹列表（需登录） |
| POST | `/api/users/me/footprints` | 城市足迹打卡，重复打卡幂等（需登录） |
| DELETE | `/api/users/me/footprints/{cityId}` | 取消城市足迹（需登录） |
| POST | `/api/travel/recommend` | 生成并保存行程，返回含 planId 的行程详情（需登录） |
| POST | `/api/travel/chat` | SSE 流式 AI 对话，可选 `conversationId` 续聊（需登录） |
| GET | `/api/chat/sessions?page=&size=` | 分页查询我的对话会话（需登录） |
| GET | `/api/chat/sessions/{id}/messages` | 查询会话历史消息（需登录） |
| DELETE | `/api/chat/sessions/{id}` | 删除会话，逻辑删除（需登录） |
| GET | `/api/cities` | 城市列表（需登录，Redis 缓存） |
| GET | `/api/cities/hot` | 热门城市（需登录，Redis 缓存） |
| GET | `/api/travel/plans?page=&size=` | 分页查询我的行程（需登录） |
| GET | `/api/travel/plans/{id}` | 行程详情（需登录） |
| DELETE | `/api/travel/plans/{id}` | 删除行程，逻辑删除（需登录） |
| GET | `/api/admin/users?page=&size=&keyword=&role=&status=` | 管理端用户分页（需 ADMIN） |
| PUT | `/api/admin/users/{id}/status` | 管理端启用/禁用用户（需 ADMIN） |
| PUT | `/api/admin/users/{id}/role` | 管理端调整用户角色（需 ADMIN） |
| GET | `/api/admin/plans?page=&size=&keyword=&userId=` | 管理端全部行程分页（需 ADMIN） |
| GET | `/api/admin/plans/{id}` | 管理端行程详情（需 ADMIN） |
| DELETE | `/api/admin/plans/{id}` | 管理端删除任意行程（需 ADMIN） |
| GET | `/api/admin/cities?page=&size=&keyword=&status=` | 管理端城市分页（需 ADMIN） |
| POST | `/api/admin/cities` | 管理端新增城市（需 ADMIN） |
| PUT | `/api/admin/cities/{id}` | 管理端修改城市（需 ADMIN） |
| DELETE | `/api/admin/cities/{id}` | 管理端删除城市（需 ADMIN） |
| GET | `/api/admin/dashboard` | 管理端数据看板（需 ADMIN） |
| GET | `/actuator/health` | 健康检查 |
| GET | `/actuator/info` | 应用信息 |

除注册 / 登录外，`/api/**` 均需携带 `Authorization: Bearer <token>`，未登录返回统一 JSON 401；`/api/admin/**` 还需用户角色为 `ADMIN`，普通用户访问返回 403。

### 管理端与管理员账号

管理端没有开放注册，先注册一个普通账号，再将其提升为管理员：

```sql
-- 先调用 POST /api/auth/register 注册账号，再执行：
UPDATE sys_user SET role = 'ADMIN' WHERE username = 'your_admin';
```

JWT 过滤器每次请求都会以数据库中的实时角色和状态为准，所以角色调整或禁用会立即生效（无需等待旧 token 过期）。管理端支持：

- 用户管理：分页筛选、启用/禁用、角色调整；不能禁用或降级当前登录管理员，且至少保留一个启用中的管理员
- 行程管理：查看全部用户行程、详情、逻辑删除
- 城市管理：分页查询（含停用城市）、新增、修改、删除，变更后自动清理 `travel:city:list:v1` / `travel:city:hot:v1` 缓存
- 数据看板：用户数、今日生成行程数、热门城市 TOP5（按行程生成量）、今日/累计 LLM 调用次数、成功率、token 消耗
- 管理员账号调用 LLM 不受 `llm.daily-quota` 限制，但仍记录 `llm_call_log` 并计入看板统计

前端管理端页面位于 `/admin`（看板 / 用户 / 城市 / 行程四个页签）：管理员登录后在「我的」页可见「管理后台」入口，路由守卫会校验当前用户角色为 `ADMIN`；直接访问 `/admin` 时非管理员会被跳回首页。

请求示例：

```bash
BASE=http://127.0.0.1:8080

# 1. 注册（也可以先登录已有账号）
curl -X POST $BASE/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"traveler01","password":"123456","nickname":"小野"}'

# 2. 登录并取出 token
TOKEN=$(curl -s -X POST $BASE/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"traveler01","password":"123456"}' \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')

# 3. 生成并保存行程（响应 data.id 即 planId）
curl -X POST $BASE/api/travel/recommend \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"city":"杭州","days":3,"budget":3000}'

curl -N -X POST $BASE/api/travel/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message":"帮我规划一个杭州三日游"}'

# 对话历史：会话列表 / 历史消息 / 删除会话
curl "$BASE/api/chat/sessions?page=1&size=20" -H "Authorization: Bearer $TOKEN"
curl "$BASE/api/chat/sessions/1/messages" -H "Authorization: Bearer $TOKEN"
curl -X DELETE "$BASE/api/chat/sessions/1" -H "Authorization: Bearer $TOKEN"

# 4. 我的行程：分页 / 详情 / 删除
curl "$BASE/api/travel/plans?page=1&size=10" -H "Authorization: Bearer $TOKEN"
curl "$BASE/api/travel/plans/1" -H "Authorization: Bearer $TOKEN"
curl -X DELETE "$BASE/api/travel/plans/1" -H "Authorization: Bearer $TOKEN"

# 5. 当前用户与个人中心
curl $BASE/api/users/me -H "Authorization: Bearer $TOKEN"
curl $BASE/api/users/me/stats -H "Authorization: Bearer $TOKEN"

# 足迹打卡 / 列表 / 取消（cityId 来自 /api/cities 返回的 id）
curl -X POST $BASE/api/users/me/footprints \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"cityId":1}'
curl $BASE/api/users/me/footprints -H "Authorization: Bearer $TOKEN"
curl -X DELETE $BASE/api/users/me/footprints/1 -H "Authorization: Bearer $TOKEN"

# 6. 城市基础数据
curl $BASE/api/cities -H "Authorization: Bearer $TOKEN"
curl $BASE/api/cities/hot -H "Authorization: Bearer $TOKEN"

# 7. 管理端（需要 ADMIN 账号的 token）
ADMIN_TOKEN=... # 管理员登录后得到的 token
curl "$BASE/api/admin/users?page=1&size=10" -H "Authorization: Bearer $ADMIN_TOKEN"
curl -X PUT $BASE/api/admin/users/2/status \
  -H "Content-Type: application/json" -H "Authorization: Bearer $ADMIN_TOKEN" \
  -d '{"status":"DISABLED"}'
curl -X PUT $BASE/api/admin/users/2/role \
  -H "Content-Type: application/json" -H "Authorization: Bearer $ADMIN_TOKEN" \
  -d '{"role":"ADMIN"}'
curl "$BASE/api/admin/plans?page=1&size=10&keyword=杭州" -H "Authorization: Bearer $ADMIN_TOKEN"
curl $BASE/api/admin/plans/1 -H "Authorization: Bearer $ADMIN_TOKEN"
curl -X DELETE $BASE/api/admin/plans/1 -H "Authorization: Bearer $ADMIN_TOKEN"
curl "$BASE/api/admin/cities?page=1&size=10" -H "Authorization: Bearer $ADMIN_TOKEN"
curl -X POST $BASE/api/admin/cities -H "Content-Type: application/json" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -d '{"name":"Suzhou","province":"Jiangsu","hot":false,"description":"Garden city"}'
curl $BASE/api/admin/dashboard -H "Authorization: Bearer $ADMIN_TOKEN"
```

> Windows Git Bash 下 curl 直接传中文可能因终端编码变成非 UTF-8，导致 400「请求体格式错误」。可把请求体保存为 UTF-8 JSON 文件后用 `--data-binary @body.json`，或改用 PowerShell / IDEA HTTP Client。

## API 文档

启动后访问：

- Swagger UI：<http://127.0.0.1:8080/swagger-ui/index.html>
- OpenAPI JSON：<http://127.0.0.1:8080/v3/api-docs>
- 静态导出：[docs/openapi.json](docs/openapi.json)
- Postman 集合：[docs/travel-server.postman_collection.json](docs/travel-server.postman_collection.json)
  （导入 Postman 后先执行「登录」，脚本会自动保存 token；管理端接口需在集合变量中填 `adminToken`）

`prod` profile 下默认关闭（`springdoc.api-docs.enabled=false`），避免生产环境暴露接口结构。

## 日志与追踪

- 日志同时输出到控制台和 `logs/travel-server.log`，按天 + 50MB 滚动，保留 14 天
- 每个请求自动生成 `traceId`（或复用请求头 `X-Trace-Id`），写入 MDC 并随响应头返回
- 请求日志格式：`method path -> status (cost ms)`

## 测试

```bash
./mvnw test                                  # 全量测试 + 生成 JaCoCo 覆盖率报告
./mvnw test -Dtest=TravelServiceImplTest     # 只跑某个测试类
```

- 共 **211 个测试用例**（JUnit 5 + Mockito + AssertJ + MockMvc），全部通过
- Service 层单测：业务逻辑、异常分支、Redis 降级、SSE 对话流式/取消/线程池拒绝
- Controller 层 MockMvc：参数校验、统一异常、JWT 鉴权 401/403、限流 429
- SSE 接口异步测试：`asyncStarted` + `asyncDispatch` 校验事件流
- JaCoCo 覆盖率：行覆盖 **83.2%**、分支覆盖 72.1%（service 96.4% / controller 97.9% / security 99.0% / filter 100%）
- 报告位置：`target/site/jacoco/index.html`
- 说明：未引入 Testcontainers 集成测试（避免依赖 Docker），核心逻辑已由单测 + MockMvc 覆盖

## 部署

采用 nginx 分离部署（前端静态托管 + `/api` 反向代理，SSE 关闭缓冲），已在本机完成部署验证
（`http://localhost:8088` → nginx → 后端 8080）。完整步骤、Windows 本机 nginx 配置、Linux 服务器
systemd 部署及常见问题见 [deploy/README.md](deploy/README.md)。

本机部署核心流程：

1. 构建前端：`cd travel-web && npm ci && npm run build`，产物在 `travel-web/dist/`
2. 打包后端：`./mvnw clean package -DskipTests`，产物在 `target/travel-server-0.0.1-SNAPSHOT.jar`
3. 在项目根目录启动后端：`java -jar target/travel-server-0.0.1-SNAPSHOT.jar`（默认 local profile 读取 `application-local.yaml`）
4. nginx 托管 `dist/` 并把 `/api/` 反向代理到 `127.0.0.1:8080`（注意 `proxy_set_header Host $http_host` 保留端口，避免非 80 端口触发 CORS 403）
5. 浏览器访问 `http://localhost:8088`；健康检查直接访问 `http://127.0.0.1:8080/actuator/health`

## 项目文档

- [deploy/README.md](deploy/README.md)：本机 Windows / Linux 服务器部署指南
- [docs/openapi.json](docs/openapi.json)：OpenAPI 3.1 接口定义导出
- [docs/travel-server.postman_collection.json](docs/travel-server.postman_collection.json)：Postman 接口集合
- [TODO.md](TODO.md)：改造计划与完成进度

## 开发计划

见 [TODO.md](TODO.md)：P0 安全与工程基线 → P1 分层与基础设施 → P2 核心业务 → P3 测试 / 部署 / 文档。
