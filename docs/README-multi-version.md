# 收纳袋（Bundle Mod）多版本合集 — 1.16.5 / 1.19.2 / 1.20.1

modid 全部为 `bundlemod`、版本 `1.0.0`，按 Minecraft 版本选择对应 jar。效果对齐 1.20.1 原版收纳袋与参考截图；1.16.5 自 2026-12-16 起按用户要求加了两项 QoL（手持吸取掉落物、倒出物掉在脚下），提示框使用原版 1.20.1/1.16.5 风格（不用 ModernUI 圆角）。

| MC 版本 | 加载器 | 文件 | 大小 / SHA-256 | 状态 |
|---|---|---|---|---|
| 1.20.1 | Forge 47.x、NeoForge 47.1.x（同一 jar） | `bundlemod-1.0.0.jar` | 10,590 B / `063ce2e943f3f8f104a4b5bf61c91f05cdd0eada283c3b700bd03cae48569e42` | 完成；Forge 47.3.29 实机验证 + 新增手持吸取（2026-12-16）；NeoForge 仅 API 级核实 |
| 1.19.2 | Forge 43.x | `bundlemod-1.0.0-mc1.19.2-forge.jar` | 16,252 B / `17ded1b3afa7adba275a030bf76b6dd1a2c5b0456500bd4ce10a668edd66fd3b` | 完成；用户实机测试通过（创造页/蓝字/交互/手持吸取均正常，“正常完美 good”） |
| 1.16.5 | Forge 36.x | `bundlemod-1.0.0-mc1.16.5-forge.jar` | 33,093 B / `2803fe591ad5eb890130cde8257cb11f76131b2578203f4a16d251be13a0a686` | 完成；用户实机多轮测试通过（r4 修复 + r5 前抛倒出；r6 仅把许可元数据改为 MIT） |

> 1.20.4 按用户指示已取消，不提供 jar；`BundleMod1204/` 保留源码/核实结论（未完成），不再继续。

## 各版本实现概要

### 1.20.1（`BundleMod1201/`，说明见 `README.md`）
- 1.20.1 原版已有 bundle 物品/提示框/贴图，但被 `bundle` 实验数据包锁住；本模组只监听 `BuildCreativeModeTabContentsEvent`，把原版 `minecraft:bundle` 注入 `TOOLS_AND_UTILITIES`（火焰弹之后、`PARENT_AND_SEARCH_TABS`，判重），并加两个配方（经典 2 线 + 6 兔皮；现代 1 线 + 1 皮革）与对应配方书解锁进度。不改物品/贴图/提示框。
- Forge 47.x 与 NeoForge 1.20.1（47.1.106）同一 jar；NeoForge 1.20.1 只做了 API 级核实（未实机）。
- **2026-12-16 新增手持吸取掉落物**（与 1.19.2 同逻辑，`BundlePickupHandler` + `BundleSupport`）：瞄准 4.5 格内的掉落物右键把能放下的数量吸入袋中；没瞄准时保持原版倒出全部；不改变原版物品/提示框/配方。

### 1.19.2（`BundleMod1192/`，说明见 `BundleMod1192/README.md`）
- 1.19.2 原版已注册 `minecraft:bundle`（`BundleItem` / `BundleTooltip` / `ClientBundleTooltip` 与全部贴图存在，容量/权重与 1.20.1 相同），但 `Item.category=null`、不在任何创造页且无配方，只能指令获取。
- 模组在客户端安装时：反射把 `Items.BUNDLE` 的 `Item.category` 设为 `TAB_TOOLS`（同时让原版搜索页蓝字生效）；用匿名 `CreativeModeTab(8,"tools")` 替换 `CreativeModeTab.TABS[8]`（委托原 `fillItemList` 后把 bundle 插到 `FIRE_CHARGE` 之后）；另加客户端 `ItemTooltipEvent` 在“创造界面 + 非搜索页 + 悬停槽为玩家背包/快捷栏（非 CustomCreativeSlot）”时插入 `itemGroup.tools` 蓝色来源行；两个配方与解锁进度按 1.19.2 格式。
- 1.19.2 标签页名是原版“工具 / Tools”（不是“工具与实用物品”），蓝字沿用该文案以保持一致。
- 已验证：构建、静态/javap reobf 核验、真实 Forge 1.19.2-43.3.13 服务端安装启动无报错；**用户已在 1.19.2 开发客户端实机测试通过**（创造标签、搜索页/背包蓝字、存取交互、手持吸取等，反馈“正常完美 good”）。
- 手持吸取（1.19.2 新增，最近加入）：通过 `PlayerInteractEvent.RightClickItem` 拦截手持 `minecraft:bundle` 的右键；若瞄准 4.5 格内的掉落物（射线命中实体、不被方块阻挡），按原版容量规则把能放下的数量吸入袋中（`BundleSupport` 复刻 1.19.2 BundleItem 私有 add/weight 逻辑），并取消本次点击；没瞄准掉落物时保留原版 `BundleItem.use` 倒出全部。

