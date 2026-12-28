# TaskFlow 打包与交付说明

日期：2026-12-25。目标形态为 Spring Boot REST API + MySQL、独立 Vue 3 PC Web 前端（`frontend/`）、Uniapp 移动端 H5 / App（`mobile/`）；签名 APK / IPA 不在本次交付范围内。

## 从源码恢复环境

1. 安装 Java 17+、Maven 3.9+、Node.js 和 npm、MySQL 8.0.16+。PC 前端要求 Node.js 20.19+ 或 22.12+；本轮 PC 前端使用 Node 22 验证，后端与移动端使用 Java 21、MySQL 9.3、Node 22。
2. 在**空数据库环境**依次导入 `sql/schema.sql`、`sql/data.sql`。脚本固定库名 `taskflow`，已有开发库不要再次执行建表；本轮没有重置既有库。演示账号为 `demo/demo123`、`admin/admin123`。
3. 为开发账号配置 `taskflow.*` 的 SELECT、INSERT、UPDATE、DELETE 权限。在 `backend/config/` 复制 `application.example.properties` 为 `application.properties`，填写本机数据库密码；也可设置 Spring 数据源环境变量。真实配置不在源码包内。
4. 在 `backend/` 执行 `mvn spring-boot:run`，默认地址 `http://127.0.0.1:18080`。PC 前端在 `frontend/` 执行 `npm.cmd ci`、`npm.cmd run dev`，访问 `http://localhost:5173`；移动端在 `mobile/` 执行 `npm.cmd ci`（或 `npm.cmd install`）、`npm.cmd run dev:h5`，访问 `http://localhost:5174`。PC 与移动端可同时运行并连接同一后端；PowerShell 禁止执行 npm.ps1 时使用 npm.cmd，无需修改执行策略。
5. 若页面提示新接口 404，确认运行的是最新后端；不要把旧进程的结果当作当前源码结果。独立验证时可使用环境变量把后端换到空闲端口（如 `SERVER_PORT=18088`），并在 PC 的 `.env.local` 或移动端的 `VITE_API_BASE_URL` 中指向该端口。本轮在线联调使用当前后端与既有 18080 端口；测试账号均为临时账号并在结束后清理。

## 构建、产物与本轮结果

| 目标 | 命令（各自工程目录） | 本地产物 | 本轮结果 |
| --- | --- | --- | --- |
| 后端 | `mvn clean package`（`backend/`） | `backend/target/taskflow-server-0.1.0-SNAPSHOT.jar` | 57/57 测试通过，JAR 打包成功 |
| PC Web 交互与业务测试 | `npm test`（`frontend/`） | 临时构建与 Chrome 交互测试 | 12/12 通过；测试拦截 `/api/`，不写真实数据库 |
| PC Web 生产构建 | `npm run build`（`frontend/`） | `frontend/dist/` | 构建成功；默认按站点根路径请求 `/static/`、`/assets/`、`/api/` |
| PC 截图对比（可选） | `npm run compare`（`frontend/`） | `frontend/visual-results/` | 以 `mobile/dist/build/h5/` 为基线，390×844 与 1280×900 共 28 张整页截图对比通过（最大差异比例 0.41%）；`visual-results/` 不纳入源码 ZIP |
| PC + 移动端跨端联调 | `node tests/live.mjs`（`frontend/`，驱动 PC 与移动端 H5） | `frontend/visual-results/live/result.json` | 8/8 通过，0 错误、110 次请求；覆盖注册、跨端任务/日程/复盘/通知同步、偏好与昵称同步、管理员禁用测试账号后双端 401 清会话与恢复后重登 |
| 移动端 H5 / App 前端资源 | `npm test`、`npm run build:h5`、`npm run build:app`（`mobile/`） | `mobile/dist/build/h5/`、`mobile/dist/build/app/` | 47/47 测试通过；H5 与 App 资源构建成功；App 资源不是签名 APK/IPA |
| Android 基座调试 | HBuilderX 导入 `mobile/` → 运行到手机或模拟器 → Android App 基座 | HBuilderX 本地调试基座及 unpackage | 已在 MuMu Android 15 基座启动并完成登录、日程创建、执行、完成、事项复盘及通知验证（HBuilderX 5.39） |
| Android/iOS 发行包 | HBuilderX 发行 → 原生 App 云打包，按需配置 DCloud AppID、账号及签名证书 | HBuilderX 打包输出 | 未执行签名发行包构建，iOS 真机未验证 |

PC 前端测试与截图对比使用 `playwright-core` 驱动本机 Chrome，可通过 `CHROME_PATH` 指定浏览器；截图对比需要先构建移动端 H5（`mobile/dist/build/h5/`）作为基线，缺少基线时跳过。PC 前端生产构建需由 HTTP 静态服务器托管，使用 hash 路由；Vite 代理只在开发和预览时生效，部署到 HTTPS 站点时需用反向代理转发 `/api`，或在 `.env.local` 中配置 HTTPS 的 `VITE_API_BASE_URL` 后重新构建。

