# TaskFlow 两份期末考试实验报告与图表重绘 · 独立验收报告

- 验收角色：测试验收（Test Engineer），stageId: acceptance
- 验收日期：2026-12-28
- 验收对象：工作区 `E:\project\TaskFlow`（HEAD `6117ab7`，`docs/` 被 `.gitignore` 忽略，未提交；工作树其余 9 个已改 + 5 个未跟踪条目与方案 §0.5 一致）
  - `docs/学校要求/软件工程综合实践-期末考试实验报告.docx`（Web 端，下称 Web 报告）
  - `docs/学校要求/软件开发项目实训-期末考试实验报告.docx`（移动端，下称移动端报告）
  - `docs/学校要求/图表重绘/`：`src/`（15 个 DOT + `common.dot`）、`output/`（15 子图 × svg/pdf/png）、`manifest.md`、`backup/`、`00-盘点与重绘方案.md`
  - `docs/学校要求/图表重绘/_build/web_changes.md`、`_build/mobile_changes.md`
- 验收方式：只读核验（临时脚本只写系统临时目录 `%TEMP%\accept`、`%TEMP%\repro`）。未修改任何交付物，未 commit / push。因本阶段只读边界，未覆盖已有的 `docs/test-report.md`（2026-12-27 管理员端第一阶段报告），本报告另存为本文件；证据目录 `docs/test-evidence/` 新增 3 张裁剪图（文件名前缀 `redraw-2026-12-28-`）。
- **验收结论：FAIL（1 项阻断缺陷）**——Web 与移动端 图 5 数据库 ER 图中 `user_setting` 端基数画为 `0..*`，应为 `0..1`（方案 B5 第 13 行、`sql/schema.sql` 的 `UNIQUE KEY uk_setting_user (user_id)`），且该图（PNG+SVG）已嵌入两份 docx。其余 9 项与第 2 项中 ER 以外内容均通过或有非阻断观察项。

## 0. 阻断缺陷（判 FAIL 的唯一原因）

**D1　图 5 ER 图 `user_setting` 基数错误（Web + 移动端，SVG/PDF/PNG 及 docx 内嵌媒体）**

- 位置：`docs/学校要求/图表重绘/_build/er_route.py` 第 221–225 行，E13 路由（`user_setting.user_id → sys_user.id`）：

  ```python
  # E13
  yset = yf('user_setting', 1)
  routes.append(([(L('sys_user'), 8.10), (3.88, 8.10), (3.88, yset), (R('user_setting'), yset)],
                 'user_id / CASCADE', (2.65, 3.73),
                 [((4.03, 8.14), '1'), ((2.565, 3.875), '0..*')]))   # ← '0..*' 应为 '0..1'
  ```
- 观察结果：`output/web-fig5-er.{svg,pdf,png}` 与 `output/mobile-fig5-er.{svg,pdf,png}` 中 `user_setting` 右侧标注 `0..*`（应为 `0..1`）；两份 docx 的 `word/media/web-fig5-er.{png,svg}`、`word/media/mobile-fig5-er.{png,svg}` 与 `output/` 字节一致，即错误已进入交付报告。
  - SVG 文本统计（web/mobile 两张相同）：关系标签 13 条（`user_id / CASCADE`×7、`task_id / SET NULL`×2、`task_id / CASCADE`×2、`category_id / SET NULL`×1、`notification_id / SET NULL`×1，全部正确）；基数标签共 26 个：`1`×9、`0..1`×4、`0..*`×13。按 B5 应为 `0..1`×5、`0..*`×12。
  - 证据截图（`output/web-fig5-er.png` 下段裁剪，`user_setting` 右侧可见 `0..*`）：[web-fig5-er-user_setting-card.png](test-evidence/redraw-2026-12-28-web-fig5-er-user_setting-card.png)；移动端同位置：[mobile-fig5-er-user_setting-card.png](test-evidence/redraw-2026-12-28-mobile-fig5-er-user_setting-card.png)。