### 1.16.5（`BundleMod1165/`，完整说明见 `README-1.16.5.md`）
- 1.16.5 原版没有收纳袋：自定义物品 `bundlemod:bundle`（贴图/槽位底图取自 1.20.1 原版 jar）；容量规则同 1.20.1（64；64 堆叠=1、16 堆叠=4、不可堆叠=64；收纳袋=4+内容；带蜜蜂蜂巢/蜂箱=64；潜影盒不可放入；最多 16 个空袋）；NBT 根键 `Items`；容量条 0x6666FF；两个配方+进度；`.group(ItemGroup.TOOLS)` + `fillItemGroup` 插到火焰弹后；zh_cn/en_us 覆盖 `itemGroup.tools` 为“工具与实用物品 / Tools & Utilities”。
- 交互（1.20.1 语义）：右键存入/取出；生存/普通容器由服务端权威处理（`BundleClickPacket`）；创造界面真实槽由客户端计算 + `player.container.detectAndSendChanges()` 经 `CreativeCraftingListener` 同步、服务端光标始终为空（避免关界面掉落复制）；分类页虚拟槽不修改，仅把物品复制进光标收纳袋。
- 提示框自绘（取消 `RenderTooltipEvent.Pre`）：原版深紫底 `0xF0100010` + 紫色渐变边框、方角、白色左对齐标题、18×20 槽位网格（1.20.1 同款 UV）、首格高亮、X 禁用槽、蓝字来源行、灰色 `x/64`；无 ModernUI 圆角/分隔线。
- **r4 改动**：
  1. 修复“右键存入后收纳袋约 2 tick 后被放进刚清空的物品格、光标变空”：按下右键取消 `MouseClickedEvent.Pre` 后，松开时原版 `ContainerScreen.mouseReleased` 仍会因光标非空执行一次 `PICKUP`，把收纳袋放进已空的槽。现用 `GuiScreenEvent.MouseReleasedEvent.Pre` 对已消费的右键一并取消（`swallowRelease`），收纳袋可一直留在光标上连续右键存入多堆物品。已用户实机验证。
  2. 新增手持吸取：快捷栏选中/副手拿着收纳袋，瞄准 4.5 格内（不被实心方块阻挡）的掉落物右键，即把能放下的数量吸入袋中；放不下/已满则消耗点击、不会倒出内容；未对准掉落物时右键空气仍是倒出全部内容。
  3. 倒出内容先改为在脚下生成（r4）；**r5 按用户要求改为“稍微往前抛一点”**：在身前 0.3 格生成、沿视线方向初速约 0.30、带小上抛与极小随机散布，约落在身前 1 格，不堆在脚下也不乱飞。
- 差异：无原版收纳袋音效（用 ENTITY_ITEM_PICKUP / ITEM_BUCKET_EMPTY）；仅过期消失时掉落内容；提示框不显示其他模组追加的 tooltip 行；仅服务端安装时客户端无自绘提示框。
- 验证：用户实机测试通过（r2/r3/r4/r5 多轮，最终反馈“1.16.5正常”）；r1 专用服务端自测 51 PASS/2 FAIL（2 FAIL 为测试脚本问题）；调试日志已从最终源码移除。

## 参考截图说明
参考截图实际来自 MC 1.21.1 + ModernUI 整合包：槽位网格/`32/64`/`64/64`+X/`0/64` 来自原版 `ClientBundleTooltip`；深色圆角底/白描边/居中标题/标题下分隔线来自 ModernUI（用户已明确 1.16.5 不用这套）；蓝色“工具与实用物品”来自原版创造界面逻辑（1.20.1/1.20.4 原生；1.19.2/1.16.5 由模组补齐）。

## 安装
把对应版本 jar 放进 `mods`；1.16.5 与 1.19.2 的提示框/蓝字是客户端功能，建议客户端+服务端都装。1.20.1 jar 同时适用于 Forge 47.x 与 NeoForge 47.1.x。

## 配方与 JEI 验证（2026-12-16）

- 三个版本（1.16.5 / 1.19.2 / 1.20.1）都通过服务器配方管理器加载并**模拟合成**验证：
  - `bundlemod:bundle_classic`（2 线 + 6 兔皮，3×3 布局 `-#- / # # / ###`）→ **匹配成功**，产物 收纳袋 ×1；
  - `bundlemod:bundle_modern`（1 线 + 1 皮革，竖排 `- / #`，1×2）→ **匹配成功**，产物 收纳袋 ×1；
  - 三个版本服务端日志均输出 `DONE bundleRecipes=2`，无配方解析错误。
- **JEI**：下载了 JEI 1.16.5-7.8.1.1019、1.19.2-11.4.0.279、1.20.1-15.2.0.27/15.20.0.106；Forge 开发环境使用官方名而正式版 JEI 为 SRG 名，直接放进 dev 客户端会报 `NoSuchMethodError`（开发环境限制，不是模组问题）。用缓存中反混淆的 **JEI 15.20.0.106（1.20.1）** 放入 `BundleMod1201/run/mods` 后，1.20.1 开发客户端 JEI 正常初始化（日志创建 `jei:textures/atlas/gui.png-atlas`，无异常、无缺失依赖）；JEI 读取的正是上面已验证的服务器配方管理器数据，因此两个配方会显示在 JEI 合成分类中。1.16.5/1.19.2 未找到反混淆 JEI，只做了配方管理器/模拟合成验证。
- 注：自动化验证用的是临时 `RecipeSelfTest`（已从源码与最终 jar 移除）；最终交付 jar 与验证前完全一致（仅 MANIFEST 时间戳不同）。

## 构建

- 1.16.5：`BundleMod1165/`（Gradle 8.8 + ForgeGradle 6 + Forge 36.2.42 + snapshot 20210309-1.16.5；需要 JDK 17 运行 Gradle、JDK 8 toolchain 编译）。`cd BundleMod1165 && gradle clean build`。
- 1.19.2：`BundleMod1192/`（Gradle 8.8 + ForgeGradle 6 + Forge 43.3.13 + official 1.19.2 mappings；JDK 17）。`cd BundleMod1192 && gradle build`。
- 1.20.1：`BundleMod1201/`（Gradle 8.8 + Forge 47.3.29 + Parchment 2023.09.03-1.20.1；JDK 17）。`cd BundleMod1201 && gradle build`。
- 首次构建需要联网下载 ForgeGradle / Forge / Minecraft 工件与映射。

## 说明
- 本模组部分代码由生成式 AI 生成。
