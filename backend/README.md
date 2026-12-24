# TaskFlow 后端

使用 Java 17+、Maven、Spring Boot 3、Spring Security、JWT（JJWT）、BCrypt、MyBatis-Plus 和 MySQL 8.0.16+。默认服务地址为 `127.0.0.1:18080`，默认数据库为 `127.0.0.1:3306/taskflow`，开发账号为 `taskflow_dev`。已完成 A1~A6、C1~C4、T1~T11、S1~S4，以及 `/api/admin/**` 的 `ADMIN` 权限拦截。

## 启动

1. 在空的开发环境中，使用有建库权限的账号依次执行 [schema.sql](../sql/schema.sql) 和 [data.sql](../sql/data.sql)。已有库可直接使用。为开发账号授予 `taskflow.*` 上的 `SELECT`、`INSERT`、`UPDATE`、`DELETE` 权限。
2. 从 `taskflow-server` 目录启动。数据库密码可由环境变量 `SPRING_DATASOURCE_PASSWORD` 注入，或写入本机 `config/application.properties` 的 `spring.datasource.password`。该文件已加入 `.gitignore`。其他连接信息可通过 `SPRING_DATASOURCE_URL` 和 `SPRING_DATASOURCE_USERNAME` 覆盖。

   ```powershell
   mvn spring-boot:run
   ```

3. 登录获取 Token 后调用健康检查确认数据库连接（除注册、登录外，其余接口均需携带 `Authorization: Bearer <token>`；`/api/admin/**` 需 `ADMIN` 角色）。

   ```powershell
   curl.exe -X POST http://127.0.0.1:18080/api/auth/login -H "Content-Type: application/json" -d "{\"username\":\"demo\",\"password\":\"demo123\"}"
   curl.exe http://127.0.0.1:18080/api/health -H "Authorization: Bearer <token>"
   ```

   ```json
   {"code":200,"message":"success","data":{"database":"UP"}}
   ```

启动时会执行 `SELECT 1`。运行期间健康检查也会查询数据库，连接不可用时返回 HTTP 503。数据库会话使用 UTC+08:00，JVM 和 Jackson 使用 `Asia/Shanghai`。

## 认证配置

- JWT 使用 HS256，默认有效期 7 天（604800 秒）。生产或共享环境请通过 `TASKFLOW_JWT_SECRET` 设置不少于 32 字节的密钥，通过 `TASKFLOW_JWT_EXPIRATION_SECONDS` 覆盖有效期。
- 密码使用 Spring Security `BCryptPasswordEncoder`（默认工作因子 10）。
- CORS 默认允许任意来源模式，支持 `GET/POST/PUT/PATCH/DELETE/OPTIONS` 与全部请求头；可通过 `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS`（逗号分隔）收紧来源。
- 认证过滤器每次请求都会查询 `sys_user`，校验用户存在且 `status = 1`；被禁用账号的已有 Token 返回 401，登录时禁用账号返回 403。退出与改密按决议 #3 不维护服务端 Token 黑名单。
- 个人资料头像仅接受 `/static/...` 下不超过 255 字符的静态预设图片路径（`png/jpg/jpeg/gif/webp/svg`）；`avatar = null` 清空头像，不提供上传接口。

## 测试

```powershell
mvn test
```

回归测试位于 `src/test/java/com/taskflow/AuthControllerIntegrationTest.java`，使用 MockMvc 与本地开发库，覆盖 A1~A6、JWT 失效/篡改/过期、禁用账号已有 Token、管理员权限与 CORS 预检。测试会创建随机前缀的临时用户，并在每个用例结束后按用户 ID 清理，因此运行前需要完成数据库初始化并配置好数据源；仅打包时可使用 `mvn -DskipTests package`。

另有 `TaskControllerIntegrationTest`（10 个）、`ScheduleControllerIntegrationTest`（7 个）及 `Batch4IntegrationTest`（9 个），合计 34 个测试。覆盖日程、任务、关联复盘、四类提醒实际发送、扫描及并发幂等、通知写入与任务事务回滚、设置和账号状态、通知隔离与已读、工作台去重和日期边界。测试扫描只对临时用户实际发送，避免改动共享开发库的其他用户数据。

批次 4 接通 T8 等任务写入后的提醒发送、每天上海时间 08:00 扫描、N1～N5 与 D1。发送使用独立事务并锁定任务行；SENT 记录不重发，失败保留 PENDING，重试仍遵守提醒日期规则。复盘写入／详情留批次 5。复用现有表和索引，无迁移脚本。真实浏览器验收状态见[批次 4 验收记录](../docs/TaskFlow-批次4验收记录.md)。

## 批次 6：统计与个人设置

- 新增 ST1～ST4 与设置 P1/P2，均限定当前登录用户。统计按上海时区计算，ISO 周年／周一开始、趋势补零、四优先级固定输出；最近复盘复用摘要规则并稳定排序。
- 设置 PATCH 仅接受五个已知字段，拒绝 null 和错误类型；在同一事务内更新设置并取消关闭类型的 PENDING 提醒。总开关覆盖 CUSTOM，SENT 及历史通知保留；开启不触发恢复或补发。
- 提醒相关任务写入和发送采用设置行→任务行→提醒行锁顺序；设置写入采用设置行→提醒行，避免与任务／扫描互相倒置。DONE 回退和完成通知沿用既有规则。
- 新增 `Batch6IntegrationTest` 7 项，全部后端回归合计 49/49；真实页面联调及数据清理见[批次 6 验收记录](../docs/TaskFlow-批次6验收记录.md)。当前已完成复盘写入、统计和设置，管理员模块留批次 7。

## 打包与运行

```powershell
mvn clean package
java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar
```

## 批次 7 管理员模块

新增 AD1～AD4：`GET /api/admin/users`、`GET /api/admin/users/{id}`、`PATCH /api/admin/users/{id}/status`、`GET /api/admin/statistics`，均要求 ADMIN。列表分页、账号/昵称查询、状态筛选、公开资料与全平台统计已实现；状态更新拒绝自禁，禁用后旧 Token 后续请求返回 401。无迁移、无新增依赖。后端全量 55/55（含新增 Batch7IntegrationTest 6 项）通过。详见[批次 7 验收记录](../docs/TaskFlow-批次7验收记录.md)。

## 批次 8 最终验证

当前全部 A/C/T/S/N/R/D/ST/P/AD 接口已实现。`mvn package` 全量 57/57 测试通过并生成可执行 JAR，新增 Batch8JourneyIntegrationTest 两条跨模块旅程。配置示例为 config/application.example.properties。后端默认仅监听 127.0.0.1，手机局域网测试需临时设置 SERVER_ADDRESS；本轮 Android 使用 ADB reverse 连接当前版 18088 服务。详见[打包说明](../docs/TaskFlow-打包与交付说明.md)与[批次 8](../docs/TaskFlow-批次8验收记录.md)。
