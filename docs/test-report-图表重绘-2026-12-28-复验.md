# 图表重绘返工定向复验报告（2026-12-28）

- 角色：测试验收（只读复验；未修改任何交付物，未 commit/push）
- 复验对象：
  - `docs/学校要求/软件工程综合实践-期末考试实验报告.docx`（Web）
  - `docs/学校要求/软件开发项目实训-期末考试实验报告.docx`（移动端）
  - `docs/学校要求/图表重绘/`（`src/`、`_build/`、`output/`、`manifest.md`、`backup/`）
- 上一轮报告：`docs/test-report-图表重绘-2026-12-28.md`（首验结论 **FAIL**，阻断项 D1）
- 本报告对应阶段：acceptance 返工后**定向复验**（复验文件：`docs/test-report-图表重绘-2026-12-28-复验.md`）

## 0. 结论

**PASS**（阻断项已关闭；全部返工项经独立复核通过；无新增阻断问题）

- 阻断项 D1（两张 ER 图 `user_setting` 端基数 `0..*` → 应为 `0..1`）已在 SVG/PDF/PNG 与两份 docx 内嵌媒体中关闭，其余 12 条基数、13 条外键/ON DELETE 与版式未变。
- 返工涉及的 3(a)、3(b)、4(b)、2(a)、2(b)、移动端图 4、PNG 归一化、`qa15.py` 断言、`manifest.md` 更新与 docx 重嵌入均通过；`qa15.py` 复跑 0 错 0 警且与交付 `_build/_qa15.json` 完全一致。
- 存在 5 项**非阻断残留**（R1–R5，见 §6），其中 R1（3(a)/3(b)/4(b) 个别条件/动作标签被分区框线或自身连线穿过字符，仍可辨认）与 R2（`partitions.py` 早退条件仍未生效，与 manifest 描述不符）建议后续打磨；均不影响本轮验收结论。

## 1. 交付物哈希与基线

| 项目 | 实测 sha256 | 大小 | mtime |
| --- | --- | --- | --- |
| Web docx | `d871758647ac1e43c1ced13bd73c4533248e5802cf3eacc7ac51b9ec5e9c65b8` | 5,066,389 B | 2026-12-28 11:40:03 |
| 移动端 docx | `ab0b63c018bb9cdd12627061a96f8c69b29017670a993aa48542b74fe5af89dc` | 4,217,758 B | 2026-12-28 11:40:03 |

与实现自报值**逐位一致**。阶段 4 前的备份哈希与 manifest §4.2 一致：`_build/docx_pre_stage4/web.docx` = `1cfccbcf…65239`、`mobile.docx` = `912297cb…7fec4`。

## 2. 阻断项 D1 关闭验证（ER 图 5：`user_setting` 端 0..1）

1. **SVG 基数统计**（独立脚本，`<g id="anno">` 文本）：Web 与移动端均为 `0..1`=5、`0..*`=12、`1`=9；`user_setting` 右缘基数文本位于 (184.68, 385.00)，值为 `0..1`（上一轮为 `0..*`）。
2. **与修复前基线逐行 diff**：`_build/docx_pre_stage4/*.docx` 内嵌 ER SVG 与交付 `output/*-fig5-er.svg` 的差异**仅有 2 行**（两张图一致）：E13 标签 `<text …>0..*</text>` → `0..1`，以及其白色遮罩 `<rect … width="15.23">` → `16.32`。即**其余 12 条基数、13 条外键关系标签（`user_id / CASCADE`×7、`task_id / SET NULL`×2、`task_id / CASCADE`×2、`category_id / SET NULL`、`notification_id / SET NULL`）、图例、页脚与全部坐标均未改动**。
3. **语义复核**：13 条关系的“父端 1 / 子端 0..* 或 0..1”按 `00-盘点与重绘方案.md` B5 逐条核对，E13 现为 `sys_user` 端 `1`、`user_setting` 端 `0..1`（依据 `UNIQUE KEY uk_setting_user (user_id)`），其余 12 条与 B5 一致。
4. **PDF**：`web-fig5-er.pdf` / `mobile-fig5-er.pdf` 文本抽取 `0..1`=5、`0..*`=12；单页 447×664 pt；位图 0 张；矢量 drawings 105/108。
5. **PNG 目视**：300 dpi 全图裁剪确认 `user_setting` 侧为 `0..1`，见 [web 裁剪](test-evidence/redraw2-2026-12-28-web-fig5-er-user_setting-0..1.png)、[mobile 裁剪](test-evidence/redraw2-2026-12-28-mobile-fig5-er-user_setting-0..1.png)。
6. **docx 内嵌媒体**：两份 docx 的 `word/media/*-fig5-er.{svg,png}` 与 `output/` **字节相等**（见 §4），即嵌入的已是修复版。
7. **断言固化**：`_build/qa15.py` 对两张 ER 图新增 `er_card` 检查（`0..1`≠5 或 `0..*`≠12 即报错），复跑结果 `{'0..1': 5, '0..*': 12}` 无报错。

