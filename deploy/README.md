# 部署说明（nginx 分离部署）

## 结构

```
浏览器
  │
  ▼ :80 / :8088
nginx
  ├── /              → travel-web/dist（Vue 构建产物，SPA 兜底到 index.html）
  └── /api/          → http://127.0.0.1:8080（Spring Boot，SSE 关闭缓冲）
```

后端 8080 只对 nginx 所在机器开放，不要直接暴露到公网。

---

## 方式一：本机 Windows 部署（完整步骤）

适合本地演示 / 练习，不需要 Docker 和服务器。本机默认使用 `local` profile，
直接读取项目根目录的 `application-local.yaml`（已 gitignore），无需配置环境变量。

### 0. 准备环境

- JDK 17+（`java -version` 确认）
- Node.js 20.19+ / 22.12+
- MySQL 已启动（Windows 服务，例如 `MySQL2610`）：
  - `Win + R` → `services.msc` → 找到 MySQL 服务 → 启动
  - 或管理员命令行：`net start MySQL2610`
- Redis 已启动，6379 端口可连接（可执行 `netstat -ano | findstr :6379` 确认）
- 关闭 IDEA 里正在运行的后端，避免 8080 端口冲突

> 健康检查接口：`GET http://127.0.0.1:8080/actuator/health` 返回 `{"status":"UP"}`。
> 它同时检查 MySQL 与 Redis，任意一个不可用都会返回 503 DOWN。注意经 nginx 只代理 `/api/`，
> 不要通过 8088 访问 `/actuator/health`。

### 1. 构建前端

```bash
cd travel-web
npm ci
npm run build
```

产物位于 `travel-web/dist/`（`index.html`、`assets/` 等）。

### 2. 打包后端

```bash
./mvnw clean package -DskipTests
# 产物：target/travel-server-0.0.1-SNAPSHOT.jar
```

### 3. 启动后端

必须在项目根目录执行，才能读到根目录的 `application-local.yaml`：

```bash
cd <项目根目录>
java -jar target/travel-server-0.0.1-SNAPSHOT.jar
```

终端保持打开，按 `Ctrl + C` 停止。日志在 `logs/travel-server.log`。
（如果看到 `jwt.secret 未配置`，说明没有在项目根目录启动。）

### 4. 安装 nginx（Windows 绿色版）

1. 从 <https://nginx.org/en/download.html> 下载 Stable version 的 Windows zip；
2. 解压到无空格、无中文的目录，例如 `D:\develop\nginx`，确保该目录下直接有
   `nginx.exe`、`conf`、`logs`。

### 5. 配置 nginx

编辑 `D:\develop\nginx\conf\nginx.conf`，可整份替换为下面的本机配置
（端口用 8088 避开 80 端口冲突；如路径不同请同步修改 `root`）：

```nginx
worker_processes  1;

events {
    worker_connections  1024;
}

http {
    include       mime.types;
    default_type  application/octet-stream;
    sendfile      on;
    keepalive_timeout 65;

    upstream travel_server {
        server 127.0.0.1:8080;
        keepalive 32;
    }

    server {
        listen       8088;
        server_name  localhost 127.0.0.1;

        root   D:/develop/Project/travel-server/travel-web/dist;
        index  index.html;
        charset utf-8;
        client_max_body_size 10m;

        location /assets/ {
            expires 30d;
            add_header Cache-Control "public, immutable";
            try_files $uri =404;
        }

        location = /index.html {
            add_header Cache-Control "no-cache";
        }

        location / {
            try_files $uri $uri/ /index.html;
        }

        location /api/ {
            proxy_pass http://travel_server;
            proxy_http_version 1.1;
            # 必须用 $http_host 保留端口号，否则非 80 端口部署时后端会误判跨域返回 403
            proxy_set_header Host $http_host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
            proxy_set_header Connection "";

            # SSE 流式对话：关闭缓冲并放宽超时
            proxy_buffering off;
            proxy_cache off;
            proxy_read_timeout 3600s;
            proxy_send_timeout 3600s;
            add_header X-Accel-Buffering no;
        }
    }
}
```

### 6. 启动 nginx

在 Git Bash 中进入 nginx 目录执行：

```bash
cd /d/develop/nginx
./nginx.exe -t          # 检查配置，看到 syntax is ok / test is successful
./nginx.exe             # 启动（后台运行）
./nginx.exe -s reload   # 修改配置后重载
./nginx.exe -s stop     # 停止
```

### 7. 验证

- 打开 <http://localhost:8088>，注册 / 登录 / 生成行程 / AI 对话均正常；
- 对话回复逐字输出说明 SSE 未被缓冲；
- 若修改电脑防火墙允许 8088 入站，同一局域网的手机可访问 `http://<本机局域网IP>:8088`；
  公网访问需要内网穿透或云服务器。

### 常见问题

