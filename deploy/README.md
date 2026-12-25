# TaskFlow 第一版部署手册

目标是单台 x86_64 ECS。**本地打包，服务器仅加载，不在 2 GB 服务器上编译。** 已有交付目录可跳到第 2 节。Windows 命令用 PowerShell；服务器命令用 Bash，假设已通过可信方式登录并具有管理员权限。示例 IP `203.0.113.10` 只是文档占位符，请换成实际公网 IP。每段命令成功再继续，不要整篇一次粘贴执行。

| 入口 | 处理方式 |
| --- | --- |
| `/` | 宿主机宝塔 Nginx → `/www/wwwroot/taskflow/index.html`，PC Vue Hash 路由 |
| `/h5/` | 同一个 Nginx → `/www/wwwroot/taskflow/h5/index.html`，UniApp Hash 路由 |
| `/api/` | 原样转发到 `127.0.0.1:18080` → `backend` 容器 `0.0.0.0:18080` |
| 数据库 | `backend` → 内部网络 `mysql:3306/taskflow`，MySQL 8.4，卷 `taskflow_mysql_data`，不发布端口 |

Compose 只有 `backend`、`mysql`。根目录的 `docker-compose.yml` 是唯一生产编排文件。不要替换宝塔、FRP、全局 Nginx 配置、默认站点或其他站点。不要把后端、数据库、配置、备份目录当网站目录。这里不提供自动安装、登录、改防火墙或改宝塔的脚本。

## 1. 在 Windows 准备离线包

### 1.1 首选：项目脚本

安装并启动 Docker Desktop（Linux 容器、本地默认 Buildx 构建器）、Node.js 22.12+ 和 npm。建议使用 Docker 28+ 及当前 Compose v2 插件或更新版；命令为 `docker compose`，不是旧的 Python `docker-compose`。在仓库根目录打开 PowerShell：

```powershell
docker context show
docker version
docker buildx ls
docker compose version
node -v
npm.cmd -v
```