**判定：D1 关闭。**

## 3. 返工项逐项验证

### 3.1 图 3(a) 任务状态活动图（Web / 移动端）

| 返工点 | 结果 | 证据 |
| --- | --- | --- |
| `b_status_d` 幂等返回路径 | 已画出：`@back b_status_d u_status label="[状态一致→返回当前任务]"`，正交回路位于两节点行下方；`b_status_d -> b_diff [label="[状态不同]"]` | `src/*-fig3a-task-activity.dot:19,77`；[全图](test-evidence/redraw2-2026-12-28-web-fig3a-full.png) |
| 判定条件文本 | `b_validate → u_fix [校验不通过]`、`→ b_save [校验通过]`；`b_status_d` 两出边均已标；`b_keep → b_ops [继续保留]`、右绕线 `[删除 / 完成]`；`b_dispatch → u_handle` 标签“写入通知” | 同上 dot 第 18、67、69、74、77、80 行；`@poly b_keep en right` |
| 分区框 | `@part 用户` 不含终止节点 `en`；后端分区含 `b_ops`；定时任务分区在画布内（`pad="0.035,0.02"`） | dot 第 20–22 行；SVG 无越界 |
| 移动端侧注 | `@sidebox` 侧注框存在，5 行文本无截断 | [mobile 3a 全图预览](test-evidence/redraw2-2026-12-28-mobile-fig3a-full.png) |
| 几何/字号 | 有效字号 8.08 pt（≥8）；显示高 22.75 cm（≤23）；无“边穿节点”、无边-边交叉；最小设计字号 8.5 pt | `_qa15.json`；独立几何脚本 |

说明：返回边标签被 `@part 用户` 右边框竖线穿过“返”字，见 §6 R1。

### 3.2 图 3(b) 复盘活动图（Web / 移动端）

| 返工点 | 结果 | 证据 |
| --- | --- | --- |
| 删除自环；`b_valid` 文案 | `b_valid` 为“校验通过？\n不通过：400 返回修改”，无自环 | `src/*-fig3b-review-activity.dot:30` |
| “不通过”回边 | `b_valid -> u_fill_d [xlabel="[不通过]", constraint=false]` 已画出 | dot:54；[Web 全图](test-evidence/redraw2-2026-12-28-web-fig3b-full.png)、[mobile 全图](test-evidence/redraw2-2026-12-28-mobile-fig3b-full.png) |
| 409 双分支 | `d_dup -> u_view [不冲突→保存成功]`、`d_dup -> u_conflict [冲突→409]`、`u_conflict -> u_view [打开已有复盘]` 均已画出 | dot:56–58（mobile 58–60） |
| 全部判定出边条件 | `d_type`→`[每日复盘]`/`[事项复盘]`，`b_has`→`[没有：填写]`/`[已有：打开详情]`，`b_valid`→`[校验通过]`/`[不通过]` | dot:49–54 等；文本抽取确认 7 个条件标签齐全 |
| 版式 | `ranksep=0.22`；web `pad="0.10,0.02"` / mobile `pad="0.06,0.02"`；`edge [fontsize=8.5]`、`@notefs 8.5` | dot:9,11 等 |
| 移动端侧注框 | `@sidebox 3.25 7.05 5.91 8.15` 4 行内容齐全 | dot:7；[预览](test-evidence/redraw2-2026-12-28-mobile-fig3b-full.png) |
| 几何/字号 | 有效字号 8.10/8.08 pt；显示高 20.92/21.31 cm；无“边穿节点”、无交叉；最小设计字号 8.5 pt | `_qa15.json`；独立几何脚本 |

