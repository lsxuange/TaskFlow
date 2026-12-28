# TaskFlow 后端

使用 Java 17+、Maven、Spring Boot 3.5.6、Spring Security、JWT（JJWT 0.12.6）、BCrypt、MyBatis-Plus 和 MySQL 8.0.16+。默认服务地址为 `127.0.0.1:18080`，默认数据库为 `127.0.0.1:3306/taskflow`，开发账号为 `taskflow_dev`。A1~A6、C1~C4、T1~T11、S1~S4、N1~N5、D1、R1~R7、ST1~ST4、P1~P2、AD1~AD4 共 48 个接口均已实现，供 PC 前端和移动端共用同一套接口契约。

## 启动

1. 在空的开发环境中，使用有建库权限的账号依次执行 [schema.sql](../sql/schema.sql) 和 [data.sql](../sql/data.sql)。已有库可直接使用。为开发账号授予 `taskflow.*` 上的 `SELECT`、`INSERT`、`UPDATE`、`DELETE` 权限。
2. 从 `backend` 目录启动。首次启动前可复制 `config/application.example.properties` 为 `config/application.properties` 并填写本机数据库密码；也可通过环境变量 `SPRING_DATASOURCE_PASSWORD` 注入，其他连接信息可通过 `SPRING_DATASOURCE_URL` 和 `SPRING_DATASOURCE_USERNAME` 覆盖。本机配置文件已加入 `.gitignore`。

   ```powershell
   mvn spring-boot:run
   ```

   在 IntelliJ IDEA 中运行 `TaskFlowApplication` 时，将工作目录设为 `backend`，以便加载本地 `config/` 配置。

3. 登录获取 Token 后调用健康检查确认数据库连接（除注册、登录外，其余接口均需携带 `Authorization: Bearer <token>`；`/api/admin/**` 需 `ADMIN` 角色）。

   ```powershell
   curl.exe -X POST http://127.0.0.1:18080/api/auth/login -H "Content-Type: application/json" -d "{\"username\":\"demo\",\"password\":\"demo123\"}"
   curl.exe http://127.0.0.1:18080/api/health -H "Authorization: Bearer <token>"
   ```

   ```json
   {"code":200,"message":"success","data":{"database":"UP"}}
   ```

启动时会执行 `SELECT 1`。运行期间健康检查也会查询数据库，连接不可用时返回 HTTP 503。数据库会话使用 UTC+08:00，JVM 和 Jackson 使用 `Asia/Shanghai`。提醒扫描每日上海时间 08:00 执行，任务保存和状态变更后的即时发送在事务提交后独立执行。

## 认证与配置

- JWT 使用 HS256，默认有效期 7 天（604800 秒）。生产或共享环境请通过 `TASKFLOW_JWT_SECRET` 设置不少于 32 字节的独立密钥，通过 `TASKFLOW_JWT_EXPIRATION_SECONDS` 覆盖有效期。
- 密码使用 Spring Security `BCryptPasswordEncoder`（默认工作因子 10）。
- CORS 默认允许任意来源模式，支持 `GET/POST/PUT/PATCH/DELETE/OPTIONS` 与全部请求头；可通过 `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS`（逗号分隔）收紧来源。
- 认证过滤器每次请求都会查询 `sys_user`，校验用户存在且 `status = 1`；被禁用账号的已有 Token 返回 401，登录时禁用账号返回 403。退出与改密按决议 #3 不维护服务端 Token 黑名单。
- 个人资料头像仅接受 `/static/...` 下不超过 255 字符的静态预设图片路径（`png/jpg/jpeg/gif/webp/svg`）；`avatar = null` 清空头像，不提供上传接口。
- 默认仅监听本机回环地址，支持本机 PC 前端与移动端 H5 开发联调。局域网手机测试时临时设置 `SERVER_ADDRESS=0.0.0.0`，并保证设备可访问本机 18080。

## 测试

```powershell
mvn test
```

回归测试位于 `src/test/java/com/taskflow/`，使用 MockMvc 与本地开发库，共 57 项：认证 8 项（`AuthControllerIntegrationTest`）、任务 10 项（`TaskControllerIntegrationTest`）、日程 7 项（`ScheduleControllerIntegrationTest`）、工作台提醒与通知 9 项（`Batch4IntegrationTest`）、复盘 8 项（`ReviewControllerIntegrationTest`）、统计与设置 7 项（`Batch6IntegrationTest`）、管理员 6 项（`Batch7IntegrationTest`）、跨模块旅程 2 项（`Batch8JourneyIntegrationTest`）。覆盖认证、任务、日程、提醒发送与并发幂等、通知、复盘、统计、设置、管理员与跨模块流程。

测试会创建随机前缀的临时用户，并在每个用例结束后按用户 ID 清理，因此运行前需要完成数据库初始化并配置好数据源；测试扫描只对临时用户实际发送，避免改动共享开发库中的其他用户数据。仅打包时可使用 `mvn -DskipTests package`。

## 打包与运行

```powershell
mvn clean package
java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar
```

配置示例为 `config/application.example.properties`。PC 前端默认将 `/api` 代理到 `http://localhost:18080`，移动端 H5 默认直连 `http://localhost:18080/api`；部署到 HTTPS 站点或真机局域网时需重新配置前端 API 地址和允许来源。

## 相关文档

- [根 README](../README.md)
- [接口契约文档](../docs/TaskFlow-接口契约文档.md)
- [数据库设计草案](../docs/TaskFlow-数据库设计草案.md)
- [打包与交付说明](../docs/TaskFlow-打包与交付说明.md)
- [批次 8 验收记录](../docs/TaskFlow-批次8验收记录.md)