确认指向本机 Linux 引擎，不是远程服务器。全新检出时在干净副本运行以下两行；已有与锁文件匹配的依赖可跳过，`npm ci` 会重建相应的 `node_modules`。

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix mobile ci
```

先准备官方 MySQL 8.4；本地已有审核过的 amd64 版本可直接复用，不必重新拉取。首次拉取镜像和 Maven 依赖可能较慢。脚本默认会重新生成两个 Web 工程的 dist，若有手工修改先备份。镜像标签应使用未发布的新版本，避免覆盖旧版。

```powershell
docker pull --platform linux/amd64 mysql:8.4
.\deploy\Build-Release.ps1 -Tag 1.0.0
```

脚本仅在本机工作，输出新的 `delivery\taskflow-1.0.0-时间戳\`。检查最后的 `Release:` 行。若刚按下节手工构建好两个前端和镜像，改用 `.\deploy\Build-Release.ps1 -Tag 1.0.0 -ReuseBuilds`，只检查、导出和打包；不要用它打包来源不明或过期的产物。若系统限制脚本，先阅读源码并按本机授权策略处理，不必改变全局策略。

| 只上传此时间戳目录的 6 个文件 | 内容 |
| --- | --- |
| `taskflow-backend-1.0.0-amd64.tar` | Spring Boot 可运行镜像 |
| `mysql-8.4-amd64.tar` | 官方镜像，不含数据库卷或数据 |
| `pc.tar.gz`、`h5.tar.gz` | 各自的 `index.html`、`assets/`、`static/`，无多余 dist 层 |
| `config.tar.gz` | 根 Compose、`deploy/` 下的模板、授权 SQL、Nginx 参考及本文、`sql/schema.sql` |
| `SHA256SUMS` | 上述 5 个文件的 SHA-256 校验值 |

不需要上传仓库、旧构建、开发配置、真实 `.env`、App 资源、`sql/data.sql`、`node_modules`、Maven 缓存或整个 `delivery/`。不要用源码交付脚本代替这个生产打包脚本。

### 1.2 手工构建、查看架构与大小、单独导出

这一节是脚本的替代/调试步骤，不需要做两遍。仍从仓库根目录执行。`--load` 把镜像放进本地引擎，不会推送。`docker image save --platform` 需要引擎 API 1.48+。Docker Desktop 展示的磁盘用量含解包层等，和 `inspect` 的字节数、tar 大小可能不同。

```powershell
$tag = '1.0.0'
$image = "taskflow-backend:$tag"
docker buildx build --platform linux/amd64 --load -t $image .\backend
if ($LASTEXITCODE) { throw 'Build failed' }
docker image inspect $image mysql:8.4 --format '{{.RepoTags}} {{.Os}}/{{.Architecture}} {{.Size}} bytes {{.Id}}'
docker image ls taskflow-backend
docker image inspect $image --format '{{.Config.User}}'
$out = Join-Path $PWD ('delivery\manual-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $out
docker image save --platform linux/amd64 -o "$out\taskflow-backend-$tag-amd64.tar" $image
docker image save --platform linux/amd64 -o "$out\mysql-8.4-amd64.tar" mysql:8.4
Get-ChildItem $out | Select-Object Name,Length
```

期望两个镜像均为 `linux/amd64`，后端运行身份为 `10001:10001`。构建阶段 Maven + JDK 17 打包 `taskflow-server-*.jar`，运行阶段 Temurin 17 JRE Alpine 用 `java -jar /app/app.jar` 启动 `com.taskflow.TaskFlowApplication`。镜像构建跳过依赖真实数据库的集成测试，不读取本地 `backend/config/application.properties`。正式发布前在独立测试库跑测试，禁止连接生产库跑 `mvn test`。

```powershell
$oldApi = $env:VITE_API_BASE_URL
try {
    $env:VITE_API_BASE_URL = '/api'
    npm.cmd --prefix frontend run build
    if ($LASTEXITCODE) { throw 'PC failed' }
    npm.cmd --prefix mobile run build:h5
    if ($LASTEXITCODE) { throw 'H5 failed' }
} finally { $env:VITE_API_BASE_URL = $oldApi }
Get-Item .\frontend\dist\index.html, .\mobile\dist\build\h5\index.html
```

PC 默认基址 `/api`，脚本显式设置以覆盖本地开发变量。请用 PowerShell，Git Bash 可能把环境变量 `/api` 改写成盘符路径。H5 仅在 `build` 且平台为 `h5` 时使用 `/h5/` 基址和 `/api`，不要额外设置 `UNI_H5_BASE`。本地开发 `npm.cmd --prefix mobile run dev:h5` 仍是根路径、5174 端口，App 可继续设置自己的绝对 `VITE_API_BASE_URL` 再运行 `npm.cmd --prefix mobile run build:app`；该命令生成 App 资源，不是 APK/IPA。PC 生产缓存键有独立前缀，PC 和 H5 不共享登录；开发模式不变。

## 2. 服务器第一步：先检查，不要直接安装

CentOS **Linux** 8 已于 2021-12-31 停止维护，不等于仍受支持的发行版。先在阿里云控制台为系统盘、数据盘创建快照，并单独保存宝塔站点、证书、FRP 配置和恢复方式。确认能用控制台救援、SSH 和 FRP 不是唯一通道。以下只读命令用于盘点，输出含服务器信息，不要公开粘贴：

```bash
cat /etc/os-release
uname -m
free -h
swapon --show
df -h / /www
ss -lntp
ip route
getenforce
command -v docker || true
```

应为 `x86_64`，核实磁盘有数 GB 余量，`18080` 未占用，记录现有 Nginx、宝塔、FRP 监听及网段。已有 80/443 正常，不要关掉已有服务。**建议先在受支持系统上完成兼容性和恢复演练，再正式上线。** 由你手动选用适配系统的 Docker Engine 和 Compose 插件；不要套用其他发行版的一键脚本或强行修改软件源。Docker 会创建网桥、修改转发与防火墙规则，安装前检查网段冲突，安装后重新确认宝塔、FRP、SSH、已有网站正常。不要清空防火墙或关闭 SELinux。

```bash
docker version
docker compose version
docker info
docker compose ls -a
docker volume ls
docker image ls
```

建议 Engine 28+（旧版本对 localhost 发布端口有同网段访问风险），Compose v2.24+ 或更新版，验证内存限制可用。若已有同名 `taskflow` 项目、`taskflow_mysql_data` 卷、同标签镜像或目录，先确认归属并备份，不要覆盖。只允许可信测试来源访问新站点；不要新增 18080、3306、33060 公网入站规则，不要用 FRP 暴露它们。注意共享端口的安全组修改可能影响其他站点。**HTTP 明文只做临时、非敏感测试，使用一次性账号，不要传真实密码、业务数据或管理员令牌。** 正式账号使用 HTTPS 或可信加密通道。

## 3. 上传、校验和加载

以下假设 `/opt/taskflow` 是全新专用目录，网站目录另设。若目录已存在，停止并核实，不要直接解压覆盖。服务器 Bash：

```bash
umask 077
mkdir -m 700 /opt/taskflow
cd /opt/taskflow
mkdir -m 700 incoming backups
```

可在宝塔文件管理器中把 6 个文件上传至 `/opt/taskflow/incoming/`，或用 **本地 PowerShell** 的 OpenSSH `scp`。把下面的路径、登录用户、主机和端口换成你自己的；若禁用 root 登录，用授权账户上传到个人目录后由管理员移动。首次连接核对主机指纹。

```powershell
$release = Read-Host '输入 Release 行给出的完整目录路径'
scp -P 22 "$release\*" root@203.0.113.10:/opt/taskflow/incoming/
```

回到 **服务器 Bash**。先校验，应为 5 项 `OK`；任何失败都停止并重新上传。可用本地 `Get-FileHash "$release\SHA256SUMS"` 和远端 `sha256sum SHA256SUMS` 另行比对清单。

```bash
cd /opt/taskflow/incoming
sha256sum -c SHA256SUMS
tar -tzf config.tar.gz
cd /opt/taskflow
umask 077
tar --no-same-owner --no-same-permissions -xzf incoming/config.tar.gz
ls -la deploy sql
docker image load -i incoming/mysql-8.4-amd64.tar
docker image load -i incoming/taskflow-backend-1.0.0-amd64.tar
docker image inspect mysql:8.4 taskflow-backend:1.0.0 --format '{{.RepoTags}} {{.Os}}/{{.Architecture}} {{.Size}}'
```

只加载 `.tar` 镜像；三个 `.tar.gz` 用 tar 解压，不给 `docker load`。`mysql:8.4` 是可浮动的官方 LTS 标签；初次用已验证的离线文件，不在升级后端时顺便拉新数据库版本。记录校验值并保留旧版。

## 4. 配置服务器 `.env`

以后每次重新进入服务器，都先 `cd /opt/taskflow`。`.env` 必须与 `docker-compose.yml` 同级。先查看 `deploy/.env.example` 的字段。以下命令只在首次部署执行，使用三个不同的随机值，不在命令行打印密码；修改第一行的浏览器来源，**不含路径或结尾斜线**。若不是默认端口，需带端口。确认 `openssl` 已安装。

```bash
cd /opt/taskflow
origin='http://203.0.113.10'
(
  set -euC
  umask 077
  root_pw=$(openssl rand -hex 32)
  app_pw=$(openssl rand -hex 32)
  jwt=$(openssl rand -hex 32)
  {
    printf 'MYSQL_ROOT_PASSWORD=%s\nMYSQL_PASSWORD=%s\nTASKFLOW_JWT_SECRET=%s\n' "$root_pw" "$app_pw" "$jwt"
    printf 'TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS=%s\n' "$origin"
    printf 'TASKFLOW_JWT_EXPIRATION_SECONDS=604800\nBACKEND_TAG=1.0.0\nMYSQL_VOLUME_NAME=taskflow_mysql_data\n'
  } > .env
)
chmod 600 .env
docker compose config --quiet
docker compose config --services
docker compose config --images
```

也可 `cp -n deploy/.env.example .env` 后用可信编辑器逐项填写，再 `chmod 600 .env`。只选一种方式，绝不覆盖已有密钥。备份到受控密码库。用 `docker compose config --quiet` 校验，成功无输出；普通 `docker compose config` 和容器 inspect 可能显示明文密钥，不能发群或进日志。不要导出与 `.env` 同名的 shell 变量，环境变量优先级更高。拥有 Docker 权限的人可读容器环境，不给不受信任用户这类权限。

| 配置项 | 真实读取行为 |
| --- | --- |
| `MYSQL_ROOT_PASSWORD` | 只给 MySQL，root 限容器内 localhost；不传给 Java |
| `MYSQL_PASSWORD` | 创建 `taskflow_app` 并映射到 Spring `SPRING_DATASOURCE_PASSWORD`，不是 root |
| `SERVER_ADDRESS`、`SERVER_PORT` | Spring Boot 外部配置覆盖 YAML 的 `127.0.0.1` 和默认端口；Compose 固定 `0.0.0.0:18080`，只在宿主机回环发布 |
| `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME` | `jdbc:mysql://mysql:3306/taskflow?connectionTimeZone=Asia/Shanghai&sslMode=REQUIRED`、`taskflow_app`，MySQL 官方镜像默认生成 TLS 证书。REQUIRED 加密但不验证服务身份 |
| `TASKFLOW_JWT_SECRET` | `JwtUtil` 要求至少 32 个 UTF-8 字节；空值被 Compose 拒绝，独立镜像也没有开发密钥。轮换会使现有令牌失效 |
| `TASKFLOW_JWT_EXPIRATION_SECONDS` | 正整数；默认 604800 秒（7 天） |
| `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS` | 只填实际来源；多个来源用英文逗号分隔，不要用 `*`。CORS 不是访问控制或防火墙 |
| `BACKEND_TAG`、`MYSQL_VOLUME_NAME` | 与已加载镜像和持久卷匹配。改卷名会切换数据库，不是重命名 |

## 5. 先启动 MySQL，检查初始化，再启动后端

```bash
cd /opt/taskflow
docker compose up -d --pull never --wait --wait-timeout 300 mysql
docker compose ps
docker compose logs --tail=80 mysql
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" -D taskflow -e "SELECT VERSION(),@@time_zone,@@collation_database; SHOW TABLES; SELECT COUNT(*) AS users FROM sys_user; SHOW GRANTS;"'
```

空卷首次启动时，官方入口先创建 `MYSQL_DATABASE=taskflow` 和应用用户；服务默认 `utf8mb4 / utf8mb4_unicode_ci` 与原脚本一致。再按名称执行只读挂载的 `01-schema.sql`（原 `sql/schema.sql`，含 `CREATE DATABASE IF NOT EXISTS`、`USE taskflow` 和建表）→ `02-grants.sql`（将应用用户权限缩到 `SELECT/INSERT/UPDATE/DELETE`）。健康检查用应用账号经 TCP 检查全部 8 张表，临时初始化服务不开放 TCP。首次应为 `+08:00`、0 用户，表为 `sys_user`、`task_category`、`task`、`sys_notification`、`task_reminder`、`task_status_log`、`review`、`user_setting`。检查 `SHOW GRANTS` 中没有业务库 ALL 权限。

**不要重复手动导入。** 原建表没有 `IF NOT EXISTS` 保护每张表；`sql/data.sql` 是开发演示数据，含公开默认账号、固定主键和相对日期，不是生产必需数据。Spring `spring.sql.init.mode=never`，已有卷重启不会重放脚本，修改 SQL 也不会自动升级旧库。首次中断可能留下半初始化卷，即使重启也不一定补齐；先保留卷、查日志和备份，再按第 9 节切到新空卷或做经审核的修复，不要直接删卷。

```bash
docker compose up -d --pull never --wait --wait-timeout 300 backend
docker compose ps
docker compose logs --tail=80 backend
docker compose exec -T backend wget -qO- http://127.0.0.1:18080/api/health
curl -i http://127.0.0.1:18080/api/health
docker compose port backend 18080
```

两项都应 `healthy`。容器内返回 `code:200` 和 `database:UP`，实际执行 `SELECT 1`。**宿主机 curl 未登录预期 401**：原 `GET /api/health` 受 Spring Security 保护，只有部署开关开启且请求直接来自容器自身 `127.0.0.1` 时例外；不信任转发头。没有 Actuator。后端映射应为 `127.0.0.1:18080`，MySQL 的 `3306/tcp`、`33060/tcp` 只是镜像端口声明，不应出现 `宿主机地址:端口->3306`。启动等待只适用于 Compose 启动阶段；主机重启时 Java 可能先于 MySQL，应用启动时会检查连接，进程退出由 `unless-stopped` 重试。单纯 unhealthy 不会自动重启。

### 仅限本机隔离演示：如何导入 data.sql

不在 ECS 执行。需要样例时，在有完整源码的**本地独立测试环境**，创建专用项目、全新卷和独立临时 `.env`，只启动 MySQL，不启动后端。以下是从仓库根目录执行的 Bash 示例（有可用 Docker 的 Linux/WSL；不要用 Windows PowerShell 的文本管道转码 SQL）。项目名和卷名必须未使用。第一个命令已自动执行 schema，先确认 0 用户再执行第二段，且只执行一次：

```bash
export MYSQL_VOLUME_NAME=taskflow_demo_only
docker compose -p taskflow-demo up -d --pull never --wait mysql
docker compose -p taskflow-demo exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" taskflow -e "SELECT COUNT(*) FROM sys_user;"'
```

```bash
docker compose -p taskflow-demo exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" taskflow' < sql/data.sql
docker compose -p taskflow-demo exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" taskflow -e "SELECT (SELECT COUNT(*) FROM sys_user) users_count,(SELECT COUNT(*) FROM task) tasks_count,(SELECT COUNT(*) FROM review) reviews_count;"'
docker compose -p taskflow-demo stop mysql
unset MYSQL_VOLUME_NAME
```

应为 2 名用户、4 个任务、2 条复盘。已有测试数据的卷不能作为生产卷。

## 6. 让宝塔现有 Nginx 托管两个网页

1. 在宝塔为 TaskFlow 单独创建静态站点，根目录 `/www/wwwroot/taskflow`，无需 PHP、宝塔数据库或新 Nginx。确认 IP 与端口没有被其他站点绑定；如有冲突，先规划独立域名或测试端口并同步修改来源，不要抢占默认站点。保留宝塔生成的证书、验证、日志和安全规则。先备份站点配置和目录，确认根目录仅用于此站点，若有同名文件先处理，避免覆盖。
2. 仅将 `pc.tar.gz` 的内容解到站点根，`h5.tar.gz` 的内容解到其 `h5/` 子目录。以下只针对已确认的新目录；若宝塔已生成首页，请先用面板备份并移开占位页。压缩包和 `.env` 都留在站点外。

```bash
cd /opt/taskflow
site=/www/wwwroot/taskflow
ls -la "$site"
```

```bash
(
  set -e
  umask 022
  mkdir -m 755 "$site/h5"
  tar --no-same-owner --no-same-permissions -xzf incoming/pc.tar.gz -C "$site"
  tar --no-same-owner --no-same-permissions -xzf incoming/h5.tar.gz -C "$site/h5"
  ls -l "$site/index.html" "$site/h5/index.html"
)
```

3. 在宝塔**该站点**的 `server {}` 内参考 `deploy/nginx-taskflow.conf` 合并 location；存在 `location /` 时合并而不是再加一份。不要添加外层 `http`/`server`，不要改全局文件。`proxy_pass http://127.0.0.1:18080;` 后面不能加 `/`，否则会去掉 API 前缀。两端都是 hash，`#` 后内容不会发给服务器；`/h5` 重定向到 `/h5/`，两个入口分开回退，缺失资源应返回 404 而不是首页。不要用全站伪静态把 API 错误重写成 HTML。
4. 用面板的配置检查，或确认实际 Nginx 二进制路径后执行 `/www/server/nginx/sbin/nginx -t`。只有检查通过再用面板平滑重载，失败就还原该站点备份。不要停止现有 Nginx、宝塔或 FRP。检查站点文件可读和目录可遍历；如 SELinux 拦截代理或挂载，按审计记录处理专用路径/规则，不要全局禁用。
5. 在获准访问的浏览器打开 `http://203.0.113.10/` 和 `http://203.0.113.10/h5/`，分别刷新登录页和工作台。网络面板的登录请求应为同域 `/api/auth/login`，不是 `/h5/api/...` 或 localhost。未登录访问 `/api/health` 应为 JSON 401；出现 HTML、502 或 404 需检查站点和代理。测试后复核原网站、面板、FRP。切到域名 HTTPS 后更新 `.env` 的来源，用第 7 节方法重建后端容器，两端同源无须改 API。

**初始账号：** 生产空库没有默认管理员。通过注册页创建普通用户时会生成 1 份设置和 3 个默认分类，首个用户也不会自动升级。注册接口对外开放，测试期间限制来源。需要首位管理员时只在可信通道完成注册，由数据库管理员核对本人账号和 ID 后授权，不要导入演示管理员。以下在服务器登录 MySQL 后手动操作，必须替换两处真实身份条件：

```bash
docker compose exec -e MYSQL_HISTFILE=/dev/null mysql mysql -uroot -p taskflow
```

按提示输入 root 密码，不写在命令中。先查询，再单独执行更新并确认仅匹配本人；不符就 `ROLLBACK;`，不要提交。

```sql
SELECT id,username,role,status FROM sys_user;
START TRANSACTION;
UPDATE sys_user SET role='ADMIN' WHERE id=123 AND username='replace_me' AND role='USER' AND status=1;
SELECT ROW_COUNT();
```

确认影响一行再输入 `COMMIT;`，随后 `exit`，退出应用再重新登录。不要将公网 HTTP 测试账号直接提权。

## 7. 日常查看、停止、启动、重启

```bash
cd /opt/taskflow
docker compose ps -a
docker compose logs --tail=100 mysql
docker compose logs --tail=100 backend
docker compose logs -f --tail=50 backend
```

`Ctrl+C` 只结束日志跟踪。下列是独立操作菜单，按需求选择，不要一口气全跑。

```bash
docker compose stop                                      # 停两项，保留容器和数据
docker compose up -d --pull never --wait --wait-timeout 300  # 启动或应用配置
docker compose restart backend                           # 仅重启进程，不读取新环境变量
docker compose stop backend                             # 计划停库前先停止写入
docker compose restart mysql                            # 维护数据库时执行，随后用 up 等待两项健康
docker compose up -d --pull never --wait --wait-timeout 300
docker compose up -d --pull never --no-deps --force-recreate --wait --wait-timeout 300 backend  # 仅在 MySQL 健康时刷新后端参数
```

`docker compose down` 会移除本项目容器和网络，默认保留命名卷；日常停机用 `stop`。**不要执行 `down -v`、卷清理或系统全局 prune。** 仅改 `.env` 不会重置已初始化 MySQL 用户口令；轮换数据库密码需维护窗口、备份、授权的 `ALTER USER` 和同步更新容器配置，不能只改文件。

## 8. 备份 MySQL

在服务器 Bash 执行。该备份保存业务表结构和数据，**不包含** MySQL 账号、`.env`、站点或证书；这些另外保管。InnoDB 一致性快照期间不要改表。每天、每次更新和恢复前都要备份，定期在隔离环境恢复验证。将备份加密后保留异机副本，限制权限和保留期，不要放网站目录。

```bash
cd /opt/taskflow
(
  set -euo pipefail
  umask 077
  file="backups/taskflow-$(date +%Y%m%d-%H%M%S).sql.gz"
  test ! -e "$file" && test ! -e "$file.part" || exit 1
  docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction --quick --no-tablespaces --set-gtid-purged=OFF --default-character-set=utf8mb4 taskflow' | gzip -c > "$file.part"
  gzip -t "$file.part"
  mv "$file.part" "$file"
  sha256sum "$file" > "$file.sha256"
  echo "已备份：$file"
)
```

`-T` 禁止伪终端污染 SQL；单引号内变量在容器中展开。失败时 `.part` 不可用。除了上面第 6 节交互式登录，其他命令无需把密码抄到命令行。

## 9. 恢复：新卷验证，旧卷保留

恢复会替换**目标库**的同名表，不能直接指向正在使用的卷。安排停机，确认可靠的新鲜备份和磁盘容量，先记下旧卷名。用同一套已验证的镜像与配置，保留旧卷作回滚。以下命令在同一个 Bash 会话执行；用实际备份名替换示例。每一步失败立即停下。

```bash
cd /opt/taskflow
ls -lh backups
file=backups/taskflow-20261225-180000.sql.gz
sha256sum -c "$file.sha256"
gzip -t "$file"
grep '^MYSQL_VOLUME_NAME=' .env
docker volume ls
docker compose stop backend
```

停止写入后按第 8 节另做当前库备份，再执行：

```bash
docker compose stop mysql
cp -n .env ".env.before-restore-$(date +%Y%m%d-%H%M%S).local"
```

用编辑器只把 `.env` 的 `MYSQL_VOLUME_NAME` 改为未使用的新名，如 `taskflow_restore_20261225_1800`。确保当前 shell 没有导出同名变量。保留原来的 `.env` 副本，权限 600。创建新库后核对挂载名和 0 用户：

```bash
docker compose config --quiet
docker compose up -d --pull never --force-recreate --wait --wait-timeout 300 mysql
docker inspect "$(docker compose ps -q mysql)" --format '{{range .Mounts}}{{if eq .Destination "/var/lib/mysql"}}{{.Name}}{{end}}{{end}}'
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot taskflow -e "SELECT COUNT(*) FROM sys_user;"'
```

**只有挂载名是新卷、空库且备份确认无误才导入**。恢复时使用容器本地 root，因为业务账号没有 DDL 权限。

```bash
(set -eo pipefail; gzip -dc "$file" | docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot --default-character-set=utf8mb4 taskflow')
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot taskflow -e "SHOW TABLES; SELECT COUNT(*) FROM sys_user; SELECT COUNT(*) FROM task;"'
```

确认导入无报错、数量符合备份，再 `docker compose up -d --pull never --wait --wait-timeout 300`，登录抽检。若导入失败，不要启动写入；保持后端停止，将 `.env` 改回旧卷名，重复上面的 MySQL 强制重建和挂载名核查，再启动后端。新卷若已有写入，回滚前另外备份和核对差异。不要自动删除任一卷。

## 10. 更新与回滚后端

先备份并检查新版本是否需要独立数据库迁移。原初始化 SQL 不会迁移旧卷。若只更新后端，在本地仓库根目录执行：

```powershell
$tag = '1.0.1'
$image = "taskflow-backend:$tag"
docker buildx build --platform linux/amd64 --load -t $image .\backend
if ($LASTEXITCODE) { throw 'Build failed' }
docker image inspect $image --format '{{.Os}}/{{.Architecture}} {{.Size}}'
$tar = ".\delivery\taskflow-backend-$tag-amd64.tar"
if (Test-Path $tar) { throw 'Choose a new version' }
docker image save --platform linux/amd64 -o $tar $image
Get-FileHash $tar -Algorithm SHA256
```

将新 tar 单独上传到 `/opt/taskflow/incoming/`。在服务器比对哈希、加载，保留旧镜像。不要重新解压原配置、重建数据库或更换 MySQL 标签。

```bash
cd /opt/taskflow
sha256sum incoming/taskflow-backend-1.0.1-amd64.tar
docker image load -i incoming/taskflow-backend-1.0.1-amd64.tar
docker compose ps mysql
```

确认 MySQL 健康，手改 `.env` 中 `BACKEND_TAG=1.0.1`，再执行：

```bash
docker compose config --quiet
docker compose config --images
docker compose up -d --pull never --no-deps --force-recreate --wait --wait-timeout 300 backend
docker compose logs --tail=60 backend
docker compose ps
```

检查容器内健康、网页登录、读写。单实例更新有短暂中断。若新版本失败且数据库仍兼容，把 `BACKEND_TAG` 改回 `1.0.0`，重复这组命令。更新静态页面时先在新目录组合两份产物并验证，再由站点负责人切换专属站点根目录，保留上个版本，避免混用新旧资源。

## 11. 2 GB 主机的资源和排障

两容器分别限制 512 MiB 物理内存，合计约 1 GiB 上限，并非预留。Java 堆从 64 到 256 MiB，SerialGC、Tomcat 最大 24 线程、Hikari 1–5 连接，留余量给线程栈、元空间和直接内存。MySQL 缓冲池 128 MiB、最多 25 连接、关闭 performance_schema 以节省内存（诊断信息较少），binlog 过期 3 天；它不能替代备份。每个容器日志限制为 3 × 10 MB。保留服务器原有 1 GB Swap，不把它当可用内存预算；没有保证过载时不会抖动。Docker Desktop 的本机数字不能代替 ECS 压测。

```bash
free -h
swapon --show
vmstat 1 5
df -h / /www
docker stats --no-stream
docker compose ps -a
docker inspect "$(docker compose ps -aq backend)" --format 'OOM={{.State.OOMKilled}} exit={{.State.ExitCode}} limit={{.HostConfig.Memory}}'
docker inspect "$(docker compose ps -aq mysql)" --format '{{json .State.Health}}'
```

观察高峰和备份时的 `available`、交换、容器峰值和磁盘。若宝塔、FRP 或系统余量不足，先限制访问、停止非必要测试、考虑扩容，不能直接取消上限。确有余量再每次只调一个值，例如将后端 `mem_limit` 从 `512m` 到 `576m`，先不动 `-Xmx`；需要增加堆时仍预留至少约 200 MiB 给堆外。调整数据库内存时同时考虑缓冲池、连接数和临时表。修改 Compose 后 `docker compose config --quiet`；涉及 MySQL 的变更先备份、停后端、重建 MySQL 并等健康，再启动后端，不能只 `restart`。

| 现象 | 先检查 |
| --- | --- |
| `docker compose` 不存在、无法连接 daemon | 核实系统支持情况、插件和 `systemctl status docker`，不要改动 FRP/宝塔来解决 |
| `required variable ...`、JWT 小于 32 字节 | 当前目录、`.env` 是否为空、来源是否含多余路径；生成独立强密钥，不用开发值 |
| `no matching manifest`、`exec format error`、镜像不存在 | 检查 `uname -m`、`docker compose config --images`、`docker image inspect`；重新加载匹配标签 amd64 包 |
| MySQL unhealthy、表缺失、Access denied | 看日志、卷名、磁盘、两份 SQL 的文件路径和读取权限、SELinux、旧口令、授权；首次等待可延至 600 秒。不要反复导入或清卷 |
| 后端重启、连接失败 | 确认 `mysql` 健康、JDBC 主机不是 localhost、应用账号与卷口令一致、TLS 证书可用；查看 OOM 标志和日志 |
| 容器内健康失败或网站 502 | 先查容器内探针，再测宿主机回环是否返回 401，最后查站点错误日志、代理端口及 SELinux 审计。不要把 18080 改为公网监听 |
| H5 白屏、页面刷新进入 PC、JS 返回 HTML | 检查 `/h5/`、两份 index 层级、带 hash 的资源和冲突的宝塔伪静态规则；不要将 `/api/` 回退到首页 |
| 登录 403、CORS 错误或请求到了 localhost | 核实浏览器实际 Origin（协议、主机、端口）、Nginx Host、`.env` 来源、前端产物并重新构建；切 HTTPS 后更新来源和重建后端 |
| 时间相差 8 小时或连接太多 | 检查 `TZ=Asia/Shanghai`、JDBC 时区、库会话 `+08:00`，不要在同一小库并发跑多套集成测试；核查 Hikari 上限，避免盲目提高 `max_connections` |

验收以实际 ECS 环境为准：原服务无中断、仅 Nginx 对外、两容器 healthy、两端能登录和刷新、重启数据不丢、备份可恢复，再考虑正式开放。