说明：个别条件标签被分区框线或自身斜线穿过字符，见 §6 R1。

### 3.3 图 4(b) 核心服务类图（仅 Web）

- 依赖边实线开放箭头：`edge [fontsize=8.3, style=solid, arrowhead=open, penwidth=1.0]`；`TaskService→ReminderService`、`TaskService→TaskStore`、`ReviewService→TaskStore` 为实线开放箭头。
- 仅事件边虚线：`ReminderService -> TaskSaved [label="«publish»", style=dashed]`、`TaskSaved -> ReminderDispatchService [label="«listener»", style=dashed]`；SVG 中 `«publish»`/`«listener»` 各 1 处，旧版（pre-stage4）无此标注。
- `ReviewService.TYPES` 可见性由 `+` 改为 `-`：交付 SVG 为 `&#45; TYPES: Set&lt;String&gt;`（旧版为 `+ TYPES`）；`TaskService` 保留 `+ STATUSES、PRIORITIES: Set<String>`；右侧注记含“ReviewService.TYPES 用于字符串取值校验”。
- 有效字号 8.38 pt、显示高 22.25 cm、最小设计字号 8.3 pt；无交叉/穿节点。见 [Web 4(b) 全图](test-evidence/redraw2-2026-12-28-web-fig4b-full.png)。`«listener»` 左侧括号与虚线相接（§6 R1，可辨认）。

### 3.4 图 2(a) / 2(b) 用例图（Web / 移动端）

- 关联线无箭头：`actor -> U1…U11` 全部 `[arrowhead=none, constraint=false]`；图 2(b) `admin -> A1/A2/A3` 均为 `[arrowhead=none]`。
- 泛化保留：图 2(b) `admin -> user [arrowhead=empty, constraint=false]`（空心三角）。
- 复盘含删除：U10a/U10b 文本为“每日复盘\n填写、查看、编辑\n删除”“事项复盘\n填写、查看、编辑\n删除”（Web 与移动端一致）；`X -> U10b` 保持 `style=dashed, arrowhead=open` 且带 `«extend»\n[事项复盘\n选择关联任务时]` 标签。
- 图 2(b) 3 个椭圆（AD1–AD4 映射），注记三行完整；图 2(a) 椭圆用例 13 个（U1–U9、U10a、U10b、U11、X，Web 与移动端一致），文本 44/45，绘图元数与 manifest §4 一致。见 [Web 2(a)](test-evidence/redraw2-2026-12-28-web-fig2a-full.png)。

### 3.5 移动端图 4 页面跳转关系图（不改拓扑）

- 14 个页面节点 P0–P13（SVG 中页面标题节点 14 个）；4 个分区（登录区/管理区/TabBar 一级页区/业务二级页区）；文本总数 77（与 manifest 一致）。
- 标签修正均已生效（SVG 文本检索命中）：P8 自环“日期冲突确认后 redirectTo”“（id=已有复盘）”；“任务列表打开 id”“日程打开 id”替代重复的“打开任务 id”；P6 说明含“点列表项或弹层「查看任务」（有 taskId）”；P6 路径为 `/pages/notification/list`。
- 图例首行改为“图例　实线箭头 navigateTo；粗实线 switchTab；点划线 reLaunch 与 401；双线 redirectTo；虚线 拦截。”，图例共 **10 行**（SVG 自“图例”起共 10 个文本），无越界/重叠；无 `<image>`、无越界文字。见 [移动端图 4 全图](test-evidence/redraw2-2026-12-28-mobile-fig4-full.png)。

### 3.6 全量输出格式归一化（独立扫描 15 张，不依赖 qa15）

