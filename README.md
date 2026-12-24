# TaskFlow

TaskFlow 是一个个人任务规划与复盘管理应用，使用 Uniapp（Vue 3）构建 H5 / App 前端，Spring Boot 提供 REST API，MySQL 存储业务数据。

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
| 前端 | Uniapp、Vue 3.4、Vite 5.2、Pinia、uni-ui、SCSS |
| 后端 | Java 17、Spring Boot 3.5.6、Spring Security、MyBatis-Plus、JWT |
| 数据库 | MySQL 8.0.16+ |
| 工具 | npm、Maven 3.9+、WebStorm / IntelliJ IDEA、HBuilderX（App 可选） |

## 项目结构

```text
TaskFlow/
├─ taskflow-app/              # Uniapp 前端
│  ├─ api/                   # API 请求封装
│  ├─ components/            # 通用组件
│  ├─ pages/                 # 业务页面
│  ├─ store/                 # Pinia 状态管理
│  └─ vite.config.js         # H5 开发服务配置
├─ taskflow-server/           # Spring Boot 后端与集成测试
├─ sql/                       # 建表脚本与演示数据
├─ docs/                      # 需求、设计、接口与验收记录
├─ .screenshots/              # 联调截图
└─ scripts/                   # 源码交付脚本
```

## 本地启动

准备 JDK 17+、Maven 3.9+、MySQL 8.0.16+、Node.js 18+ 和 npm。已有验证记录使用 Node.js 22。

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
cd taskflow-server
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

后端默认地址为 `http://localhost:18080`，API 前缀为 `/api`。在 IntelliJ IDEA 中也可以运行 `TaskFlowApplication`，工作目录设为 `taskflow-server`，以便加载本地 `config/` 配置。

### 4. 启动前端 H5

另开终端，从项目根目录执行：

```powershell
cd taskflow-app
npm install
npm run dev:h5
```

打开 [http://localhost:5174](http://localhost:5174)。项目使用 `dev:h5` 脚本启动，未定义 `dev` 脚本。

如果提示 `Port 5174 is already in use`，可以停止已有开发服务，或指定空闲端口：

```powershell
npm run dev:h5 -- --port 5175
```

此时访问 [http://localhost:5175](http://localhost:5175)。配置启用了 `strictPort`，端口被占用时会直接报错，需要手动选择其他空闲端口。

### 5. 在 WebStorm 中启动

打开 **运行 → 编辑配置 → ＋ → npm**，配置如下：

| 配置项 | 值 |
| --- | --- |
| package.json | 项目中的 `taskflow-app/package.json` |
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

前端 API 地址默认为 `http://localhost:18080/api`。需要连接其他后端端口时，在启动前端的同一个终端设置：

```powershell
$env:VITE_API_BASE_URL='http://localhost:18086/api'
npm run dev:h5 -- --port 5175
```

WebStorm 中可在运行配置的环境变量里设置 `VITE_API_BASE_URL`。该变量在开发启动或构建时读取，修改后需要重启前端服务。

后端默认仅监听本机。App 真机需要使用电脑局域网 IP、显式配置 `SERVER_ADDRESS=0.0.0.0`，并确保设备与电脑网络可达。App 构建和模拟器连接方式见[打包与交付说明](docs/TaskFlow-打包与交付说明.md)。

## 构建与测试

前端命令在 `taskflow-app` 目录执行：

```powershell
npm test
npm run build:h5
```

H5 构建产物位于 `dist/build/h5/`。App 可通过 HBuilderX 导入 `taskflow-app/` 运行，也提供 `npm run dev:app` 和 `npm run build:app` 脚本；生成 App 资源后仍需按对应平台流程打包。

后端命令在 `taskflow-server` 目录执行：

```powershell
mvn test
mvn clean package
java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar
```

后端集成测试依赖已初始化且连接配置正确的 MySQL 开发数据库。历史批次 8 验收记录包含后端 57/57、前端 47/47、H5 / App 资源构建及 Android 基座验证；详情见[验收记录](docs/TaskFlow-批次8验收记录.md)，这些是历史结果。

## 配置与实现范围

- 本地数据库密码文件、依赖、IDE 配置和构建产物已加入 `.gitignore`。
- 部署时通过 `TASKFLOW_JWT_SECRET` 配置不少于 32 字节的独立密钥；通过 `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS` 设置允许的前端来源。
- 除注册和登录外，后端接口需要 Bearer Token；管理员接口需要 `ADMIN` 角色。
- 退出及修改密码由客户端清除登录态，当前未实现服务端 Token 黑名单。
- 头像使用静态预设资源；小程序及签名 APK / IPA 不在当前已交付范围内。

## 文档

- [文档导读](docs/README.md)
- [需求规格说明书](docs/TaskFlow-需求规格说明书.md)
- [架构设计](docs/TaskFlow-架构设计文档.md)
- [数据库设计](docs/TaskFlow-数据库设计草案.md)
- [接口契约](docs/TaskFlow-接口契约文档.md)
- [页面与交互设计](docs/TaskFlow-移动端页面与交互设计说明.md)
- [开发日志与 AI 使用记录](docs/TaskFlow-开发日志与AI使用记录.md)
- [后端说明](taskflow-server/README.md) · [前端说明](taskflow-app/README.md)
- [打包与交付说明](docs/TaskFlow-打包与交付说明.md)
