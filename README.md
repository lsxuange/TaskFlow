# TaskFlow

TaskFlow 是一个个人任务规划与复盘管理应用，包含 Uniapp（Vue 3）移动端（H5 / App）、独立的 Vue 3 PC Web 前端，以及 Spring Boot REST API 和 MySQL 数据库。

## 功能

- 用户注册、登录、个人资料与密码管理。
- 任务创建、分类、优先级、状态流转及列表 / 看板视图。
- 日 / 周 / 月日程、未安排任务与任务改期。
- 到期提醒、通知中心、已读状态与提醒偏好设置。
- 每日复盘、事项复盘、关联任务与历史检索。
- 工作台、任务完成趋势、分类统计与复盘统计。
- 管理员用户查询、启用 / 禁用账号及平台统计。

## 技术栈

| 模块 | 技术 |
| --- | --- |
| 移动端 | Uniapp、Vue 3.4、Vite 5.2、Pinia、uni-ui、SCSS |
| PC 前端 | Vue 3.5、Vite 7、Vue Router、Pinia、Element Plus、Axios |
| 后端 | Java 17、Spring Boot 3.5.6、Spring Security、MyBatis-Plus、JWT |
| 数据库 | MySQL 8.0.16+ |
| 工具 | npm、Maven 3.9+、WebStorm / IntelliJ IDEA、HBuilderX（App 可选）、Chrome（PC 前端交互测试） |

## 项目结构

```text
TaskFlow/
├─ backend/                   # Spring Boot 后端与集成测试
├─ mobile/                    # Uniapp 移动端（H5 / App）
├─ frontend/                  # 独立 Vue 3 PC Web 前端
├─ sql/                       # 建表脚本与演示数据
├─ scripts/                   # 源码交付脚本
└─ .screenshots/              # 联调截图
```

## 本地启动

准备 JDK 17+、Maven 3.9+、MySQL 8.0.16+、Node.js 和 npm。PC 前端要求 Node.js 20.19+ 或 22.12+，已有验证记录使用 Node.js 22。

### 1. 获取项目

```powershell
git clone https://github.com/lsxuange/TaskFlow.git
cd TaskFlow
```

### 2. 初始化数据库

在空的开发数据库环境中，使用 MySQL 客户端依次执行 [sql/schema.sql](sql/schema.sql) 和 [sql/data.sql](sql/data.sql)。已有数据库请先确认现有表与数据，避免重复执行初始化脚本。

后端默认连接 `127.0.0.1:3306/taskflow`，用户名为 `taskflow_dev`。请创建对应数据库用户，并授予 `taskflow.*` 的 `SELECT`、`INSERT`、`UPDATE`、`DELETE` 权限，或使用下列环境变量指定自己的开发账号。

演示数据提供以下开发账号：

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 普通用户 | `demo` | `demo123` |
| 管理员 | `admin` | `admin123` |

### 3. 启动后端

从项目根目录打开 PowerShell：

```powershell
cd backend
Copy-Item config/application.example.properties config/application.properties
```

编辑 `config/application.properties`，将 `spring.datasource.password=CHANGE_ME` 改为自己的数据库密码。该文件已被 Git 忽略。随后启动：

```powershell
mvn spring-boot:run
```

也可以通过环境变量配置数据库连接：

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:3306/taskflow?connectionTimeZone=Asia/Shanghai'
$env:SPRING_DATASOURCE_USERNAME='taskflow_dev'
$env:SPRING_DATASOURCE_PASSWORD='YOUR_DATABASE_PASSWORD'
mvn spring-boot:run
```

后端默认地址为 `http://localhost:18080`，API 前缀为 `/api`。在 IntelliJ IDEA 中也可以运行 `TaskFlowApplication`，工作目录设为 `backend`，以便加载本地 `config/` 配置。

### 4. 启动移动端 H5

另开终端，从项目根目录执行：

```powershell
cd mobile
npm install
npm run dev:h5
```

