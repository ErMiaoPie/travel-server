# travel-server 改造 TODO

> 目标：把当前的「LLM 旅行规划 Demo」改造成一个结构完整、可用于个人练手 / 简历展示的 Java 后端项目。
>
> 原则：保留 SSE + AI 能力作为亮点模块，补齐数据库、用户体系、分层规范、缓存限流、测试、部署和文档。
>
> 使用方式：按 P0 → P1 → P2 → P3 顺序推进，完成一项勾一项；标 `[可选]` 的按兴趣取舍。

---

## 改造前现状盘点（历史记录）

- Spring Boot 3.5.16 / Java 17 / Maven（ORM: MyBatis-Plus，鉴权: JWT，部署: nginx 分离）
- 3 个接口：`GET /api/travel/hello`、`POST /api/travel/recommend`、`POST /api/travel/chat`（SSE）
- 无数据库、无用户/鉴权、无持久化、无测试、无 API 文档、无 Docker
- 前端 Vue 3 + Vite（`travel-web/`），开发期依赖 Vite 代理
- 已有加分项：SSE 心跳 + 取消机制；统一返回 + 全局异常雏形

---

## 待决策（先定再动工）

- [x] Spring Boot 版本路线：
  - [ ] A. 留在 4.2（需先验证 MyBatis-Plus / knife4j / springdoc 兼容性；或改用官方 Spring Data JPA）
  - [x] B. 降级到 3.5.x（已定 3.5.16；starter 名已改回 `spring-boot-starter-web`）
- [x] Java 版本：保留 17（已定）
- [x] ORM 选型：MyBatis-Plus（已定，`mybatis-plus-spring-boot3-starter`）
- [x] 鉴权方案：JWT（已定，jjwt + Spring Security 无状态基线）
- [x] 部署形态：nginx 分离部署（已定，配置见 `deploy/nginx/travel-web.conf`）

---

## P0 · 安全与工程基线（最高优先级）

### 安全

- [x] DeepSeek API Key 安全确认：未对外发布，无需轮换（key 仅存在于 gitignore 的 `application-local.yaml`）
- [x] `llm.api-key` 改为从环境变量读取：`${LLM_API_KEY:}`
- [x] 新增 `application-local.yaml`（本地密钥/数据库密码），加入 `.gitignore`
- [x] 新增 `application-example.yaml` 作为配置模板提交到仓库
- [x] 检查 `target/`、日志、`.idea/` 等目录，确认没有其他密钥残留（clean 构建后 jar 与 `target/` 均已清理）

### Git 与工程

- [x] `git init`（已初始化，默认分支 `main`）
- [x] 完成首次提交（已提交，当前分支 `main`）
- [x] 补充 `.gitignore`：`.env`、`application-local.yaml`、`logs/`、`node_modules/`、`dist/`
- [x] README 重写：项目简介、架构图、启动步骤、环境变量说明（先占位，P3 再完善）
- [x] 删除 `/api/travel/hello` 测试接口（`TravelController.java:20-23`）

### 配置

- [x] `application.yaml` 拆分为 `application.yaml` + `application-dev/local/prod.yaml`
- [x] 新建 `config/LlmProperties`，用 `@ConfigurationProperties(prefix = "llm")` 替代散落的 `@Value`
- [x] 补 CORS 配置（现在完全依赖 Vite 代理 `travel-web/vite.config.js:4-10`）
- [x] 补 `spring-boot-starter-actuator`，开放 health / info
- [x] 新增 `logback-spring.xml`：控制台 + 滚动文件日志
- [x] 新增 MDC traceId 过滤器 + 请求日志（method、path、耗时、状态码）

### API 文档

- [x] 接入 springdoc-openapi（2.8.17，兼容 Spring Boot 3.5）
- [x] 给现有 2 个业务接口补 OpenAPI 注解
- [x] 确认 Swagger UI 可访问（prod profile 默认关闭）

---

## P1 · 分层与基础设施改造

### 依赖（pom.xml）

- [x] `mysql-connector-j`
- [x] `flyway-core` + `flyway-mysql`
- [x] ORM：`mybatis-plus-spring-boot3-starter`
- [x] `spring-boot-starter-data-redis`
- [x] `spring-boot-starter-security`
- [x] `jjwt-api` / `jjwt-impl` / `jjwt-jackson`
- [x] `springdoc-openapi-starter-webmvc-ui`
- [x] `spring-boot-starter-actuator`
- [x] `spring-boot-starter-test` + `spring-security-test`
- [ ] 集成测试：Testcontainers（mysql / redis）—— 跳过（不安装 Docker）
- [ ] `[可选]` `mapstruct`、`spring-boot-starter-aop`
- [x] `resilience4j-circuitbreaker` + `resilience4j-retry`（LLM 重试与熔断）
- [x] 清理冗余依赖（`jackson-databind`、重复的 `spring-boot-starter`）