本机离线 Maven 验证命令为 `mvn -s C:/Users/lsx/.m2/settings.xml -o package`，仅适用于本机已有依赖缓存；其他机器按自身镜像和网络执行标准命令。后端测试需真实开发数据库，随机测试用户在用例结束后清理；移动端与 PC 前端的脚本测试主要使用固定数据或页面交互模拟，真实后端跨端验证使用临时账号并在结束后清理。

H5 发行目录需由 HTTP 静态服务器托管，使用 hash 路由；不要直接双击 index.html。移动端 API 地址在构建时确定，部署到 HTTPS 站点时使用可访问的 HTTPS API，并重新构建。

## 手机与模拟器连接

CLI 构建 App 时可先设置 `$env:VITE_API_BASE_URL='http://电脑局域网IP:18080/api'` 再执行 `npm.cmd run build:app`。该变量为构建时变量。HBuilderX 使用自身编译器时，应确认其环境变量已生效；也可在本地临时修改 `mobile/utils/request.js` 的地址，验证结束后恢复默认值（默认 `http://localhost:18080/api`）。

后端默认仅绑定 `127.0.0.1`。局域网手机测试需临时设置 `SERVER_ADDRESS=0.0.0.0` 并重启专用开发服务；手机与电脑应在同一局域网，端口可达。模拟器里的 localhost 指向模拟器本身；可通过已连接设备的 ADB reverse 将设备 18080 转发到电脑 18080，再使用 `http://127.0.0.1:18080/api`。优先使用 HTTPS 服务；开发基座的 HTTP 支持取决于原生网络配置，资源编译成功不能证明设备网络可用。

本轮 HBuilderX 5.39 与 MuMu Android 15 已完成基座验证。最初未检测到设备，使用 MuMu CLI 的 info 查到本机 ADB 端口 16384，以 HBuilderX 自带 adb connect 127.0.0.1:16384 连接后识别为 Redmi 23117RK66C；通过 adb reverse 将设备端口转发到本轮联调后端。App 完成专用账号登录、日程预填创建 app8check、开始执行、完成确认、2/2 日程统计、详情历史、事项复盘 app8review、通知和全部已读。截图见批次 8 记录。实体英文按键输入可用，模拟器粘贴/输入法首次出现格式错误，空表单重输后未复现。系统硬件返回键、设备分页边界与签名 APK 不计作本轮已验项目；H5/自动化已覆盖分页。

## 源码交付包

在项目根目录运行：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/New-Delivery.ps1
```

脚本在 `delivery/` 生成带时间戳的 ZIP，并重新打开归档核验必要文件及排除项。不会删除开发工作区中的依赖和验证产物。提交该干净源码 ZIP，而不是把整个开发目录直接压缩。

排除 `node_modules/`、`target/`、`dist/`、`unpackage/`、`.git/`、编辑器缓存、本机 config、环境变量文件、临时日志、`visual-results/` 及 Office 锁文件；保留 `package-lock.json`、示例配置、SQL、源码、文档、截图和 `docs/verification/batch8/*.txt` 验证证据。数据库账号密码和签名材料需由使用者自行配置。需要按课程命名时，将最终 ZIP 重命名为课程规定的姓名学号格式。

| 课程交付项 | 位置 |
| --- | --- |
| 后端源码 | `backend/`（归档内无 `target`） |
| PC Web 源码 | `frontend/`（归档内无 `node_modules`、`dist`、`visual-results`） |
| Uniapp 移动端源码 | `mobile/`（归档内无 `node_modules`、`unpackage`、`dist`） |
| 数据库脚本 | `sql/schema.sql`、`sql/data.sql` |
| 开发日志与 AI 使用记录 | `docs/TaskFlow-开发日志与AI使用记录.md`、`docs/学校要求/附录二-开发日志.xlsx`、`附录三-AI使用记录表.xlsx` |
| 测试记录与截图 | `docs/TaskFlow-批次8验收记录.md`、`docs/verification/batch8`、`.screenshots/batch8-*`；PC 验证在 `frontend/visual-results/`（工作区保留，ZIP 不包含） |
| 打包说明 | 本文（PC Web、H5、App 构建与设备连接） |
| P1～P5 阶段审查表 | `docs/阶段审查/P1.md` ～ `P5.md`、`docs/学校要求/附录一-阶段自查记录表（P1-P5）.xlsx` |

阶段审查表为根据现有资料整理的 AI 自查草稿，必须由学生本人复核；不代填人工审查结论或签名。

上述 ExecutionPolicy 参数仅用于本次脚本进程，不修改系统持久执行策略。