- 判定依据：`sql/schema.sql` 中 `user_setting.user_id` 为 `UNIQUE KEY uk_setting_user (user_id)`，一个用户 0 或 1 条设置；方案 B5 第 13 行明确 `user_setting 0..1`，并强调“user_setting 与 sys_user 是 1 对 0..1”。同一张图的图例也写“唯一键（5 个）：… user_setting(user_id)”，图内自相矛盾。
- 为何未被自动检查拦住：`_build/qa15.py` 只检查尺寸、字号、颜色、矢量/位图等，不校验 ER 基数语义。

**最小修复建议**

1. `docs/学校要求/图表重绘/_build/er_route.py` 第 225 行（E13 cards 第 2 项）：`((2.565, 3.875), '0..*')` → `((2.565, 3.875), '0..1')`；同时在第 340 行附近（对照 B5 的注释）确认无其他 E13 描述。
2. 在 `docs/学校要求/图表重绘/` 下重新生成两张 ER 图：
   ```
   PYTHONUTF8=1 python _build/er_route.py web-fig5-er mobile-fig5-er
   PYTHONUTF8=1 python _build/qa15.py > _build/_qa15.json
   ```
   （`gen5.py` 只生成 DOT，不产生 E13 文本，无需重跑；重跑也无副作用。）画布尺寸不变（`neato -n` 固定布局），`user_setting` 侧标注变短，图中 `0..1`×5、`0..*`×12。
3. 更新两份 docx 中对应媒体（保持现有部件名与关系，不新增图片段）：Web 报告替换 `word/media/web-fig5-er.png` 与 `word/media/web-fig5-er.svg`；移动端报告替换 `word/media/mobile-fig5-er.png` 与 `word/media/mobile-fig5-er.svg`。
4. 回归：核对两张 ER 图 SVG 文本 `0..1` 计数 = 5、`0..*` = 12；核对两份 docx 中该媒体与新 `output/` 字节一致、`qa15` 结果仍为 0 错 0 警。

## 1. 十项验收标准逐项结果