### 包结构

```
ermiao.travelserver
├── controller          # 只做参数接收/返回，不写业务
├── service             # 接口
├── service.impl        # 实现
├── mapper              # DAO
├── entity              # 数据库实体 (DO)
├── request             # 请求对象
├── response            # 响应对象（含 SSE 事件）
├── config              # 配置类（CORS、线程池、Redis、MyBatis、OpenAPI）
├── filter              # 请求过滤器（traceId、请求日志）
├── common              # Result、ErrorCode、常量
├── exception           # BusinessException、GlobalExceptionHandler
├── security            # JWT、SecurityConfig、UserDetails
├── client              # LLM 等外部调用
└── job                 # 定时任务（如用量统计）
```

### 现有文件改造

- [x] `client/LLMUtils.java` → `client/LlmClient`（旧文件已删除，LlmClient 已接入）
  - [x] 改为 Spring Bean，构造注入 `OkHttpClient` / `ObjectMapper`
  - [x] 删除手写 JSON 字符串拼接和 `escapeJson`（`LLMUtils.java:165-208`），统一用 Jackson 构建请求体
  - [x] 系统提示词外置到配置文件 / `resources/prompts/`
  - [x] 超时、重试参数可配置（`llm.connect/read/write-timeout-ms`、`llm.max-retries`）
- [x] `service/TravelService.java` → 接口 + `service/impl/TravelServiceImpl.java`
  - [x] 抽接口 + 实现类，LLM 调用下沉到 `LlmClient`
  - [x] 线程池移到配置类（`config/AsyncConfig`），有界队列 + 拒绝策略 + 优雅关闭
  - [x] `ObjectMapper` 单例注入
  - [x] 删除 catch 后返回 `200 + success=false` 的逻辑，改为抛 `BusinessException`
  - [x] SSE 错误信息脱敏，不直接回传上游原始异常（错误事件附带 traceId）
  - [x] 删除无用代码：`recommend()` 中先创建又被覆盖的 `result`
- [x] `exception/GlobalExceptionHandler.java`
  - [x] 新增 `BusinessException` + `ErrorCode` 枚举（`common/ErrorCode`）
  - [x] 覆盖：参数校验、`HttpMessageNotReadableException`、`AccessDeniedException`、兜底 `Exception`
  - [x] 返回正确 HTTP 状态码，而不是一律 200
- [x] `common/Result.java`：精简为 `code / message / data / traceId / timestamp`，去掉 `success/error/response`；工厂方法统一填充 `traceId` / `timestamp`
- [x] `request/TravelRequest.java`
  - [x] 城市 `@NotBlank` + `@Size(max = 20)`；`days` / `budget` 使用 `@NotNull`（`@NotBlank` 只支持字符串）
  - [x] 预算 `Double` → `BigDecimal`，贯穿 Controller / Service / PromptLoader
- [x] `request/ChatRequest.java`：`@NotBlank` + `@Size(max = 200)`，限制超长 prompt
- [x] `response/TravelRecommend.java`：去掉 `success/error/response`，只保留 AI 返回结构；金额字段统一为 `BigDecimal`，解析后校验 `dailyItinerary`
- [x] `controller/TravelController.java`：按资源拆分（Auth / Plan / Chat / City / 管理端）
  - [x] 已拆出 `RecommendController` / `ChatController`（保持 `/api/travel/*` 路径）
  - [x] `AuthController` / `CityController` / `FootprintController` / 管理端 Controller 均已补充
- [x] `TravelServerApplication.java`：已加 `@MapperScan`；`@ConfigurationPropertiesScan` 已有；未使用定时任务 / `@Async`，无需额外注解
- [x] 统一 SSE 事件模型（chunk / done / error 均带 `type` 字段；error 附带 `traceId`）
- [x] 统一分页参数与返回结构（`page` / `size` / `total` / `records`）

---

## P2 · 核心业务模块

### 1. 用户与认证

- [x] 建表 `sys_user`（含 role、status、avatar）
- [x] 注册 / 登录 / 当前用户 / 修改资料
- [x] BCrypt 密码存储
- [x] JWT 生成、解析、过滤器；`/api/**` 登录保护
- [x] 角色模型：USER / ADMIN
- [x] 统一 401 / 403 返回
- [ ] `[可选]` 头像上传（本地目录 / MinIO / OSS）
- [x] 前端：登录/注册页、token 存储、请求头注入、401 跳转

