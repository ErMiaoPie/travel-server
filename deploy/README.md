# 部署说明（nginx 分离部署）

## 结构

```
浏览器
  │
  ▼ :80
nginx
  ├── /              → /var/www/travel-web（Vue 构建产物，SPA 兜底到 index.html）
  └── /api/          → http://127.0.0.1:8080（Spring Boot，SSE 关闭缓冲）
```

后端 8080 只对 nginx 所在机器开放，不要直接暴露到公网。

## 1. 构建前端

```bash
cd travel-web
npm ci
npm run build
# 产物在 travel-web/dist/
```

上传到服务器：

```bash
scp -r travel-web/dist/* user@server:/var/www/travel-web/
```

## 2. 构建并启动后端

```bash
./mvnw clean package -DskipTests
SPRING_PROFILES_ACTIVE=prod java -jar target/travel-server-0.0.1-SNAPSHOT.jar
```

> 本地开发默认激活 `local` profile，从项目根目录的 `application-local.yaml` 读取 key（已 gitignore）；生产启动显式指定 `prod`，避免误读服务器上的本地配置文件。

生产环境通过环境变量注入配置，不要把密钥写进仓库：

| 变量 | 说明 | 示例 |
|---|---|---|
| `DB_URL` | MySQL 连接串 | `jdbc:mysql://127.0.0.1:3306/travel?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` |
| `DB_USERNAME` | 数据库用户名 | `travel` |
| `DB_PASSWORD` | 数据库密码 | `******` |
| `LLM_API_KEY` | DeepSeek API Key（必填） | `sk-******` |

> 数据库连接池按需建立连接，启动时不会强连 MySQL；但业务接口访问数据库前需先建库建表（Flyway 待接入）。

## 3. 配置 nginx

```bash
sudo cp deploy/nginx/travel-web.conf /etc/nginx/conf.d/travel-web.conf
# 修改 server_name 和 root 后：
sudo nginx -t
sudo nginx -s reload
```

## 4. 后续可补充

- [ ] HTTPS（certbot / 云厂商证书）
- [ ] systemd 或 Docker 托管后端进程
- [ ] 防火墙仅放行 80/443，8080 只监听 127.0.0.1（`server.address=127.0.0.1`）