| 检查 | 结果 |
| --- | --- |
| `output/` 文件数 | 45（15×svg/pdf/png），无多余子目录 |
| SVG | 15/15 无 `<image>`；无渐变/滤镜/圆角；颜色仅 `#000000`/`#FFFFFF`/`none`；字体仅 `Microsoft YaHei`；最小字号 8.3–8.5 pt |
| PDF | 15/15 单页；页面尺寸与 SVG 画布一致（±0.01 pt）；`get_images()`=0（0 位图）；字体全部嵌入；文本非空 |
| PNG | 15/15 颜色类型 2（RGB 真彩，无 alpha）；pHYs=300×300 dpi；四边中点与角点纯白（0 非白像素）；像素宽高与 300 dpi 理论值偏差 ≤4 px（由 PDF 栅格化的含 1 px 白边 +1 px） |
| 全局约束 | 显示宽 15.2 cm（≤15.5）；`output/` 自然宽均 ≤16.05 cm；显示高 6.82–22.80 cm（≤23）；有效字号 8.00–8.56 pt（≥8） |

### 3.7 `qa15.py` 复跑

- 在只读条件下复跑（输出重定向到临时目录，未覆盖交付 `_build/_qa15.json`，未生成 `__pycache__`）：`SUMMARY figures=15 errors=0 warnings=0 -> PASS`，退出码 0；与交付 `_build/_qa15.json` 解析结果**完全相等**。
- 源码已含 ER 基数断言（`c1 != 5 or c2 != 12` 报错），并检查 SVG `<image>`/渐变/滤镜/颜色、PDF drawings/text、PNG RGB/四边纯白/300 dpi、显示高 ≤23、有效字号 ≥8、PNG 宽与 300 dpi 匹配（超差为 warn）。

### 3.8 复现命令与产物可复现性（临时目录副本执行，未改交付）

在 `%TEMP%/repro2` 的副本中按 manifest §3 复现 4 张代表图并对比交付 `output/`：

| 复现对象 | SVG | PNG | PDF |
| --- | --- | --- | --- |
| `build.py web-fig2a-user-usecase` | 字节相同 | 字节相同 | 仅 `/CreationDate` 元数据不同；文本、drawings(30)、字体、100 dpi 栅格逐像素相同 |
| `partitions.py web-fig3b-review-activity` | 字节相同 | 字节相同 | 同上（drawings 58、字体名一致） |
| `partitions.py web-fig4b-core-services` | 字节相同 | 字节相同 | 同上（drawings 44） |
| `gen5.py && er_route.py web-fig5-er` | 字节相同 | 字节相同 | 同上（drawings 105） |

即 SVG/PNG 确定性可复现；PDF 差异仅为 Graphviz 写入的创建时间戳。

## 4. docx 核验（独立于 `verify_web.py` / `verify_mobile.py`）

| 检查 | Web | 移动端 |
| --- | --- | --- |
| `zipfile.testzip()` | None（无坏包） | None |
| 条目数 | 47 | 35 |
| 关系数 / 悬空关系 | 30 / 0（含 `../customXml/item1.xml` 规范化后正常） | 26 / 0 |
| `[Content_Types].xml` | `svg`→`image/svg+xml`、`png`→`image/png` 已声明 | 同左 |
| 绘图对象（inline） | 14（8 设计图 + 6 截图 image6–image11，截图仅 PNG 无 svg） | 13（7 设计图 + 6 截图，含 image7.jpg / image10.jpg） |
| 设计图媒体 vs `output/` | 每张 `png` 与 `svg` 均**字节相等** | 同左 |
| 显示尺寸 | 宽 15.20 cm；高 22.53 / 21.88 / 6.82 / 22.75 / 20.92 / 22.80 / 22.25 / 22.58 cm | 宽 15.20 cm；高 22.51 / 22.25 / 6.82 / 22.75 / 21.31 / 22.65 / 22.58 cm |
| `wp:extent` / `a:xfrm/a:ext` / `cy` | 比例 1.00000；`a:xfrm` 与 extent 一致；`cy` 最大 8,208,000 EMU（22.80 cm ≤ 23） | 比例 1.00000；一致；最大 8,189,881 EMU（22.75 cm） |
| 与 pre-stage4 备份对比 | 正文段落文本、表格文本**完全相等**；非媒体部件仅 `word/document.xml` 变化（即 extent/cy）；媒体变化 13 个（图 1 仅 PNG；2a/2b/3a/3b/4b/5 的 PNG+SVG；4a 不变） | 段落/表格文本完全相等；仅 `word/document.xml` 变化；媒体变化 13 个（图 1 仅 PNG；2a/2b/3a/3b/4/5 PNG+SVG） |
| 样式/编号/主题/settings | 与 pre-stage4 相同 | 与 pre-stage4 相同 |