### 2. 行程持久化与列表 / 详情 / 删除

- [x] 建表 `travel_plan`
- [x] 生成行程后落库（不再只依赖 sessionStorage，`travel-web/src/stores/travel.js:10-22`）
- [x] 分页列表 / 详情 / 删除
- [x] **按 userId 做数据隔离**
- [x] 前端：新增「我的行程」页；详情页改为按 planId 拉取
- [ ] `[可选]` 行程标题自动生成、导出图片/PDF（暂不实现）

> 收藏 / 取消收藏已取消，不在本项目范围内；行程按不可变快照处理，不提供编辑接口。

### 3. 对话历史

- [x] 建表 `chat_session`、`chat_message`
- [x] SSE 请求增加 `conversationId`
- [x] 多轮上下文（现在只有单轮，`TravelServiceImpl.java:90` 只传入当前 message）
- [x] 会话列表 / 历史消息 / 删除会话
- [x] 消息落库（role、content、token 数）
- [x] 前端：对话页支持历史会话

### 4. 城市与基础数据

- [x] 建表 `city`
- [x] 城市列表 / 热门城市接口
- [x] 首页城市列表改为后端返回（替换 `HomeView.vue:10-23` 写死的列表）
- [x] Redis 缓存城市列表 / 热门城市
- [ ] `[可选]` 城市详情、景点数据

### 5. 个人中心

- [x] 统计接口：足迹数、生成行程数（`ProfileView.vue:5-9` 现在写死）
- [x] 用户信息接口（`ProfileView.vue:46-49` 写死昵称/ID/等级）
- [x] 足迹打卡：`user_footprint`
- [x] 前端「我的」页接入真实数据

### 6. LLM 用量与防护

- [x] 每用户每日次数/额度限制（默认每日 3 次，可配置 `llm.daily-quota`；Redis Lua 原子计数，Redis 不可用时降级按 `llm_call_log` 计数）
- [x] 接口限流（Redis + Lua 滑动窗口，`rate-limit.*` 可配置，Redis 不可用时降级放行）
- [x] 记录 token 消耗、耗时、成功率（`llm_call_log`，Flyway `V7__create_llm_call_log.sql`）
- [x] 超时 / 重试 / 熔断（Resilience4j Retry + CircuitBreaker，超时由 OkHttp / SSE 配置控制）
- [x] 输入长度上限 + 场景白名单（`llm.max-input-chars`、`llm.allowed-scenes`）
- [x] `[可选]` 用量统计看板（管理端 `/api/admin/dashboard`：调用次数、成功率、token 消耗）

### 7. 管理端 `[可选，加分]`

- [x] 用户管理（禁用/启用、角色调整）
- [x] 行程管理（全部行程分页/详情/删除）
- [x] 城市管理（CRUD，变更后清理城市缓存）
- [x] 数据看板（今日生成数、热门城市、token 消耗、调用成功率）
- [x] Spring Security RBAC（`/api/admin/**` 需要 ADMIN；JWT 过滤器按数据库实时角色/状态校验）
- [x] 管理员账号的 LLM 使用量不受 `llm.daily-quota` 配置限制（仍记录 `llm_call_log`）

---

## 数据库设计草案（Flyway `V1__init.sql`）

```text
sys_user        (id, username, password, nickname, avatar_url, role, status, created_at, updated_at)
travel_plan     (id, user_id, city, days, budget, title, content_json, status, created_at, updated_at)
chat_session    (id, user_id, title, created_at, updated_at)
chat_message    (id, session_id, role, content, token_count, created_at)
city            (id, name, province, cover_url, hot, description, status)
user_footprint  (id, user_id, city_id, visited_at)
llm_call_log    (id, user_id, scene, model, prompt_tokens, completion_tokens, duration_ms, success, created_at)
```

说明：

- 行程先按 `content_json` 整存，最省事；想多练 SQL 再拆 `travel_plan_day` 规范化
- 所有表统一 `created_at` / `updated_at`，建议逻辑删除字段 `deleted`
- 建表用 Flyway 管理，不手写 SQL 直接执行

### API 草案

