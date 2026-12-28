# 批次 8 验收记录与前七批复查

日期：2026-12-22（2026-12-25 补充 PC 前端与跨端联调）。状态：代码自查、全量自动化、H5 两条闭环、Android 模拟器基座核心闭环、独立 PC 前端实现与跨端联调及源码交付整理完成。本文是 Codex 实施与自查记录，人工审查/签名由本人完成。签名 APK/IPA 不属于本轮已完成项。

## 2026-12-25 PC 前端补充验收

原任务前七批及移动端验证基于 Uniapp 工程，相关记录与原始日志保留作移动端历史证据。2026-12-25 新增独立 PC 前端工程 `frontend/`（Vue 3.5 + Vite 7 + Element Plus + Pinia + Vue Router + Axios），不依赖 Uniapp、HBuilderX 或移动端产物；移动端继续使用 `mobile/`，后端使用 `backend/`。

| 检查 | 最终结果 | 证据 |
| --- | --- | --- |
| PC 前端自动化测试 | `npm test` 12/12，0 失败 | `frontend/` 执行记录 |
| PC 前端构建 | `npm run build` 通过，输出 `frontend/dist/` | `frontend/dist/` |
| PC 页面实现 | 14 页 P0～P13、17 个组件、10 个 API 模块；1280×900 与 390×844 响应式检查 | [PC 前端说明](../frontend/README.md) |
| 与移动端 H5 基线截图对比 | 28 张截图对比通过，最大差异比例 0.41% | `frontend/visual-results/`（仅作基线参考，不纳入源码交付） |
| PC 与移动端真实后端联调 | 8/8 场景通过，110 次请求、0 错误；覆盖注册、任务同步、开始/完成、复盘编辑、通知已读、每日/事项复盘、昵称/默认视图/任务标题同步、管理员禁用后双端 401 与恢复重登 | `frontend/visual-results/live/result.json` |

联调仅使用临时测试账号与数据，结束后已清理，未改动既有 demo/admin 账号和数据。本轮验证作用域：PC 端已验证注册、登录、任务、日程、复盘、通知、管理员与跨端同步；移动端 H5 两闭环与 Android 基座验证仍以上文记录为准，硬件返回键、设备分页边界、签名 APK/IPA 与 iOS 真机未验。

## 批次 1～7 复查

| 批次 | 对照范围 | 本轮复查证据与结论 |
| --- | --- | --- |
| 1 | 认证、资料、请求封装、登录态 | Auth 8 项；本轮真实注册/登录/退出、普通用户和 ADMIN 入口；请求会话隔离保留 |
| 2 | 分类、任务、PATCH、状态历史、提醒同步 | Task 10 项；闭环测试验证分类删除置空、任务删除保留复盘/通知；H5/App 创建及执行/完成确认 |
| 3 | 查询、日程、计划日期、任务关联复盘 | Schedule 7 项；H5 未安排→今日→完成、真实双向复盘入口；App 今日预填、2/2 完成统计 |
| 4 | 工作台、通知、提醒分发 | Batch4 9 项；H5 与 App 保存今日任务产生提醒，完成产生通知，全部已读及工作台计数刷新 |
| 5 | 每日/事项复盘、唯一性与关联 | Review 8 项；新增跨模块测试覆盖每日冲突 409；H5 两类复盘、当天参考、摘要和关联跳转；App 事项复盘创建 |
| 6 | 统计、设置、默认视图 | Batch6 7 项；H5 当前版本统计真实数值及默认看板；检查上海时区、补零、设置锁顺序 |
| 7 | AD1～AD4、独立两页、昵称/分类 | Batch7 6 项、前端专项 14 项；当前版本真实 ADMIN 两入口、用户列表、自身保护和平台统计；普通用户无管理员入口 |

后端基线合计 55 项，本轮新增 Batch8JourneyIntegrationTest 2 项，最终 package 执行 57/57。对任务事务→提交后提醒→通知→复盘→统计，以及设置→每日复盘→工作台摘要增加跨模块回归。所有集成测试临时账号由测试自身清理。

## 发现与处理