**结论**：题注、正文引用、封面、字数、测试口径（57 个 `@Test`）与截图未受返工影响（正文 XML 文本零差异）；设计图媒体与 `output/` 字节一致且双嵌（PNG 预览 + SVG 矢量）；extent 与画布比例严格一致，均在 15.2×23 cm 约束内。

## 5. 边界与仓库状态

- `git rev-parse HEAD` = `6117ab7`（2026-12-27 14:55 的提交，本轮无新提交；reflog 无新条目；stash 0 条）→ **无 commit/push**。
- `git status --short`：9 个已修改文件 + 5 个未跟踪项（`.paras_full.txt`、`.report_dump.txt`、`.tables_dump.txt`、`.tmp_chart_test/`、`.tmp_report_media/`），与首验记录完全一致，均为既有项，返工阶段未新增/改动。
- 今日（12-28）在 `docs/学校要求/` 下变更的文件仅：`manifest.md`、两份报告 docx、`图表重绘/` 内的 `src/`、`_build/`、`output/`；`软件工程综合实践-期末考试要求.docx` 等只读要求文件 mtime 仍为 12-14，未动。
- 项目其他目录今日变更文件仅有本验收人上一轮写出的 `docs/test-report-图表重绘-2026-12-28.md` 与 3 张首验证据图；无 backend/frontend/mobile 源码、无 DB/日志文件改动。
- 备份未动：`backup/src/{web,mobile}-report-original.docx`（12-27 23:05，哈希 `4cf2f347…`/`d3d83502…`）、`_build/docx_pre_stage4/`（12-28 10:43/10:53，哈希与 manifest 一致）。

## 6. 残留问题（均非阻断）

**R1｜个别标签被分隔框线/自身连线穿过字符（3(a)、3(b) Web+移动端，4(b) 轻微）**
- 成因：`partitions.py` 将 `<g id="anno">`（含分区框、注记框、@back/@poly 线）注入在 Graphviz 主组之后，分区边框画在 Graphviz 边标签/节点标签之上；另 `[不冲突→保存成功]` 被自身斜线穿过。
- 实例（均肉眼可辨认，不遮断语义）：
  - 3(a)：`[校验不通过]` 被分区框竖线穿过“校”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3a-validate-label-line.png)）；`写入通知` 被两条竖线穿过“写/入”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3a-write-notify-line.png)）；回边标签 `[状态一致→返回当前任务]` 被用户分区右框线穿过“返”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3a-back-label-line.png)；移动端同源同类）。
  - 3(b)：`[已有：打开详情]` 被后端分区右框线穿过“打”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3b-open-detail-line.png)）；`[冲突→409]` 被竖线穿过“9”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3b-conflict409-line.png)）；`[不冲突→保存成功]` 被自身斜线穿过“不”（[裁剪](test-evidence/redraw2-2026-12-28-web-fig3b-save-ok-line.png)）；`[不通过]`、`[校验通过]`、`[每日复盘]`、`打开已有复盘`、`[没有：填写]` 存在线/箭头触及括号或笔画；移动端同类（[裁剪](test-evidence/redraw2-2026-12-28-mobile-fig3b-labels-lines.png)）。
  - 4(b)：`«listener»` 的 `«` 与虚线相接（[裁剪](test-evidence/redraw2-2026-12-28-web-fig4b-listener-touch.png)）。