| # | 标准 | 结果 | 要点 |
| --- | --- | --- | --- |
| 1 | 视觉规范（白底黑线、矢量 SVG/PDF、PNG 300dpi、三格式一致） | 通过 | 15 张 SVG 0 个 `<image>`、颜色仅 `#000000/#FFFFFF/none`、无渐变/滤镜/圆角/阴影；15 张 PDF 单页、`get_images()==0`、页面尺寸=S画布、`get_text()` 非空；PNG 像素按 300dpi（偏差≤2px），四角及最外圈纯白 |
| 2 | 制图规范与语义正确（UML/ER 符号、连线、基数、按源码抽查） | **失败** | ER 13 条外键/ON DELETE/8 表字段/5 唯一键/daily_key/图例均正确；**基数 E13 `user_setting` 错为 `0..*`**（其余 12 条正确）。用例、活动、类、架构、页面跳转抽查通过 |
| 3 | 版式（不交叉、不压线、不重叠、不截断、无大块空白；字号≥8pt；宽 15.0–15.5cm、高≤23cm） | 基本通过（非阻断） | 15 张自然宽 15.06–15.95 cm、15.2 cm 显示高 6.82–22.80 cm、有效字号 8.00–8.56 pt；未见文字越界/截断/节点压线；3(b) 两图有 2–3 处斜线交叉（见 O1） |
| 4 | 风格统一、图内不重复标题 | 通过 | 统一 `common.dot` 样式（雅黑、8.3/8.5pt、黑线白底）；图内无图题，题注仅在 docx |
| 5 | 图号、题注、正文引用、后续编号不变、子题注格式、表号、截图不变 | 通过 | Web：图 1、2(a)、2(b)、3(a)、3(b)、4(a)、4(b)、5、6–16，表 1–9；移动端：图 1、2(a)、2(b)、3(a)、3(b)、4、5、6–16，表 1–11；子题注与主图题注同为居中 Normal、全角空格、同字号；正文引用（图 2(a)…图 5）一致；图 6–11 截图及图 12–16“待补充”题注未动 |
| 6 | docx 结构（python-docx 重开、zip 健康、rels/Content_Types/media 一致、svgBlip→SVG 回退 blip→PNG、封面、段落格式） | 通过 | 两份 docx `testzip()` 为 None、python-docx 正常打开；styles/numbering/settings/theme/docProps/sectPr 与 `backup/src/` 原件一致；8/7 张设计图每个 blip 均有 `asvg:svgBlip` 且指向同名 SVG，截图无 svgBlip；内联尺寸 15.20 cm × 对应显示高（CM 换算误差 0） |
| 7 | 语言规范 R1–R8、字数（目的≤200、心得/展望≤300）、标点/空格 | 通过 | 两份报告新增/改写字句抽检符合 R1–R8；目的、心得、展望字数在限内；中英文/数字间空格与标点符合改动说明 |
| 8 | 事实一致（57/57、16/16、44/48、47/47、8/8、110 请求 0 错 4 个预期 401、移动端覆盖表述）与 B8 裁定落实 | 通过 | 两份报告数字与改动说明及口径一致；B8 八项裁定（跨用户 404/403 语义、HTTP/JSON、移动端 ER 去掉数据流框、7 个核心服务、3 分区 + 即时派发、管理总览不算用例、etc.）均在图文落实；未新增未经证实的测试结论；旧表述已删 |
| 9 | 图表源与导出完整（15 DOT + 15×3 + manifest；SVG/PDF 同尺寸；PDF 无位图；PNG 白底 300dpi；DOT 可复现且与输出一致） | 基本通过（非阻断） | 15/15 子图齐备；临时目录副本重跑：15/15 SVG 与 PNG 字节一致、15/15 PDF 仅 CreationDate 元数据不同（内容抽取一致）；`qa15` 复跑与交付 `_qa15.json` 相等。见 O2/O3/O4/O6 |
| 10 | 边界（只改两份 docx 与本目录新文件；源码/sql/DB/BMAD 未动；既有文件与备份未删；未 commit/push；无脏临时文件） | 通过 | git 状态与方案 §0.5 一致（9 改 + 5 未跟踪均为既有）；`backup/src/` 两份原件完整；`_build/` 内临时件在图表重绘目录内且有 manifest 说明；HEAD 未变，无提交 |

## 2. 关键证据明细

### 2.1 第 1 项 视觉规范

- `output/*.svg`：15 张均含 `<text>`（10–223 个）、无 `<image>`、无 `linearGradient/radialGradient/filter`、无 `rx/ry`、颜色集合 ⊆ `{#000000,#FFFFFF,none}`、`font-family="Microsoft YaHei"`、最小设计字号 8.3–8.5 pt。
- `output/*.pdf`：15 张均单页；`page.get_images(full=True)` 全为 0；`page.get_drawings()` 15–111 个矢量图元；页面尺寸与 SVG 画布差 < 0.05 pt（统一 `-Gmargin=0`）。PDF 体积 0.0–23.1 MB 来自嵌入的 Microsoft YaHei 字体程序（`get_fonts()` 含 `MicrosoftYaHei`/`MicrosoftYaHei-Bold` 子集），非位图。
- `output/*.png`：像素宽与 自然宽÷2.54×300 偏差 ≤ 2 px；四角与最外一圈全为 (255,255,255)。

### 2.2 第 2 项 语义抽查（除 D1 外全部通过）