```text
POST   /api/auth/register
POST   /api/auth/login
GET    /api/users/me
PUT    /api/users/me
GET    /api/users/me/stats
GET    /api/users/me/footprints
POST   /api/users/me/footprints
DELETE /api/users/me/footprints/{cityId}

GET    /api/cities
GET    /api/cities/hot

POST   /api/travel/recommend      # 生成并存档行程
GET    /api/travel/plans?page=&size=
GET    /api/travel/plans/{id}
DELETE /api/travel/plans/{id}

GET    /api/chat/sessions
GET    /api/chat/sessions/{id}/messages
DELETE /api/chat/sessions/{id}
POST   /api/travel/chat           # SSE（可选 conversationId）
```

---

## P3 · 测试、部署与文档

### 测试

- [x] Service 层单测（Mockito 模拟 mapper / LlmClient）
- [x] Controller 层 MockMvc（参数校验、异常处理、鉴权）
- [ ] 集成测试：Testcontainers（MySQL / Redis）— **跳过**：不安装 Docker，改用 211 个单元测试 + MockMvc 测试覆盖核心逻辑
- [x] SSE 接口异步测试
- [x] JaCoCo 覆盖率报告（`target/site/jacoco/index.html`）
- [x] `[可选]` 核心模块覆盖率目标 60%+（service 96.4% / controller 97.9% / security 99.0% / filter 100%，整体行覆盖 83.2%）

### 部署

- [ ] Dockerfile（多阶段构建）— 跳过：本机不使用 Docker，采用 nginx 分离部署
- [ ] `docker-compose.yml`：mysql、redis、app — 跳过（同上）
- [x] `.env.example`（根目录，生产环境变量模板）
- [x] `[可选]` nginx 托管前端：本机 Windows nginx 分离部署验证通过（`http://localhost:8088` → 后端 8080），并修复非 80 端口 `Host $http_host` 导致的 CORS 403
- [x] 部署文档完善：`deploy/README.md` 补充 Windows 本机部署完整步骤、环境变量表、systemd、更新回滚与常见问题
- [ ] `[可选]` GitHub Actions：`mvn verify` + 前端 build

### 文档

- [x] README：架构图、功能截图（`docs/screenshots/`）、接口列表、启动步骤、环境变量说明、测试与部署说明
- [x] OpenAPI 页面 / Postman collection（Swagger UI 已接入；静态导出 `docs/openapi.json`；Postman 集合 `docs/travel-server.postman_collection.json`）
- [x] `[可选]` 简历用项目描述（`docs/resume-project-description.txt`：业务背景、技术栈、亮点难点、量化结果、简历写法）

---

## 前端配套（travel-web）

- [x] `src/api/` 扩展：auth / plans / chat sessions / cities
- [x] 请求统一注入 `Authorization: Bearer <token>`
- [x] 新增登录/注册页 + 路由守卫
- [x] 「我的」页接真实用户信息与统计
- [x] 首页城市列表改为后端接口
- [x] 详情页改为按 id 查询
- [x] 新增「我的行程」列表页（分页、删除）
- [x] 对话页支持 `conversationId` 与历史记录
- [x] 管理端页面：看板 / 用户 / 城市 / 行程（`/admin`，入口在「我的」页仅 ADMIN 可见）
- [x] 部署方式确定：nginx 分离部署

---

## 验收清单（全部完成后应具备）

- [x] 有用户体系：注册、登录、JWT 鉴权、数据隔离
- [x] 有完整的数据持久化与查询：行程、对话、城市
- [x] 有数据库版本管理（Flyway）与索引设计
- [x] 有 Redis 缓存与接口限流
- [x] 有统一异常体系、错误码、traceId 日志
- [x] 有 API 文档，可在线调试
- [x] 有单元测试 + MockMvc 安全测试（211 个用例，行覆盖 83.2%；Testcontainers 集成测试因不使用 Docker 跳过）
- [ ] 有 Docker 一键启动（跳过：不使用 Docker，改为本机 nginx 分离部署）
- [x] 有 nginx 分离部署配置与说明，并完成本机部署验证
- [x] README 能让人 10 分钟内跑起来
- [x] DeepSeek key 不在代码/仓库中

---

## 推荐实施顺序

| 阶段 | 内容 | 粗略时间 |
|---|---|---|
| P0 | 换 key、git 初始化、定版本、配置拆分、异常/返回重构、接 MySQL + Flyway、Swagger | 1~2 天 |
| P1 | 用户 + JWT 鉴权、行程生成/列表/详情/删除、前端登录/列表/详情 | 3~5 天 |
| P2 | 对话持久化 + 多轮、城市接口 + Redis 缓存、个人中心统计 | 3~5 天 |
| P3 | 限流/用量统计、测试、Docker/CI、README | 2~3 天 |
| 可选 | 管理端、文件上传、消息队列异步生成 | 按兴趣 |