打开 [http://localhost:5174](http://localhost:5174)。项目使用 `dev:h5` 脚本启动，未定义 `dev` 脚本。

如果提示 `Port 5174 is already in use`，可以停止已有开发服务，或指定空闲端口：

```powershell
npm run dev:h5 -- --port 5175
```

此时访问 [http://localhost:5175](http://localhost:5175)。配置启用了 `strictPort`，端口被占用时会直接报错，需要手动选择其他空闲端口。

### 5. 启动 PC 前端

另开终端，从项目根目录执行：

```powershell
cd frontend
npm ci
npm run dev
```

打开 [http://localhost:5173](http://localhost:5173)。PC 前端独立于 Uniapp，使用 Vue 3 + Element Plus；开发与预览服务把 `/api` 原样代理到 `http://localhost:18080`，因此需要先启动后端。移动端 H5 的 5174 端口可以同时使用。也可以在该目录执行 `npm run build` 后通过 `npm run preview` 预览生产构建。

### 6. 在 WebStorm 中启动移动端 H5

打开 **运行 → 编辑配置 → ＋ → npm**，配置如下：

| 配置项 | 值 |
| --- | --- |
| package.json | 项目中的 `mobile/package.json` |
| 命令（Command） | `run` |
| 脚本（Scripts） | `dev:h5` |
| 参数（Arguments） | `-- --port 5175` |
| Node / npm | 本机安装的 Node.js 和 npm |

保存后点击运行。启动命令应包含 npm 参数分隔符：

```text
npm.cmd run dev:h5 -- --port 5175
> node scripts/uni-cli.cjs --port 5175
```

如果输出变成 `node scripts/uni-cli.cjs 5175`，请将 Arguments 改为完整的 `-- --port 5175`。只填 `--port 5175` 会导致 npm 消耗 `--port`，前端继续使用默认端口。

## 前后端连接配置

移动端 H5 的 API 地址默认为 `http://localhost:18080/api`。需要连接其他后端端口时，在启动前端的同一个终端设置：

```powershell
$env:VITE_API_BASE_URL='http://localhost:18086/api'
npm run dev:h5 -- --port 5175
```

PC 前端开发时通过 `/api` 代理访问 `http://localhost:18080`；如需直连其他后端，在 `frontend/` 下创建 `.env.local`，写入例如 `VITE_API_BASE_URL=http://localhost:18086/api`，再重启 Vite 或重新构建。跨域直连时后端需允许相应来源。

WebStorm 中可在运行配置的环境变量里设置 `VITE_API_BASE_URL`。该变量在开发启动或构建时读取，修改后需要重启前端服务。

后端默认仅监听本机。App 真机需要使用电脑局域网 IP、显式配置 `SERVER_ADDRESS=0.0.0.0`，并确保设备与电脑网络可达。

## 构建与测试

移动端命令在 `mobile` 目录执行：

```powershell
npm test
npm run build:h5
```

H5 构建产物位于 `mobile/dist/build/h5/`。App 可通过 HBuilderX 导入 `mobile/` 运行，也提供 `npm run dev:app` 和 `npm run build:app` 脚本；生成 App 资源后仍需按对应平台流程打包。

PC 前端命令在 `frontend` 目录执行：

```powershell
npm test
npm run build
```

`npm test` 会先构建再使用 `playwright-core` 驱动本机 Chrome 执行交互测试，浏览器不在默认位置时可设置 `CHROME_PATH`。生产构建输出至 `frontend/dist/`。`npm run compare` 可选地将 PC 页面与 `mobile/dist/build/h5/` 基线截图对比，没有基线时跳过。

后端命令在 `backend` 目录执行：

```powershell
mvn test
mvn clean package
java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar
```

后端集成测试依赖已初始化且连接配置正确的 MySQL 开发数据库。历史批次 8 验收记录包含后端 57/57、移动端 47/47、H5 / App 资源构建及 Android 基座验证；这些是历史结果。

## 配置与实现范围

- 本地数据库密码文件、依赖、IDE 配置和构建产物已加入 `.gitignore`。
- 部署时通过 `TASKFLOW_JWT_SECRET` 配置不少于 32 字节的独立密钥；通过 `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS` 设置允许的前端来源。
- 除注册和登录外，后端接口需要 Bearer Token；管理员接口需要 `ADMIN` 角色。
- 退出及修改密码由客户端清除登录态，当前未实现服务端 Token 黑名单。
- 头像使用静态预设资源；小程序及签名 APK / IPA 不在当前已交付范围内。
- 移动端与 PC 前端独立维护，共用同一套后端接口契约。

## 文档

- [后端说明](backend/README.md)
- [移动端说明](mobile/README.md)
- [PC 前端说明](frontend/README.md)
- 需求、设计、接口与验收等详细文档保存在本地 `docs/` 目录，未纳入 Git 仓库。