- **ER**：8 表字段/类型/标记与 `sql/schema.sql` 一致（`web-fig5-er.dot` 字段逐项核对）；13 条外键标签与 ON DELETE 全部正确（见 §0 统计）；5 个唯一键、`daily_key` STORED 生成列（DAILY 取 `review_date`、TASK 取 NULL）、Service 层校验（每日复盘 `task_id` 为空、关联任务须为本人任务、重复 409）图例正确；移动端仅 `task`/`task_reminder`/`sys_notification` 加虚线框，图例写明“与 Web 端共用同一数据库”，无数据流框（B8-3）。
- **用例图**：Web/移动端 2(a) 11 组普通用户用例，`«extend»` 仅用于“关联个人任务”（虚线开箭头，条件 `[事项复盘 选择关联任务时]`），无 `«include»`；2(b) 管理员 3 组用例 + 空心三角泛化（`admin -> user [arrowhead=empty]`），管理总览不作为用例（AD1–AD4 注记说明）。
- **活动图**：3(a) 三分区（用户 / 后端系统 / 定时任务）+ 即时派发与定时扫描两条派发路径；3(b) 每日复盘与事项复盘两条流、`b_valid` 菱形、`d_dup` 唯一键冲突判定，文字标注“不通过：400 返回修改”。
- **类图**：4(a) 3 实体 + 5 record，字段与类型按 `entity/`、`vo/` 源码一致（213 个核对项一致）；4(b) 7 个服务类 + `TaskSaved`，方法签名按 `service/*`、`mapper/TaskStore.java` 源码一致；`ReviewService.TYPES` 存在（可见性差异见 O5）。
- **架构图**：Web 图 1 的 12 个 Controller、ReminderService/ReminderDispatchService、15 页面 / 19 组件 / 10 api 模块 / 2 store 与 `backend/src/main/java`、`frontend/src` 一致；移动端图 1 的 14 页面、5 tabBar、13 组件、10 api、`utils/request.js`、`utils/admin.js`、store 与 `mobile/pages.json` 等一致；后端 49 个映射（48 业务 + `GET /api/health`）与 SecurityConfig `hasRole("ADMIN")` 一致。
- **移动端 图 4 页面跳转**：14 页节点、31 条走线覆盖 28 条跳转/拦截/冲突关系；P8（复盘编辑）冲突 `uni.redirectTo` 到已有复盘 `review/edit?id=…`、保存后 `backFromReview`（栈深 >1 navigateBack，否则 switchTab 到 `review/list`）、P9 详情可编辑、P6 路由 `/pages/notification/list`（按源码，非方案 B6 写法，manifest §2.1 已记录）、401 清空 token 并 `reLaunch` 登录页、`checkAdmin` 非管理员 switchTab `/pages/user/index` 均与源码一致。

### 2.3 第 3 项 尺寸/字号（`_build/_qa15.json` + 复跑一致）

| 项 | 交付值 | 阈值 |
| --- | --- | --- |
| 自然宽 | 15.06–15.95 cm | 15.0–15.5 cm（图上为 ≤16.0 的脚本阈值，最大 15.95 cm 仍在上限内） |
| 15.2 cm 显示高 | 6.82–22.80 cm | ≤ 23 cm |
| 有效字号 | 8.00–8.56 pt | ≥ 8 pt（web/mobile 图 5 恰 8.00 pt） |

说明：`build.py`/`partitions.py` 的硬阈值是 16.05 cm / 23.0 cm / 8.0 pt，实测最大值 15.95 cm / 22.80 cm / 8.00 pt，均在更严格的验收阈值内。

### 2.4 第 5 项 题注与正文

- 两份 docx 题注段落：Web 29 条（表 1–9、图 1、2(a)、2(b)、3(a)、3(b)、4(a)、4(b)、5、6–16），移动端 23 条（表 1–11、图 1、2(a)、2(b)、3(a)、3(b)、4、5、6–16）。子题注（2(a)/2(b)/3(a)/3(b)/4(a)/4(b)）与主图题注同为 Normal 样式、居中、`图 N(b)\u3000…` 全角空格分隔，字体字号一致。
- 正文引用（如“图 3(a) 是任务执行活动图…”“图 4(a)…”）与图号一致；图 6–11 为原有界面截图（无 svgBlip），图 12–16“待补充”占位题注保留。