1. 根目录无 .gitignore，而 README 宣称本机数据库配置已忽略：补齐忽略规则、数据库示例配置；源码打包采用 config 白名单，排除本机真实配置。
2. 实际使用的 uni-ui 只有 4 种，未达到学校至少 5 种：通知分页提示接入已有依赖 uni-load-more。现为 uni-icons、uni-popup、uni-datetime-picker、uni-segmented-control、uni-load-more，共 5 种；未新增依赖。
3. 原 18080 后端缺少统计/设置接口，真实页面 404。未终止既有进程；将本轮 JAR 独立运行在 18088、前端在 5178 后，统计/设置/管理员页面全部正常。结论为运行版本不一致，启动说明已补充。
4. 后端默认仅 loopback，手机无法直接用局域网 IP 连接；文档补充临时 SERVER_ADDRESS、API 构建变量和 ADB reverse 方案，未改变默认监听范围。
5. 历史证据散在 target/dist：本轮日志复制到 docs/verification/batch8/*.txt，避免交付清理时丢失；补齐五份阶段审查草稿、打包说明和可重复源码归档脚本。
6. 模拟器粘贴/首次混合输入后，界面账号看似正常但格式校验失败。热更新空表单后使用英文实体按键输入同一账号通过，登录成功。临时仅账号码点诊断已移除，没有修改账号规则或放宽校验；不将未定位输入法现象描述为已修复代码缺陷。

## 自动化与构建

| 检查 | 最终结果 | 归档证据 |
| --- | --- | --- |
| 后端离线 mvn package | 57/57；0 失败、0 错误、0 跳过；JAR 打包成功 | verification/batch8/server-package.txt |
| 新增跨模块旅程专项 | 2/2 | verification/batch8/server-journeys.txt |
| 前端 npm.cmd test | 47/47；0 失败 | verification/batch8/frontend-tests.txt |
| npm.cmd run build:h5 | DONE Build complete | verification/batch8/h5-build.txt |
| npm.cmd run build:app | DONE Build complete；App 前端资源 | verification/batch8/app-resource-build.txt |
| HBuilderX 5.39 Android 基座 | 编译、连接、同步及启动成功，实际设备核心流程通过 | .screenshots/batch8-app-*.png |

构建后端未使用 skipTests。前端最后移除诊断日志后重新运行全量测试和两端构建。源码归档排除 target/node_modules/dist/unpackage/.hbuilderx、本机配置与临时日志；开发工作区保留运行环境，交付 ZIP 为清理后的源码副本。

## H5 390×844 实际流程

用户授权本地注册 tf8ui1222 及 demo/admin 联调。创建 tf8ui1222 后完成：注册回填→登录→创建高优先级任务→日程未安排→安排今天→开始执行→确认完成→详情三条历史→新建关联事项复盘→任务详情摘要→复盘详情→工作台 100%→两类通知→全部已读→未读空态→每日复盘四组当天参考→保存→工作台摘要→当前版设置保存默认看板→任务三列→统计六区块。H5 阶段该账号任务 1、完成 1、每日/事项复盘各 1；统计截图与数值一致。

当前版 ADMIN 个人中心显示两个独立入口；用户列表 4 人且自身不能禁用；平台统计用户 4/正常 4/禁用 0、任务 5、复盘 4。截图对应 App 新增数据之前的时点，非最终全库数。未修改 admin/demo/xuange 的业务数据、角色和账号状态。新版浏览器 error 日志为空。

证据：[工作台](../.screenshots/batch8-workbench.jpg)、[事项复盘](../.screenshots/batch8-task-review.jpg)、[未读清零](../.screenshots/batch8-notifications-read.jpg)、[个人统计](../.screenshots/batch8-statistics.jpg)、[用户管理](../.screenshots/batch8-admin-users.jpg)、[平台统计](../.screenshots/batch8-admin-statistics.jpg)。旧服务 404 证据保留为 batch8-stale-server.jpg。

## Android 实际流程

本机 HBuilderX 5.39、MuMu Android 15，ADB 返回 Redmi 23117RK66C（127.0.0.1:16384）。MuMu CLI info 查得端口后连接；设备 18080 reverse 到电脑当前 JAR 18088，未改应用默认 API 配置。HBuilderX 控制台观察到编译成功、手机连接、同步成功、应用已启动。

基座初始已有 xuange 会话，未编辑其业务数据，执行退出确认回登录。以 tf8ui1222/test123 登录成功，工作台同步 H5 任务和 100% 完成率；日程同步 1/1；日程新建预填今天的 app8check→保存后 1/2→执行确认→完成确认→2/2；详情有完成时间和三条历史；由详情创建 app8review、经验总结 done，保存返回显示关联复盘。工作台今日完成 2、完成率 100%、未读 2；通知页出现 app8check 今日提醒与完成通知，全部已读后圆点变灰。列表滚动、编辑页固定保存按钮及底部 Tab 可见，页面返回栈正常。

截图：[设备日程](../.screenshots/batch8-app-schedule.png)、[设备关联复盘](../.screenshots/batch8-app-review.png)、[设备通知](../.screenshots/batch8-app-notifications.png)。本轮为模拟器基座验证，不是物理手机、签名 APK 或 iOS 验证。设备分页边界、系统硬件返回键和设备统计页未逐项复测，H5 与自动化的结果不能冒充设备实测。

## 数据与交付边界

- 专用账号 tf8ui1222 留作复测，累计两项已完成任务、每日复盘 1 条、事项复盘 2 条及相应通知；测试数据没有混入演示账号。未对专用账号执行无确认的永久删除。
- 既有服务 18080/5174 保留。当前版独立 18088/5178 为本轮联调服务，设备 ADB reverse 在断开设备后失效，可按打包说明重建。
- 当前目录没有 Git 元数据，无法报告 git diff/提交；未创建虚构提交。
- 干净库重建沿用批次 0 的历史验证，本轮未重置现有 taskflow 数据库。
- 五份阶段表按学校格式内容整理为 Markdown 自查草稿，未伪造历史日期、人工审查或签名。最终提交前由本人核对理解并签署。
- 构建发行 APK/IPA 需要 DCloud 账号/AppID/证书配置，未执行云上传、签名或发布。