- 说明：全部标签文字完整可读，无越界、无截断、无相互重叠，字号未减；不影响内容正确性与验收结论。
- 建议（可选打磨）：给 `@back`/`@poly` 及回边标签加白色底遮罩（与 ER 图 `cv.label` 一致）或先画 anno 框线再画标签；`[不冲突→保存成功]` 标签向斜线外侧偏移 0.08–0.1 in。

**R2｜`_build/partitions.py` 早退条件仍未生效，与 manifest 描述不符（潜在缺陷，不影响当前交付）**
- `partitions.py:136`：`if not parts and not notes and not polys and not sideboxes and not backs: return`，其中 `notes` 为 dict（`{'LEFT': [], 'MID': [], 'RIGHT': []}`）恒为真，`not notes` 恒为假 → 早退永不触发。
- 实测（临时副本执行 `python _build/partitions.py web-fig2b-admin-usecase`）：仍注入空 `<g id="anno">`，SVG 4456→4476 B，PNG 变为 1786×802（交付为 `build.py` 直出的 1782×801）。
- 影响：仅当误对有指令图的之外调用 `partitions.py` 时触发；manifest §3 复现命令已改用 `build.py` 构建图 1、2(a)、2(b)，当前 `output/` 与 docx 不受影响。manifest §2.11/§3“无指令图现在直接返回，不再被改写”表述不准确。
- 建议最小修复：改为 `if not parts and not any(notes.values()) and not polys and not sideboxes and not backs: return`。

**R3｜manifest §2 第 4 条文案小不一致**
- 同一条目先写“状态一致”幂等返回路径与 `[状态一致→返回当前任务]`，后又写“`b_status_d` 出边 `[状态相同]/[状态不同]`”；图中实际为 `[状态一致→返回当前任务]` 与 `[状态不同]`。属文档笔误，建议统一为“状态一致”。

**R4｜D5 逐图高度偏差（已在 manifest §4.1 书面记录）**
- 15 张中仅 web/mobile 图 2(b)（6.82 cm）达到 D5 逐行目标；其余 13 张超出逐行目标 +0.58～+12.53 cm（如 3(a) 22.75 vs ≤22、4(a) 22.80 vs ≤18、图 1 22.53/22.51）。
- 但全局约束全部满足：显示宽 15.2 cm ≤15.5、显示高 ≤22.80 cm ≤23、有效字号 8.00–8.56 pt ≥8、无截断；偏差原因为不缩小字号硬塞、不删减内容、不拆图（避免改图号与正文引用）。
- **判定：可接受**（质量优先于排版建议值；如后续论文排版需要更矮，可在不改字号前提下压缩注记/行距，或接受拆图并同步改正文引用，另行决策）。

**R5｜`_build/` 下存在实现期遗留的临时预览文件（如 `_prev_*.png`、`_v_*.png`、`_review_prev/`、`_mt*.pdf` 等）**
- 属实现过程草稿，不影响产物与复现命令（复现只依赖 `.py`、`src/` 与 `merged/`），建议交付归档前清理。

## 7. 验证限制（如实说明）

1. **无 MS Word / WPS / LibreOffice**：无法实机打开两份 docx 渲染核对版面（分页、图在页面中的实际缩放、字体回退）。已用 `zipfile` 完整性、`python-docx` 重开与文本/表格比对、OOXML 关系/Content_Types/媒体字节/extent 比例解析，以及 SVG/PDF/PNG 独立检查替代。
2. **SVG 矢量字体依赖**：SVG 以 `font-family="Microsoft YaHei"` 引用系统字体，未内嵌；在无微软雅黑的系统上 Word 会回退替换字体，字宽可能不同（图中标签/边标签间距基于雅黑度量）；PDF 内嵌了 Microsoft YaHei 子集与直接嵌入字体，PNG 为位图，均不受影响。
3. **PNG 仅作预览与兼容兜底**：正文验收以矢量为主；PNG 300 dpi 与媒体字节一致已核。
4. **PDF 创建时间戳**：Graphviz 每次生成 PDF 的 `/CreationDate` 不同，属正常非确定性元数据，正文/矢量/字体/栅格已比对一致。
5. **活体 UI 与数据层**：本次范围为文档/图表产物，不涉及应用运行态；未启动服务、未触碰数据库。