### 2.5 第 6 项 docx 包结构

- Web：132 段 / 19 表 / 1 节 / 14 个 inline；移动端：116 段 / 22 表 / 1 节 / 13 个 inline。`[Content_Types].xml` 已声明 png/svg 默认类型；媒体部件 = 设计图（png+svg 成对）+ 原有截图；每个设计图 blip 的 `a:extLst/…/asvg:svgBlip` 指向同名 SVG，r:embed/r:link 与 rels 一致；封面表、节属性与 `backup/src/` 原件一致。
- 每个设计图的 `wp:extent` = 15.20 cm 宽 × manifest §4 显示高（如 web 图 1：15.20×22.53 cm；web 图 2(b)：15.20×6.82 cm），与 PNG/SVG 纵横比一致。

### 2.6 第 9 项 可复现性

- 在 `%TEMP%\repro\redraw`（`src/`、`_build/` 与交付字节一致）按 manifest 命令重跑全部 15 图：SVG 15/15 字节相同、PNG 15/15 字节相同、PDF 15/15 仅 `CreationDate` 不同（`get_text()`/`get_drawings()` 计数与页面尺寸一致）。`qa15.py` 复跑结果与交付 `_build/_qa15.json` 逐元素相等（去除路径/字节/字体列表键）。
- 说明：图 1、2(a)、2(b)（web/mobile 共 6 张）的交付 SVG 由 `build.py` 直接输出（无 `<g id="anno">`，PNG 无 pHYs，见 O4），复现命令见 O3。

### 2.7 第 8 项 事实一致性

- 两份报告数字与口径：后端 57/57（现行源码 57 个 `@Test`，管理员改版后未整体重跑，沿用 2026-12-22 批次 8 结果，不重复计入通过口径）、PC 端 16/16（2026-12-27 管理员改版后复验）、移动端脚本 47/47（2026-12-22 批次 8；现行 52 个 `test()` 声明未整体重跑）、双端联调 8/8（同批次）、110 次请求 0 错误其中 4 次为预期 401（Uniapp 侧 44 次 200、2 次 401）；后端接口口径为 48 个业务接口 + `GET /api/health`。以上均与 `_build/web_changes.md` / `_build/mobile_changes.md` 及项目测试口径一致；H5/Android 覆盖表述如实（Android 基座仅验证部分页面）；未新增未经证实的测试结论；管理员改版后“未重跑”等限制性表述保留，旧版夸大/过时表述已删。

### 2.8 第 10 项 边界

- `git status`：9 个已修改条目 + 5 个未跟踪条目，与方案 §0.5 清单逐项一致；`backend/`、`frontend/`、`mobile/`、`sql/` 无新改动；`docs/学校要求/图表重绘/backup/src/` 两份原件保留；无 commit、无 push；新增文件全部位于 `docs/学校要求/` 下（`图表重绘/` 与其内 `_build/` 的中间件有 manifest 说明）。
- 本验收只新增 `docs/test-report-图表重绘-2026-12-28.md` 与 `docs/test-evidence/redraw-2026-12-28-*.png`（3 张），未触碰任何交付物。

## 3. 非阻断观察项（不判 FAIL，建议顺手处理）

