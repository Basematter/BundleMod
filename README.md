# Bundle Mod

[![Minecraft](https://img.shields.io/badge/Minecraft-1.16.5%20%7C%201.19.2%20%7C%201.20.1-brightgreen)](#supported-versions)
[![Loader](https://img.shields.io/badge/Loader-Forge%20%7C%20NeoForge-orange)](#supported-versions)
[![License](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

把原版**收纳袋（Bundle）**带回 Minecraft **1.16.5 / 1.19.2 / 1.20.1**（Forge 36.x / 43.x / 47.x，1.20.1 同时支持 NeoForge 47.1.x），无需开启实验性内容即可在创造物品栏找到并合成。

> 1.20.4 版本已取消，不在本仓库中。24w39a 起原版收纳袋不再是实验性玩法，所以本模组不会继续更新到更新的游戏版本。

## Supported versions

| Minecraft | Loader | Source project | Notes |
|---|---|---|---|
| 1.16.5 | Forge 36.x | `BundleMod1165/` | 1.16.5 原版没有收纳袋；物品、贴图、提示框、配方与交互均由模组实现 |
| 1.19.2 | Forge 43.x | `BundleMod1192/` | 恢复原版中已存在、不进创造页且无配方的 `minecraft:bundle` |
| 1.20.1 | Forge 47.x / NeoForge 47.1.x | `BundleMod1201/` | 同一 jar；恢复被 `bundle` 实验数据包隐藏的原版物品 |

mod id：`bundlemod`，版本 `1.0.0`，许可证 MIT（见 [LICENSE](LICENSE)）。

## Features

- **创造物品栏入口**：收纳袋出现在「工具与实用物品」（1.19.2 为「工具」）标签页的火焰弹之后，并进入搜索页。
- **两个合成配方**（均带配方书解锁）：
  - 经典配方：2 线 + 6 兔皮（3×3：`-#- / # # / ###`）
  - 现代配方：1 线 + 1 皮革（竖排：线上、皮革下）
- **提示框**：1.20.1 / 1.19.2 使用原版收纳袋提示框；1.16.5 复刻 1.20.1 原版风格（槽位网格、`32/64`、`64/64`+X、`0/64`、蓝色来源行）。
- **手持吸取掉落物**（三个版本均支持）：手持收纳袋右键瞄准 4.5 格内的掉落物，直接把能放下的数量吸入袋中；袋满或放不下时不会倒出内容；未瞄准掉落物时右键空气照常倒出全部内容。
- **1.16.5** 倒出物品时会稍微向前抛出（落在身前约 1 格），不堆积在脚下也不会乱飞。
- 容量规则与原版 1.20.1 收纳袋一致：容量 64；64 堆叠物品占 1、16 堆叠占 4、不可堆叠占 64；袋中袋占 4+内容；带蜜蜂的蜂巢/蜂箱占 64；潜影盒不可放入；最多 16 个空袋。
- 1.16.5 自定义提示框为原版风格：深紫底 `0xF0100010` + 紫色渐变边框、方角、左对齐白色标题、18×20 槽位网格、首格高亮、满容量 X 槽，无 ModernUI 圆角。

## Installation

把对应版本的 jar 放入 `mods` 文件夹：

- 1.16.5：`bundlemod-1.0.0-mc1.16.5-forge.jar`
- 1.19.2：`bundlemod-1.0.0-mc1.19.2-forge.jar`
- 1.20.1：`bundlemod-1.0.0.jar`（Forge 47.x / NeoForge 47.1.x 通用）

1.16.5 的提示框、蓝色来源行与手持吸取需要客户端和服务端都安装；1.19.2 的蓝色来源行为客户端功能，建议两端安装；1.20.1 使用原版物品与提示框，推荐两端都安装。仅有服务端安装时，客户端不会显示 1.16.5 的自定义提示框。

## Recipes

```
经典配方（3×3）      现代配方（1×2）
 # -  #             -
 # 兔皮 #            皮革
 兔皮 兔皮 兔皮
```
- `#` = 兔皮（经典）/ 皮革（现代）
- `-` = 线

## Verification

- 1.16.5 / 1.19.2 / 1.20.1 均在 Forge 开发客户端实机测试（创造标签页、提示框、存取交互、手持吸取、1.16.5 倒出效果等）。
- 三个版本的两个配方均通过服务端 `RecipeManager` 加载并模拟合成验证（`matched=true`，产物 ×1）。
- 1.19.2 / 1.20.1 的提示框为原版实现；1.16.5 的提示框与交互为模组实现。
- 1.20.1 Forge 47.3.29 实机验证；NeoForge 1.20.1 仅做 API 级核实，如遇到问题请反馈。

## Building

需要 **Gradle 8.8** 与 **JDK 17**；1.16.5 额外需要 **JDK 8 toolchain**。

```bash
cd BundleMod1165 && gradle clean build   # build/libs/bundlemod-1.0.0.jar
cd BundleMod1192 && gradle build         # build/libs/bundlemod-1.0.0.jar
cd BundleMod1201 && gradle build         # build/libs/bundlemod-1.0.0.jar
```

首次构建会联网下载 ForgeGradle / Forge / Minecraft 工件与映射。各版本的详细说明、修订历史与已知差异见：

- [docs/README-multi-version.md](docs/README-multi-version.md)
- [docs/README-1.16.5.md](docs/README-1.16.5.md)
- [docs/README-1.19.2.md](docs/README-1.19.2.md)
- [docs/README-1.20.1.md](docs/README-1.20.1.md)

## Notes

- 本模组部分代码由生成式 AI 生成。
- 仅服务端安装时，1.16.5 的提示框、1.19.2 的蓝色来源行等客户端功能不可见。
- 1.16.5 没有原版收纳袋音效，使用 `ENTITY_ITEM_PICKUP` / `ITEM_BUCKET_EMPTY`。
- 提示框目前不显示其他模组追加的额外 tooltip 行（1.16.5）。

## License

MIT © 2026 Basem