## 8. 证据文件索引

| 文件 | 说明 |
| --- | --- |
| [redraw2-2026-12-28-web-fig5-er-user_setting-0..1.png](test-evidence/redraw2-2026-12-28-web-fig5-er-user_setting-0..1.png) | Web ER 图 `user_setting` 侧基数 `0..1`（300 dpi 裁剪） |
| [redraw2-2026-12-28-mobile-fig5-er-user_setting-0..1.png](test-evidence/redraw2-2026-12-28-mobile-fig5-er-user_setting-0..1.png) | 移动端 ER 图 `user_setting` 侧基数 `0..1` |
| [redraw2-2026-12-28-web-fig3a-full.png](test-evidence/redraw2-2026-12-28-web-fig3a-full.png) | 返工后 Web 3(a) 全图预览（含回边、右绕线、注记） |
| [redraw2-2026-12-28-web-fig3b-full.png](test-evidence/redraw2-2026-12-28-web-fig3b-full.png) | 返工后 Web 3(b) 全图预览（含 409 双分支、不通过回边） |
| [redraw2-2026-12-28-mobile-fig3b-full.png](test-evidence/redraw2-2026-12-28-mobile-fig3b-full.png) | 返工后移动端 3(b) 全图预览（含侧注框） |
| [redraw2-2026-12-28-mobile-fig4-full.png](test-evidence/redraw2-2026-12-28-mobile-fig4-full.png) | 移动端图 4 全图预览（14 页、4 分区、10 行图例） |
| [redraw2-2026-12-28-web-fig2a-full.png](test-evidence/redraw2-2026-12-28-web-fig2a-full.png) | 返工后 Web 2(a) 全图预览 |
| [redraw2-2026-12-28-web-fig4b-full.png](test-evidence/redraw2-2026-12-28-web-fig4b-full.png) | 返工后 Web 4(b) 全图预览 |
| [redraw2-2026-12-28-web-fig3a-validate-label-line.png](test-evidence/redraw2-2026-12-28-web-fig3a-validate-label-line.png) | R1：`[校验不通过]` 被分区框竖线穿过“校” |
| [redraw2-2026-12-28-web-fig3a-write-notify-line.png](test-evidence/redraw2-2026-12-28-web-fig3a-write-notify-line.png) | R1：`写入通知` 被两条分区框竖线穿过 |
| [redraw2-2026-12-28-web-fig3a-back-label-line.png](test-evidence/redraw2-2026-12-28-web-fig3a-back-label-line.png) | R1：回边标签 `[状态一致→返回当前任务]` 被用户分区右框线穿过“返” |
| [redraw2-2026-12-28-web-fig3b-open-detail-line.png](test-evidence/redraw2-2026-12-28-web-fig3b-open-detail-line.png) | R1：`[已有：打开详情]` 被后端分区右框线穿过“打” |
| [redraw2-2026-12-28-web-fig3b-conflict409-line.png](test-evidence/redraw2-2026-12-28-web-fig3b-conflict409-line.png) | R1：`[冲突→409]` 被竖线穿过“9” |
| [redraw2-2026-12-28-web-fig3b-save-ok-line.png](test-evidence/redraw2-2026-12-28-web-fig3b-save-ok-line.png) | R1：`[不冲突→保存成功]` 被自身斜线穿过“不” |
| [redraw2-2026-12-28-mobile-fig3b-labels-lines.png](test-evidence/redraw2-2026-12-28-mobile-fig3b-labels-lines.png) | R1：移动端 3(b) 标签与框线/斜线相交 |
| [redraw2-2026-12-28-web-fig4b-listener-touch.png](test-evidence/redraw2-2026-12-28-web-fig4b-listener-touch.png) | R1：4(b) `«listener»` 与虚线相接 |

> 首验证据仍在 `test-evidence/redraw-2026-12-28-*.png`，首验报告为 `docs/test-report-图表重绘-2026-12-28.md`；`docs/test-report.md`（2026-12-27 管理员端阶段报告）未被改动。