- **O1　3(b) 两图斜线交叉与判定回边**：Web 与移动端 3(b) 中部有 2–3 处斜线交叉（B3 建议“跨分区连线用水平正交线，避免交叉”），见 [web-fig3b-crossings.png](test-evidence/redraw-2026-12-28-web-fig3b-crossings.png)。另外 `校验通过？`（`b_valid`）与 `每日复盘触发唯一键冲突？`（`d_dup`）两个菱形只有单条出边，“不通过：400 返回修改”和 409 处理写在节点/边文字里而非独立分支回边；manifest §2.5 已记录删自环的原因，属可接受简化但对“标准判定分支”要求偏弱。
- **O2　`manifest.md` 状态过期**：文件头“状态”与 §5 仍写“两份 docx 的图片嵌入、题注与正文修改尚未执行，本次未改动 docx”，与交付实况不符；§2/§5 的交接项也应改为已完成。建议随 D1 修复一并更新。
- **O3　复现命令归组不准**：manifest §3 把 `python _build/partitions.py web-fig1-architecture` 注为“图 1、2a、2b、3a、3b 及移动端同类图”，但交付的图 1/2(a)/2(b)（web/mobile 6 张，无 anno、PNG 无 pHYs）实际由 `build.py` 产出；用 `partitions.py` 重跑这 6 张会多出空 `<g id="anno">`、重存 PDF 并把 PNG 变为 +1 px 白边带 pHYs（内容等价、字节不同）。根因是 `_build/partitions.py` 第 131 行 `if not parts and not notes and ...: return` 中 `notes` 恒为真字典（永不早退）。建议修正条件为 `not any(notes.values())`，并改正 manifest §3 的说明。
- **O4　PNG 元数据差异**：6 张（web/mobile 图 1、2(a)、2(b)) 无 pHYs（dpi 记 0，但像素数按 300dpi 正确）；5 张（web/mobile 2(a)、2(b)、mobile 图 1）为 RGBA 且边缘抗锯齿 alpha 212–255（白底合成后视觉无差）。若要求统一 pHYs/RGB，可用 `partitions.py` 路径重出这 6 张（与 O3 联动）。
- **O5　`ReviewService.TYPES` 可见性**：源码为 `private static final Set<String> TYPES`，图 4(b) 标为 `+ TYPES`（public）。建议改 `- TYPES`。
- **O6　图 2(a) 用例文案**：每日/事项复盘用例写“填写、查看、编辑”，B2 ⑩ 原文含“删除”（源码确有删除接口/操作）；用例数 13（含 extend）略超 B2“每张子图不超过约 12 个用例”的指引。不阻断。
- **O7　移动端 图 4 密度**：中部标签成块排列（“写今日复盘/写事项复盘”等 8 行紧邻），且“打开任务 id”标签重复出现两次；未发现重叠或截断，可读但建议核对是否可少一处重复标签。
- **O8　自动检查缺口**：`qa15.py` 不校验 ER 基数与文本语义，建议增加对 ER SVG 中基数标签计数（或从 DOT 源断言）的检查，使 D1 类问题可被自动拦截。

## 4. 验证限制（如实说明）

1. 本机无 MS Word / WPS / LibreOffice，**未能真实打开 docx 渲染版面**；docx 相关结论基于 OOXML/zip 解析、python-docx 重开、媒体/rels/Content_Types 一致性检查、题注与正文文本抽取，未实测 Word 中 SVG+PNG 回退显示、分页与图段位置。
2. 图中运行时依赖 Microsoft YaHei 字体（系统已装）；PDF 已嵌入子集，SVG 依赖阅读端本地字体。
3. 全部图形检查基于 `output/` 与 docx 内嵌媒体的字节/像素/矢量解析，以及临时目录重跑复现，未改动交付物。
4. 第 2 项源码抽查为按清单逐项核对（ER 全量、类图全量、用例/活动/架构/页面跳转关键声明），非逐节点穷举每一条连线对应的代码分支。

## 5. 交付路径与状态

- 报告：`docs/test-report-图表重绘-2026-12-28.md`（本文件）
- 证据：`docs/test-evidence/redraw-2026-12-28-web-fig5-er-user_setting-card.png`、`docs/test-evidence/redraw-2026-12-28-mobile-fig5-er-user_setting-card.png`、`docs/test-evidence/redraw-2026-12-28-web-fig3b-crossings.png`
- 裁决：**FAIL**（仅 D1 阻断；按 §0 最小修复后即可定向复验，复验范围：两张 ER 图 SVG/PDF/PNG 基数、两份 docx 内嵌媒体、qa15、manifest 状态）