| 现象 | 原因 / 处理 |
|---|---|
| 注册/登录 403，响应体 `Invalid CORS request` | nginx 的 `proxy_set_header Host` 用了 `$host`（丢端口），改为 `$http_host` 后 `nginx -s reload` |
| `/actuator/health` 返回 503 DOWN | MySQL 或 Redis 没启动；看 `logs/travel-server.log` 中对应健康检查失败信息 |
| 端口被占用 | 8080 被旧后端占用则停掉 IDEA 运行；8088 可改 nginx `listen` 端口 |
| 页面空白 / 静态资源 404 | `root` 路径错误或未执行 `npm run build`；路径使用正斜杠 `/` |
| 接口 502 | 后端未启动或不在 8080，先访问 `http://127.0.0.1:8080/actuator/health` |
| 不要双击 `dist/index.html` 打开 | 必须通过 nginx 的 `http://localhost:8088` 访问 |

---

## 方式二：Linux 服务器生产部署

### 1. 准备数据库与 Redis

```sql
CREATE DATABASE travel DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'travel'@'127.0.0.1' IDENTIFIED BY '强密码';
GRANT ALL PRIVILEGES ON travel.* TO 'travel'@'127.0.0.1';  -- Flyway 需要 DDL 权限
FLUSH PRIVILEGES;
```

无需手动建表：首次启动时 Flyway 会自动执行 `V1~V7`（建表 + 城市种子数据）。
Redis 需可连接 6379。

### 2. 环境变量

`prod` profile 强制要求 `DB_URL / DB_USERNAME / DB_PASSWORD / JWT_SECRET`，缺失会启动失败。
可复制项目根目录 `.env.example` 为 `/opt/travel-server/.env` 并填写：

| 变量 | 说明 | 示例 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | 生产固定 `prod` | `prod` |
| `DB_URL` | MySQL 连接串 | `jdbc:mysql://127.0.0.1:3306/travel?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false` |
| `DB_USERNAME` | 数据库用户名 | `travel` |
| `DB_PASSWORD` | 数据库密码 | `******` |
| `JWT_SECRET` | JWT 签名密钥（Base64，解码后至少 32 字节，`openssl rand -base64 48` 生成） | `******` |
| `LLM_API_KEY` | DeepSeek API Key（不配置则 AI 功能不可用） | `sk-******` |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接配置 | `127.0.0.1` / `6379` / 空 |

> 密钥不要写入仓库。`prod` profile 仅监听 `127.0.0.1`、关闭 Swagger，仅由 nginx 对外提供 `/api/`。

### 3. 构建并上传

```bash
# 本地
./mvnw clean package
cd travel-web && npm ci && npm run build

scp target/travel-server-0.0.1-SNAPSHOT.jar user@server:/opt/travel-server/app.jar
scp -r travel-web/dist/* user@server:/tmp/travel-web-new/
ssh user@server "sudo mkdir -p /var/www/travel-web && sudo rsync -a --delete /tmp/travel-web-new/ /var/www/travel-web/"
```

### 4. systemd 托管后端

`/etc/systemd/system/travel-server.service`：

```ini
[Unit]
Description=travel-server
After=network.target mysql.service redis-server.service

[Service]
User=travel
WorkingDirectory=/opt/travel-server
EnvironmentFile=/opt/travel-server/.env
ExecStart=/usr/bin/java -Xms256m -Xmx512m -jar /opt/travel-server/app.jar
Restart=on-failure
RestartSec=5
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now travel-server
sudo journalctl -u travel-server -f
```

### 5. nginx 与防火墙

```bash
sudo cp deploy/nginx/travel-web.conf /etc/nginx/conf.d/travel-web.conf
# 修改 server_name、root、证书等
sudo nginx -t && sudo systemctl reload nginx
```

- 防火墙仅放行 80/443；8080 只监听 127.0.0.1。
- 配置已对 SSE 关闭缓冲，并使用 `Host $http_host` 避免端口导致的 CORS 误判。
- CentOS/RHEL SELinux 需执行 `setsebool -P httpd_can_network_connect 1`。
- HTTPS 建议使用 certbot 或云厂商证书。

### 6. 验证与管理员

```bash
curl http://127.0.0.1:8080/actuator/health   # 预期 {"status":"UP"}
curl -I http://你的域名/
```

管理员账号：先注册普通账号，再执行：

```sql
UPDATE sys_user SET role = 'ADMIN' WHERE username = 'your_admin';
```

JWT 过滤器每次请求都会读取数据库中的实时角色与状态，无需等待旧 token 过期。

### 7. 更新与回滚

每次发版重复第 3~4 步：备份旧 jar → 上传新 jar / dist → `systemctl restart travel-server`；
修改 nginx 配置才需要 `nginx -s reload`。Flyway 迁移只前进不自动回滚，涉及新迁移脚本时
发版前用 `mysqldump` 备份数据库；回滚时恢复旧 jar 与数据库备份。

### 后续可补充

- [ ] HTTPS（certbot / 云厂商证书）
- [ ] GitHub Actions：`./mvnw verify` + 前端 build
