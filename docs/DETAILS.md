> 本文是服务端版 0.2.14 的详细规格和部署说明。当前入口见 [README](../README.md)，清理与核验背景见 [清理记录](CLEANUP.md)。其中标注日期的日志和历史测试结果用于追溯，不代表今天重新运行。

# Tinkers' Cataclysm — Server 0.2.14

为 **Minecraft 1.18.2 / Forge 40.3.0** 制作的匠魂 3 × 灾变兼容模组的**仅服务端版**。服务端安装本模组，客户端只安装原有的匠魂 / 灾变依赖，不需要、也不应安装 `tinkers_cataclysm`。

本目录从早期双端工程基线逐步改造成独立的仅服务端版。当前相邻双端工程已继续开发到 0.3.0，两者保持独立，不能把本服务端 jar 当作双端版安装。

> **同 modId 提醒**：两个版本的 modId 都是 `tinkers_cataclysm`，不要同时安装。从旧版升级时，先备份世界；本服务端版不提供旧版自建流体的注册项。

## 交付物与安装

| 用途 | 路径 |
|---|---|
| 服务端模组 | `build/libs/tinkers_cataclysm-0.2.14.jar` |
| 可选客户端显示资源包 | `build/libs/tinkers_cataclysm-server-resources-0.2.14.zip` |

![腾炎材质预览](ignitium-material-preview.png)

构建：`gradlew.bat clean build`（JDK 17；依赖已缓存时可加 `--offline`）。编译需要 `local-mods/` 中存在依赖表中四个模组的开发 jar；该目录是本地 Maven 依赖仓库，属于第三方内容，不纳入版本控制。发布 jar 只包含服务端逻辑、数据、Mixin 桥接与自检命令，不包含客户端 Java 类、`assets/` 资源、流体、方块或物品注册。

| 组件 | 版本 | 放在哪一侧 |
|---|---|---|
| Minecraft / Forge | 1.18.2 / 40.3.0 | 双端 |
| Tinkers' Construct | 3.7.2.167 | 双端 |
| Mantle | 1.9.54 | 双端 |
| L_Ender's Cataclysm | 0.51（1.18.2） | 双端 |
| Citadel | 1.11.3（本次开发验证版本） | 双端 |
| `tinkers_cataclysm-0.2.14.jar` | 0.2.14 服务端版 | **仅服务端** |

- 服务端：将上表 jar 与依赖放入服务端 `mods/`。不要放其他版本的 `tinkers_cataclysm`，也不要把相邻工程的双端版 jar 混入本服务端部署。
- 客户端：安装 Forge、Mantle、Tinkers' Construct、Cataclysm（及其 Citadel）即可；**不要在客户端放 `tinkers_cataclysm`**。
- 早期含自建 `molten_ignitium` 流体、流体方块与桶的世界，切换到本服务端版时可能出现缺失注册项。Forge 首次载入会尝试清理这些条目，请先备份世界，不要把本版当作可无损回退旧流体的升级。

## 客户端显示与可选资源包

服务端版不注册新注册表对象、不注册自定义网络通道，也不向 jar 放入客户端类。战斗与强化逻辑在服务端执行；原生粒子、音效、动作栏消息、Tinkers 的工具提示与同步仍由服务端下发。未焚之魂的蓄力、按住判定和松手收尾完全在服务端完成，不依赖客户端缺少的 Tinkers 使用时长钩子；法阵使用客户端已安装的灾变原版魂焰实体渲染器。

资源包是**让未装本模组的客户端获得完整显示**的配套文件，不是进服所必需的代码：

- `assets/tinkers_cataclysm/lang/zh_cn.json`、`en_us.json`：材料名、13 个强化/特性的名称与说明、隐藏翼标记的名称、动作栏提示。
- `assets/tinkers_cataclysm/tinkering/materials/ignitium.json`：`grey_to_sprite` 材质生成配置、`metal` 回退与 `FC9600` 回退染色、发光 10。
- `assets/tinkers_cataclysm/textures/item/materials/generator/ignitium_{crust,ember,blaze}.png`：3 张 32×32 原创程序化调色板素材。
- `assets/tconstruct/textures/item/tool/**`：由匠魂 3.7.2 灰度部件模板生成的 120 张腾炎专属 PNG（`_tinkers_cataclysm_ignitium.png` 后缀，16×16 或 32×32）。
- `assets/minecraft/shaders/core/rendertype_beacon_beam.{fsh,json}`：原版光束着色器的完整无雾化覆盖。灾变魂焰法阵复用了这个着色器，默认版本会按距离/雾混色导致青蓝色时淡时亮；资源包版本去掉 `linear_fog` 和雾 uniform，让法阵颜色稳定。该覆盖仅在启用本可选资源包时生效，也会让原版信标等使用同一着色器的光束不再随距离淡入雾色。
- `pack.mcmeta`（资源包格式 8，1.18.2）与 `pack.png`；没有代码，也没有旧的流体贴图。

手动启用：把 zip 复制到客户端 `resourcepacks/`（不要解压），在游戏内启用。服务器推送：把 zip 放到静态 HTTP(S) 托管，然后在 `server.properties` 写：

```properties
resource-pack=https://你的域名/tinkers_cataclysm-server-resources-0.2.14.zip
resource-pack-sha1=d3af8848cbbaa93fd323fd5e616259dcb27fa869
resource-pack-prompt=启用 Tinkers' Cataclysm Server 资源包以显示腾炎材料与强化文本
require-resource-pack=true
```

不装载资源包时，服务端玩法不受影响，但未安装本模组的客户端可能显示原始翻译键、缺少说明或材料回退贴图不完整；Tinkers 不会把资源包素材自动推送给客户端。`require-resource-pack` 可按服务器需要关闭。

### 未安装本模组客户端的强化显示如何工作

- 13 个强化/特性仍由服务端 Java 静态注册并执行，服务端 `ModifierManager.getValue(id)` 始终得到真正的行为类。
- 同时提供 13 个**仅用于显示**的 Tinkers 数据驱动占位（`data/tinkers_cataclysm/tinkering/modifiers/*.json`）：`tconstruct:composable`、空行为效果；必须带一个无害的 `tconstruct:rarity` 模块（灾变为 `rare` 以对应下界合金效果，其余为 `common`），因为 Tinkers 的 composable 加载器不允许 `modules: []`。13 个 ID = 10 个可添加强化 + 3 个材料特性（炽魂、狂躁、灾变）；其中只有可升到 5 级的 `void_erosion` 使用 `default` 以显示罗马数字等级，其余 12 个使用 `single_level`。
- 服务端静态注册优先级高于动态占位，因此服务端不会执行占位效果。Tinkers 的数据包同步会把这些动态占位下发给客户端；客户端用它们显示名称、层级与说明，而实际伤害/防护/交互仍由服务端行为类负责。
- 另有一个**纯数据驱动**的隐藏强化 `tinkers_cataclysm:scorching_atmosphere_wings`（13 个占位之外；`tooltip_display: never`，模块为 `tconstruct:volatile_flag` = `tconstruct:elyta`），在客户端同样存在，用于匠魂客户端收到物品栈并重建 `tic_volatile_data` 时恢复灼伤大气的 `ELYTRA` 易变标记。

## 材料：腾炎（Ignitium）

- 材料 ID：`tinkers_cataclysm:ignitium`；原料沿用灾变的 `cataclysm:ignitium_ingot`（本地旧版汉化叫“焰魔锭”；本模组按需求称“腾炎”）。
- **不熔融、不浇筑、无自有流体/桶**：已删除熔融腾炎流体、桶、方块、Forge/匠魂流体标签、材料熔化/浇筑配方与全部冶炼炉配方。
- **一级、可制作材料**：材料定义为 `craftable: true`、`tier: 1`、`sortOrder: 110`、`hidden: false`。这里的 `tier` 是匠魂材料定义等级；头部属性中的采掘等级为下界合金级 `minecraft:netherite`。
- 原料识别由 `tconstruct:material` 配方完成：`cataclysm:ignitium_ingot` 1 个 = 1 材料单位；`value: 1, needed: 1`。
- **部件制作台直接操作**：在部件制作台的材料格放腾炎锭、模板格放通用模板，选用下列匠魂内置通用图案即可直接制作对应腾炎部件。制作消耗完全沿用匠魂 3.7.2 的标准图案成本（本材料 1 单位 = 1 锭）：

| 部件 | 消耗（腾炎锭） | 使用的材料属性 |
|---|---:|---|
| 镐头 `pick_head` | 2 | 头部 |
| 小斧头 `small_axe_head` | 2 | 头部 |
| 板斧头 `broad_axe_head` | 8 | 头部 |
| 锤头 `hammer_head` | 8 | 头部 |
| 小刀刃 `small_blade` | 2 | 头部 |
| 宽刃 `broad_blade` | 8 | 头部 |
| 圆板 `round_plate` | 2 | 头部 |
| 大板 `large_plate` | 4 | 头部 |
| 工具手柄 `tool_handle` | 1 | 手柄 |
| 坚韧手柄 `tough_handle` | 3 | 手柄 |
| 工具绑定结 `tool_binding` | 1 | 附加 |
| 修复套件 `repair_kit` | 2 | 修复套件 |
| 弓臂 `bow_limb` | 2 | 弓臂 |
| 弓把 `bow_grip` | 2 | 弓把 |

共 14 种可用图案。`bowstring` 不可用，因为本材料未定义弓弦（Bowstring）属性；这是匠魂对部件属性类型的正常过滤。

材料属性（数值与服务端版之前保持一致）：

- 头部：1650 耐久、8 采掘速度、4 攻击、下界合金采掘等级。
- 手柄：1.20 耐久倍率、1.50 采掘速度、0.85 攻击速度、1.35 攻击伤害。
- 弓臂：1650 耐久、−0.40 拉弓速度、+0.30 初速度、0 精度。
- 弓把：1.20 耐久倍率、0 精度、4.0 近战攻击。
- 修复套件：825 耐久；附加：空属性（供绑定结等通用配方使用）。
- 特性分布：**炽魂**在 `tconstruct:head`/`tconstruct:limb`；**狂躁**在 `tconstruct:handle`/`tconstruct:grip`；**灾变**在 `tconstruct:extra`（绑定结，游戏内中文属性名为“绑定结”，通用工具绑定对应材料属性 ID `tconstruct:extra`）。
- 外观：原先的单一橙红染色升级为三阶 `grey_to_sprite` 静态渐变/高光材质，保留 `metal` 回退；发光 10。详见下节。

### 外观：静态渐变、暗红硬壳与亮金高光

- `ignitium.json` 的 `generator` 使用 `tconstruct:grey_to_sprite`；`supportedStats` 仍为头部、手柄、附加、修复套件、弓臂、弓把六类。该配置用于生成静态 PNG，不是运行时 GLSL 着色器。
- 三张 32×32 原创调色板素材分别对应匠魂灰度模板的三组明暗带：
  - `ignitium_crust`（灰度 63/102）：近黑酒红硬壳，夹少量赤红/暗橙灼热裂纹；
  - `ignitium_ember`（灰度 140/178）：焦红、铜橙到热橙的熔体主体；
  - `ignitium_blaze`（灰度 216/255）：亮金、鲜黄到白金色的高光与熔金火线。
- 色系取自原版灾变腾炎锭的暗酒红边缘、焦橙/炽橙主体和白热亮黄高光，但三张生成素材及 120 张部件贴图为本次原创程序化绘制，没有把原版贴图装进资源包。
- 装入资源包时，客户端会优先找到每个部件/工具槽位的 `*_tinkers_cataclysm_ignitium.png` 并直接显示该彩色贴图，不再对整件工具进行单一颜色乘法；`FC9600` 的 `metal` 染色仅是没有专属贴图时的回退。
- 这些贴图全部是**静态**的；没有逐帧色相循环、时间动画或客户端代码。预览图位于 `docs/ignitium-material-preview.png`（右上角仅作对照的腾炎锭缩略图来自本地灾变 jar，仅用于展示，不随资源包分发）。
- 设计对应关系：暗酒红硬壳负责阴影与包边，赤橙熔体负责大面积主体，亮金/白热色负责刀锋与高光；因此会随匠魂部件模板的明暗分区显出多段渐变，观感接近腾炎锭的暗红轮廓与热金高光。

## 材料特性

| 特性 | 触发位置 | 行为 |
|---|---|---|
| **炽魂** | 头部（近战暴击）或弓臂（弓满蓄力命中） | 成功命中后叠加一层灾变 `cataclysm:blazing_brand`：每层 15 秒，最多 5 层（放大器 0–4）。未满蓄力的普通命中不触发。 |
| **狂躁** | 工具手柄或弓把；仅主手持有 | 生命值严格低于 66% 时力量等级 +1，严格低于 33% 时 +2。无原有力量时分别获得力量 I / II；有原有力量时在其等级上增加并保留原有剩余时间，停止满足条件/卸下/退出后恢复原有效果。 |
| **灾变** | 绑定结（`tconstruct:extra`）；同时由本模组除虚空侵蚀外的其余 11 个修正派生 | flavor：“并非凡物”。游戏内描述：“如下界合金那般不毁于火焰，也不再会损毁。”实际效果等同下界合金强化 + 不毁强化，但不会把这两个内置特质加入工具特质列表。 |


**灾变**不派生 `tconstruct:netherite` 或 `tconstruct:unbreakable`。它用匠魂原生构建模块直接实现两者全部效果：下界合金的稀有度、`tconstruct:indestructible`（物品不毁于火焰与熔岩）标记、+20% 耐久、+1 护甲韧性、+0.05 击退抗性、+20% 攻击伤害、+25% 采掘速度、下界合金采掘等级与 +10% 投射物速度；不毁强化的白色耐久条和 `reduce_tool_damage` 100% 减免。工具实际生效的 `tic_modifiers` 只新增 `tinkers_cataclysm:cataclysm` 自身，不会出现“下界合金”或“不毁”特质条目。

灾变派生：除虚空侵蚀外，本模组原有的 11 个修正（炽魂、狂躁、燃烧之血、未焚之魂、熔铸火焰、熔岩明视、灼伤大气、火环、熔岩行者、骇人之恶、灵锻）在工具重建时各派生 1 层灾变。派生不写入原始已购强化；多个来源同时存在也只保留 1 层灾变（同一重建中，首个被匠魂处理的派生来源添加灾变，其余来源检测到已处理的派生来源后跳过；已存在灾变，例如来自绑定的材料特质，也不会再次叠加）。腾炎绑定结本身是原生材料特质来源，因此任何使用腾炎绑定结的匠魂工具会直接获得灾变。

## 强化与配方

10 个强化均由匠魂工作台/强化台识别为 `tconstruct:modifier` 配方；`amount_needed` 是每格需要放满的数量，`slots` 是能力/升级槽消耗。

| 强化 | 槽位 | 适用工具 | 材料（按格） |
|---|---|---|---|
| **燃烧之血** | 能力 ×1 | 近战主武器与弓 | 腾炎锭×1、附魔金苹果×1、金苹果×32、烈焰棒×64、荧石粉×64 |
| **未焚之魂** | 能力 ×1 | 仅近战主武器（`tconstruct:modifiable/melee/primary`） | 腾炎锭×1、焚烧者×1、火焰壁垒×1 |
| **熔铸火焰 I** | 能力 ×1 | 仅匠魂盔甲（四件均可） | 腾炎锭×1、将要熄灭的灰烬×1、下界合金锭×8 |
| **熔岩明视** | 升级 ×1 | 仅头盔 | 腾炎头盔×1、河豚×1、胡萝卜×1 |
| **灼伤大气** | 升级 ×1 | 仅胸甲 | 腾炎鞘翅胸甲×1、紫水晶碎片×16、红石×32 |
| **火环** | 升级 ×1 | 仅护腿 | 腾炎护腿×1、熔岩块×16、烈焰粉×32 |
| **熔岩行者** | 能力 ×1 | 仅靴子（`tconstruct:modifiable/armor/boots`） | 腾炎靴子×1、幻翼膜×8、下界合金碎片×8 |
| **骇人之恶** | 能力 ×1 | 仅头盔 | 恶兽犄角×1、金苹果×1、金胡萝卜×1、金西瓜片×1、下界疣×1 |
| **灵锻** | 能力 ×1 | 可右键交互的匠魂手持工具 | 炼狱锻锤×1、铁块×1、金块×1、铜块×1、下界合金块×1 |
| **虚空侵蚀** | 升级 ×1/级，最高 5 级 | 近战主武器 | 每级：虚空核心×1、虚空之颚×24、末影珍珠×16 |

说明：“焚烧者”= `cataclysm:the_incinerator`；“火焰壁垒”= `cataclysm:bulwark_of_the_flame`；“将要熄灭的灰烬”= `cataclysm:burning_ashes`；“腾炎头盔/鞘翅胸甲/护腿/靴子”对应灾变 `ignitium_helmet`、`ignitium_elytra_chestplate`、`ignitium_leggings`、`ignitium_boots`。所有强化保留 `allow_crystal: true`。

## 数值配置（`config/tinkers_cataclysm-common.toml`）

0.2.14 起，全部**特性数值**都改为 Forge 通用配置（`ForgeConfigSpec`，12 个配置节共 70 个键；服务端 `config/tinkers_cataclysm-common.toml`，首次启动生成）。**改完文件后重启服务端生效**；客户端不需要这个文件。每个键在文件里带注释和 Range 校验（越界值会按 Forge 的校验规则纠正并在启动日志里提示）。

- 分节与默认值（节名 = 特性）：
  - `[blazing_soul]` `brand_ticks=300`, `max_stacks=5`
  - `[mania]` `low_health_threshold=0.33`, `mid_health_threshold=0.66`, `low_health_bonus=2`, `mid_health_bonus=1`
  - `[burning_blood]` `heal_per_brand_level=5.0`
  - `[lava_sight]` `cooldown_ticks=200`, `brand_ticks=300`, `brand_max_stacks=5`
  - `[fire_ring]` `brand_chance=0.2`, `fire_seconds=5`, `brand_ticks=300`, `brand_max_stacks=5`
  - `[molten_flame]` `window_ticks_per_level=10`
  - `[monstrous]` `cooldown_ticks=350`, `effect_radius=6.0`, `explosion_power=1.0`, `forward_offset=0.75`, `health_threshold=0.5`, `damage_multiplier=0.5`, `knockback_horizontal=1.5`, `knockback_vertical=0.15`, `effect_duration_ticks=200`
  - `[soul_forging]` `cooldown_ticks=80`, `effect_radius=6.0`, `health_threshold=0.5`, `damage_multiplier=1.0`, `fire_seconds=5`, `knockup_multiplier=2.0`
  - `[void_erosion]` `bonus_per_level=0.03`（最高等级仍在 `upgrade/void_erosion.json` 的 `max_level`）
  - `[lava_walker]` `transform_radius=4`, `melt_delay_min_ticks=60`, `melt_delay_max_ticks=120`, `buoyancy_depth=0.5`, `rise_threshold=0.08`, `rise_step=0.08`, `max_rise_per_tick=0.16`
  - `[unburned_soul]` `min_charge_ticks=30`, `max_charge_ticks=200`, `sigil_min_radius=1.2`, `sigil_max_radius=3.5`, `explosion_radius_multiplier=1.5`, `sigil_y_offset=0.18`, `damage_interval_ticks=10`, `damage_per_pulse=3.0`, `brand_chance=0.15`, `brand_ticks=200`, `brand_max_stacks=5`, `cooldown_ticks=200`, `hold_request_interval_ticks=5`, `hold_timeout_ticks=5`, `confirm_slack_ticks=2`, `charge_knockback_resistance=0.5`, `charge_speed_multiplier=-1.0`, `charge_damage_multiplier=0.5`, `empowerment_base_ticks=40`, `empowerment_ticks_per_power=160`, `fireball_min_speed=0.9`, `fireball_max_speed=1.5`, `fireball_above_head=2.0`, `fireball_launch_delay_ticks=10`, `fireball_hold_rise_per_tick=0.025`
  - `[cataclysm]` `durability_multiplier=0.20`, `armor_toughness_add=1.0`, `knockback_resistance_add=0.05`, `attack_damage_multiplier=0.20`, `mining_speed_multiplier=0.25`, `velocity_multiplier=0.10`, `damage_reduction=1.0`
- 约束：`mania.low_health_threshold < mania.mid_health_threshold`；`unburned_soul.max_charge_ticks >= min_charge_ticks`；`fireball_hold_rise_ticks` 自动等于 `fireball_launch_delay_ticks - 1`，不单独配置；`lava_walker.melt_delay_min/max` 谁大谁小都行（内部取 min/max）。
- **不变的部分**：材料六类数值仍是数据文件 `.../materials/stats/ignitium.json`（见上），强化/材料配方仍是 `.../recipes/...json`；这些不属于“特性数值”。`NATIVE_EXPLOSION_RADIUS_PER_POWER = 2.0` 是原版爆炸公式的固定系数，也不可调。
- `/tcat_selftest` 的断言已改为读取当前配置（不再写死默认值），改完配置重启后可直接再跑一次回归。若改的是**配方用量/材料数值**，仍需同步 `tools/validate_data.py` 和 `SelfTests` 里对应的数据断言。

## 强化效果与实现

### 战斗与治疗

- **燃烧之血**：近战命中或自己射出的弹射物命中时，若目标已有 `blazing_brand`，攻击者回复 `5 × 烙印层数` 点生命并产生心形粒子。
- **熔岩明视**：保留攻击烙印效果——佩戴者在近战或远程攻击命中时为目标叠加一层 15 秒的炽热烙印（最多 5 层），内置冷却 200 tick（10 秒）。**不再提供熔岩中的视野雾效**（见“已知边界”）。
- **火环**：受到有实体来源的攻击时，令攻击者着火 5 秒；每次受击独立掷 20% 概率，触发时为其叠加一层 15 秒的炽热烙印。
- **虚空侵蚀**：每级使近战攻击额外增加“本次攻击原始基础伤害”的 3%，5 级共 +15%，合并进同一次近战伤害。
- **骇人之恶**：生命值 ≤ 50% 且不在冷却（350 tick）时，自动对以玩家为中心的 **6 格**范围（敌对活体包围盒判定）造成 50% 攻击伤害并击退，同时在面前触发不破坏方块的较弱爆炸（威力 **1.0**，原版恶兽头盔为 1.5），并获得 10 秒 `cataclysm:monstrous`。范围、爆炸强度、伤害倍率、击退、冷却与效果时长都是 `[monstrous]` 配置项（见“数值配置”），可直接调。
- **灵锻**：主手右击方块后，对以玩家为中心、包围盒外扩 **6 格**的活体造成一次攻击伤害并施加炼狱锻锤式震撼；生命值 ≤ 50% 时点燃目标 5 秒并附带火焰粒子。不破坏方块；冷却 80 tick。半径、伤害倍率、冷却、点燃时长等均为 `[soul_forging]` 配置项。

### 防御与移动

- **熔铸火焰**：每次有效受击时，先取全身四件盔甲上该强化的总等级 `L`。若此前已有生效窗口（上次受击时设定的 `max = 10 × 上次受击时的 L` tick），本次伤害按 `剩余时间 / max` 的比例减免；随后把窗口重置为 `10 × 当前 L` tick。首次受击只开启窗口，不叠加第二层减伤。该计算在 Forge `LivingHurtEvent` 的 `HIGHEST` 优先级执行，早于匠魂 `MODIFY_HURT`、盔甲值、保护附魔与保护强化。
- **熔岩行者**：这是**靴子能力**，只读取 `EquipmentSlot.FEET` 上的实际靴子层；穿在旧存档的护腿上不再触发。默认在熔岩表面行走/站立/跳跃，不沉、不吃熔岩伤害、不因浸入熔岩而着火。潜行、创造飞行、鞘翅飞行、禁用重力或骑乘时失效并恢复正常熔岩行为。
  - 0.2.13 回到 **1.18.2 灾变腾炎靴子的做法**（对照 0.51 的 `ServerEventHandler.onLivingUpdateEvent` 实现）：服务端每 tick 对站在地面上的使用者，把脚下层（`blockY - 1`）半径 4 格内的**熔岩源**（`minecraft:lava`、`LEVEL=0`）替换为灾变原版的 `cataclysm:melting_netherrack`。这是**真实方块变更**，按原版方式同步给所有客户端，因此原版客户端走普通实心碰撞与移动预测：不沉、无熔岩拖拽减速、跳跃正常，也不会浸在熔岩里。只替换同时满足以下条件的格：方块中心距玩家 4 格以内（与灾变原版 `closerToCenterThan` 相同的圆形判定）、上方是空气、`canSurvive`、`isUnobstructed`（无实体占位）且 `ForgeEventFactory.onBlockPlace` 未取消；流动熔岩（`LEVEL>0`）和水不会被替换。
  - 每个被替换的格都按灾变原版做法 `scheduleTick(pos, melting_netherrack, 60–120)`；该方块自带 `randomTicks`，随机刻与到期的计划刻会让它逐级老化（`age` 0→3）并最终 `melt()` 回熔岩源（60–120 tick 的首次计划刻只掷 1/3 概率推进一级，之后靠随机刻；默认 `randomTickSpeed=3` 下完整融化通常要数分钟到十几分钟，不是几秒）。因此停用后**没有需要逐玩家追踪/撤回的状态表**，也不会留下永久方块或额外存档数据；多人共享的只是这段和灾变原版靴子相同的临时熔岩架。0.2.12 的逐玩家 `minecraft:barrier` 碰撞面方案整套删除（不再发 `ClientboundBlockUpdatePacket`，不再有 `computePlatform`/`findLavaSupportY`，也不每 10 tick 重发）。
  - 伤害隔离：在 `LivingAttackEvent` 的 `HIGHEST` 优先级取消 `DamageSource.LAVA` 并清掉 `lavaHurt` 设置的着火 tick；外部火焰、近战等伤害不受影响。`LavaWalkerModifier.onInventoryTick` 的浮力兜底保留（0–0.5 浸入深度时清零下坠速度并置 `onGround`，更深时缓慢上浮）：它只在熔岩架尚未形成或正在融化时兜住玩家，不移动玩家位置，也不代替方块碰撞。
- **灼伤大气**：通过匠魂胸甲的 `ELYTRA` 易变标记开放鞘翅飞行，默认开启。按匠魂护腿交互键（默认 I）切换；开关保存在**胸甲自己的持久数据**并随物品栈同步。关闭时重新生成工具数据会移除 `ELYTRA`，客户端 `canElytraFly` 随即为 false，服务端飞行钩子也返回停止，因此不会再无限重新起飞；重新开启会恢复标记并继续滑翔。
  - **0.2.12 根因修复——客户端重建会清掉服务端写入的易变标记**：本模组不装在客户端。匠魂把物品栈发给客户端时会走 `ItemStack.readShareTag` → `ItemStack.setTag` → `ModifiableArmorItem.verifyTagAfterLoad` → `ToolStack.verifyTag` → `rebuildStats()`，客户端按自己的动态占位数据重建 `tic_volatile_data`；客户端没有本模组的静态强化类，`ScorchingAtmosphereModifier.addVolatileData` 不会在那里执行，服务端写入的 `tconstruct:elyta` 因此被清掉，`LocalPlayer.aiStep` 的 `itemstack.canElytraFly(this)` 永远为 false。0.2.12 新增**仅数据驱动**的隐藏强化 `tinkers_cataclysm:scorching_atmosphere_wings`（`tconstruct:composable`、`tooltip_display: never`、`tconstruct:volatile_flag` = `tconstruct:elyta`），在开关启用时写入胸甲的 `tic_upgrades`，关闭时移除；客户端重建时会由它重新给出同一 `ELYTRA` 标记。服务端每 tick 的 `reconcile` 会为 0.2.11 及更早的旧胸甲自动补上该标记；`tic_upgrades` 不占槽位，也不改变已购强化与材料特性列表。
  - 创造模式兼容：原版创造模式的双击跳跃会先切换 `abilities.flying`，抢在鞘翅启动之前。0.2.11 起在玩家为创造模式、穿着未损坏且启用灼伤大气的胸甲时，暂时清除该玩家的 `mayfly/flying` 并同步 `onUpdateAbilities`，让跳跃键交给鞘翅；关闭能力、脱下胸甲或退出创造模式时恢复 `mayfly`。生存模式不受影响。
  - 实现：删掉了客户端按键读取与自定义 `SimpleChannel`。服务端在匠魂原版 `InteractionHandler.startArmorInteract(Player, EquipmentSlot.LEGS, TooltipKey)` 的 `HEAD` 注入一个只对 `ServerPlayer` 生效的服务端 Mixin；该调用由匠魂客户端自己的 `TinkerControlPacket` 到达服务端后触发，不新增任何网络通道。切换后调用 Tinkers 的正常 `rebuildStats()`、`updateStack()`，并发送完整的玩家物品栏快照，保证客户端 `canElytraFly` 读取到新的 `ELYTRA` 易变标记；同时立即同步创造飞行权限。
  - 限制：匠魂客户端只有在**腿部穿着匠魂护甲**时才会发送其护腿交互包。因此胸甲带灼伤大气但没有穿匠魂护腿时，服务端收不到按键切换；换穿任意匠魂护腿后再按该键即可。

### 未焚之魂

- 仅近战主武器可用。主手右键开始蓄力。**前 30 tick（1.5 秒）不会显现法阵，也不会结算法阵脉冲伤害**；定身、击退抗性与受伤减半等蓄力效果仍从右键开始立即生效。到 1.5 秒时，才在锚点上方约 0.18 格生成**灾变原版 `Flame_Strike_Entity` 的青蓝色魂焰（`soul=true`）外观法阵**，半径继续随蓄力从 1.2 线性长到 3.5。
- 法阵伤害由 `SoulSigilManager` 独立计时：**每 10 tick（0.5 秒）对法阵包围盒内敌人造成 3 点间接魔法伤害；每次成功造成伤害后只有 15% 概率施加/叠加一层持续 200 tick 的炽热烙印**，未命中 15% 判定时不加层，已有层数不受影响；不含施放者与盟友。这三个值对应配置键 `unburned_soul.damage_interval_ticks=10`、`damage_per_pulse=3.0`、`brand_chance=0.15`。
- **只锁水平位置，竖直正常跳跃/下落**：给 `MOVEMENT_SPEED` 添加临时 `MULTIPLY_TOTAL -1` 并给 `KNOCKBACK_RESISTANCE` 加 `+0.5`，同时记录开始蓄力时的水平锚点。每 tick 清除水平速度；X/Z 偏离锚点时用只修正水平位置、并让 Y 轴和旋转保持客户端预测的相对位置包拉回。**不拉回 Y、不清零竖直速度、不清除摔落距离**，因此空中开始蓄力不会悬停或触发“未启用飞行”的反作弊误判，跳跃和下落照常，但不能借跳跃、冲刺或飞行横向离开。松开、取消、死亡、退出、换维度或关服时移除两个临时属性修改器；松开也不会再清零速度。零移速仍可能让客户端 FOV 在蓄力开始时缓慢回到基础值，这是原版移动速度属性的可见副作用。
- 每次进入蓄力、无论是否达到 1.5 秒，结束时都给该工具施加 **200 tick（10 秒）**的冷却；冷却期间右键不会开始蓄力。
- 蓄力期间收到的后续右键使用请求只作为“仍按住”的心跳：不重置锚点、蓄力起点、进度或临时属性。原版客户端持续按住右键且没有本地使用状态时，会每 `HOLD_REQUEST_INTERVAL_TICKS=5` tick 重发一次 `ServerboundUseItemPacket`；服务端按该心跳维持蓄力。
- 仅服务端架构：未安装本模组的客户端没有 `UnburnedSoulModifier` 的 `getUseDuration` 钩子，原版预测的使用会在下一客户端 tick 被清掉，因此客户端不会发送 `RELEASE_USE_ITEM`，匠魂的 active modifier 也会永久残留。0.2.11 起不再调用 `ModifierUtil.startUsingItem` 或依赖这个标记：蓄力状态只保存在服务端的 `ACTIVE_CHARGES`（按玩家 UUID），进度由服务端每 tick 驱动。超过 `HOLD_TIMEOUT_TICKS=5` tick 没收到新的按住心跳即判定松开（约 0.3 秒）；这是客户端固定 5 tick 心跳的零余量阈值，网络抖动超过约一 tick 时可能提前结束，稳定环境下比原 10 tick 更快。仅最后确认的 2 tick 内结算法阵效果，避免松手后的幽灵伤害。
- 不再需要 Tinkers `GENERAL_INTERACT` 回退或工具 NBT 中的蓄力标记；登录、关服和首次使用时还会清理 0.2.7/0.2.8 存档中遗留的旧标记。
- 蓄力期间 Forge `LivingHurtEvent` 在任何防护计算前把受到的伤害乘以 0.5；该减伤从开始蓄力即生效。
- 松开时至少蓄力 30 tick（1.5 秒）才触发法阵伤害与释放；不足 1.5 秒直接结束蓄力，不生成法阵、不爆炸、不进入强化状态，但仍进入 10 秒冷却。
- 蓄力比例 `p = clamp(ticks / 200, 0.15, 1.0)`：1.5 秒时 `p = 0.15`，对应最小法阵半径约 1.545 格；10 秒后 `p = 1`、法阵半径 3.5 格，继续蓄力不增加效果。
  - 释放时先记录固定法阵的位置与半径并收回外观实体，再以**该法阵中心**调用原版 `Level.explode(player, x, y, z, power, Explosion.BlockInteraction.NONE)`：伤害、击退与音效来自原生爆炸，不破坏方块、不伤施放者。爆炸始终围绕法阵显现时的固定锚点发生。原版对实体的有效爆炸距离为 `2 × power`，因此令 `power = 1.5 × 法阵半径 / 2 = 0.75 × 法阵半径`，**实际爆炸范围恰为当前法阵半径的 1.5 倍**：1.5 秒时半径约 2.32 格（`power≈1.159`），满 10 秒时半径 5.25 格（`power=2.625`，比 0.2.2 的 4 格更大）。
  - 爆炸后额外发送分层魂焰粒子：大型爆炸发射器、青蓝魂火圆环与径向喷发、灵魂粒子和少量大烟雾，并掺入本版本灾变**唯一注册的自定义粒子 `cataclysm:soul_lava`**（0.51 没有专门的爆炸粒子，焰魔本身也使用原版魂火/灵魂/爆炸粒子）；粒子数量与散布随新的爆炸强度增大。
  - 强化窗口：`40 + 160p` tick；窗口内用该武器每次近战暴击都会在**玩家碰撞箱顶部（头顶）再上方 2 格**生成一枚**青蓝色的灾变灵魂火球 `Ignis_Fireball_Entity`**（`setSoul(true)`，客户端使用 `ignis_fireball_soul.png` 贴图，不再使用紫色 `Ignis_Abyss_Fireball_Entity`）。前 9 tick 保持未武装并略微上浮：每个等待 tick 上移 `0.025` 格，9 tick 共 `0.225` 格；到第 10 tick（0.5 秒）才朝目标当时的碰撞箱中心发射，发射速度仍为 `0.9 + 0.6p`。上浮与发射由 `CombatEvents.onWorldTick` 每 tick 末尾驱动 `SoulFlameEffects.tickDelayedFireballs`；**等待中的火球不会因目标死亡、卸载或消失而取消**，此时改用最后已知的目标中心作为落点。等待进度、速度与备用落点写在火球自身的 Forge 持久数据中，区块重载或服务器重启后由 `EntityJoinWorldEvent` 恢复并接着计数；关服只清内存索引，不删除或取消存档里的火球。发射后不再追踪。命中、**1.0 威力原生爆炸**、伤害（蓝球本体为 `8 + 目标最大生命×7%`）、治疗与烙印均沿用灾变蓝球的原生代码；切回蓝球后不再继承紫球的 `10 + 最大生命×20%` 伤害与 2.0 威力爆炸。
  - 实现：`UnburnedSoulModifier` 以服务端 `ACTIVE_CHARGES` 保存每次蓄力的手、工具、起点、最后心跳和锚点；`SoulSigilManager` 持有固定法阵并独立结算伤害脉冲，`SigilAnchor` 在释放移除实体前保存位置与半径。死亡、退出、换维度、取消蓄力与关服时清理；异常中断存档的未管理法阵会在加入世界时取消，不留下永久伤害区域。数值改由 `[unburned_soul]` 配置节控制（见“数值配置”）。

## 服务端版相对双端版的改动清单

| 原双端版内容 | 服务端版处理 |
|---|---|
| `ClientEvents.java`（80 行：熔岩雾 `RenderFogEvent`、反射读取匠魂按键、客户端 tick 发包） | 整文件删除；雾效不再提供，按键改由服务端 Mixin 观察匠魂既有调用。 |
| `ModNetwork.java`（20 行）、`ToggleScorchingMessage.java`（24 行） | 整文件删除，无本模组自定义网络通道/包。 |
| `ModFluids.java`（23 行：自建流体及自动衍生的流体方块、桶） | 整文件删除；`TinkersCataclysm` 构造器只注册 Tinkers 静态强化。 |
| 自建流体 blockstate/model、bucket 模型、4 个动画贴图文件、Forge/匠魂流体标签 | 全部从服务端 jar 移除，素材目录整个迁往可选资源包且剔除流体贴图。 |
| 熔融/浇筑/锭铸模共 5 个配方 | 全部删除；替换为 1 个 `tconstruct:material` 原料映射，材料改为 `craftable: true`、`tier: 1`，由匠魂原版部件制作台配方制作 14 种部件。 |
| 双端 jar 直接提供 12 个强化文本与材料渲染 | jar 内仅留下 13 个动态显示占位数据与 1 个隐藏翼标记强化；文本/材质渲染迁入可选资源包。 |
| 默认双端模组校验 | `mods.toml` 的 `[[mods]]` 增加 `displayTest="IGNORE_ALL_VERSION"`，让客户端不要求安装此仅服务端模组。 |
| 未注册 Mixin | 新增 `com.tinkerscataclysm.mixin.InteractionHandlerMixin` 与 `tinkers_cataclysm.mixins.json`；jar 清单写入 `MixinConfigs`。 |

其余战斗、治疗、防御、移动、材料特性与 10 个强化配方的数值/适用条件保持不变。

## 已知边界

1. **熔岩明视没有熔岩雾效**：原效果是 `EntityViewRenderEvent.RenderFogEvent` 的纯客户端渲染，服务端不能通过原版网络包向未安装本模组的客户端下发等价雾效修改。服务端版只保留“攻击附加炽热烙印（10 秒冷却）”。游戏内中英文文本严格采用用户最终定稿的中文及逐条同步的英文，不追加服务端版注记或其他说明；该限制只在本文档中说明。
2. **灼伤大气的按键依赖腿部匠魂护甲**：见上；否则不会切换，但默认开启本身及鞘翅飞行钩子仍正常。
3. **资源包需要部署或客户端手动启用**：未启用时服务端机制仍可玩，但界面文本/材料外观不完整；jar 不会也不能代替客户端资源包。
4. **旧存档不可无损保留旧流体**：从早期含自建流体的版本或双端版升级，需接受 Forge 清理缺失注册项；建议新开世界或先备份。
5. **客户端侧的匠魂工具重建只认识数据驱动定义**：未安装本模组的客户端会在收到工具栈时按数据驱动的动态占位重建 `tic_stats`/`tic_modifiers`/`tic_volatile_data`。因此依赖服务端静态类的客户端显示（如灾变派生的词条、其属性加成数值、稀有度与白色耐久条等）在未装本模组的客户端上可能回退或不显示；实际伤害、防护、触发与飞行判定仍由服务端静态类执行。0.2.12 用数据驱动的 `scorching_atmosphere_wings` 修复了直接阻塞鞘翅起飞的 `ELYTRA` 易变标记问题，正常游玩不受影响。`/tcat_selftest` 覆盖的是服务端行为；资源包与工具提示的客户端观感仍建议进服后目视确认。
6. **0.2.14 的熔岩行者（真实方块版）与 0.2.14 的配置化改动尚未在图形客户端内重新实机复测**：17 项服务端集成自检、真实 `ItemStack.use` 路径、数据校验与 clean 构建均已通过；转换集合/排除条件（上方阻挡、流动熔岩、实体占位、水）、`scheduleTick` 60–120 tick、潜行/飞行/无重力/空中不转换与伤害隔离均由 `FakePlayer` 自检覆盖。实际手感（延迟下的转换时机、跳跃、熔岩流动更新与融化节奏）仍需进服确认。
7. **不要把本模组 jar 放进客户端 `mods`**：它是仅服务端版，正确的客户端只需要匠魂、地幔、灾变等既有依赖。0.2.11 起的未焚之魂按无本模组客户端设计，不再依赖客户端缺失的使用时长/动作钩子；逻辑客户端副本仍不会启动服务端蓄力。正确且受支持的部署方式仍是独立专用服务器安装本 jar，客户端不要安装 `tinkers_cataclysm`。

## 开发与验证

### 数据与视觉校验

- 11 个自有配方（10 个强化 + 1 个材料映射）的材料、数量、槽位、适用条件、最高等级均通过解析核对；确认材料为 1 级、可制作、六类属性与三材料特性完整，13 个显示占位与 1 个隐藏翼标记强化成功加载，无客户端源码、自有流体或冶炼配方残留。
- 资源包通过格式、双语全文、生成配置、法阵无雾化着色器与贴图完整性校验：3 张 32×32 调色板素材以及按匠魂 3.7.2 部件清单生成的 120 张腾炎专属 PNG 全部存在、尺寸正确；`rendertype_beacon_beam.fsh` 不包含雾化混合，配套 `.json` 不再传入雾 uniform；成品 zip 内容与 `resourcepack/` 逐字节一致。
- 材质生成算法经过对照：按同一步骤重算匠魂自带的 120 张皇后史莱姆成品，逐像素 120/120 完全一致；预览中的组装与单件样图即由本次生成的腾炎 PNG 制作。

### 专用服务端与 RCON 自检

- 启动：`gradlew.bat runServer --offline --console=plain`（本地开发运行；`--nogui`）。
- 开发运行时类路径是目录而非最终 jar，因此 Gradle 的 `server` run 额外传入 `--mixin.config tinkers_cataclysm.mixins.json`；最终 jar 则由 `META-INF/MANIFEST.MF` 的 `MixinConfigs` 让 Mixin 自动发现（清单已校验）。
- 调试日志确认：`Registering mixin config: tinkers_cataclysm.mixins.json`、`Preparing tinkers_cataclysm.mixins.json (1)`、`Mixing InteractionHandlerMixin from tinkers_cataclysm.mixins.json into slimeknights.tconstruct.tools.logic.InteractionHandler`。
- 干净测试世界启动成功：Tinkers 日志为 `Loaded 108 dynamic modifiers`（Tinkers 原有 94 个 + 本模组 13 个显示占位 + 1 个隐藏翼标记）；48 个材料照常加载。一次初次配置的空 `modules` 占位失败已定位并修复，最终世界与日志无本模组加载错误。
- 通过 RCON 管理运行中的专用服务端，管理员命令 `/tcat_selftest` 在最终 0.2.14 源码上运行一次并给出 **17/17 passed**（存档日志 `docs/verification/server-selftest-0.2.14.log`），随后 `stop` 正常关服、端口关闭。
- 17 项自检：
  1. 注册项/材料数据：tier 1、`craftable`、材料定义与六类属性、13 个静态强化及其 hooks；服务端没有本命名空间的自定义物品/方块/流体；`ModifierManager.getValue` 解析为真实服务端类且 13 个 `ComposableModifier` 显示占位与隐藏翼标记已由数据包加载。
  2. 灾变：腾炎绑定结（`tconstruct:extra`）材料属性带灾变；仅装灾变时，工具实际特质列表只有灾变，没有 `tconstruct:netherite` 或 `tconstruct:unbreakable`。属性 NBT 与同材料、直接安装下界合金+不毁的参照工具一致，`tconstruct:indestructible`（物品不毁于火焰/熔岩）标记存在，`ToolDamageUtil.damage` 无法对灾变工具造成耐久损失、无灾变基准对照则会正常损失耐久；虚空侵蚀不派生，也不获得这些效果。逐个验证其余 11 个既有修正都派生 1 层灾变，并实际获得火焰免疫与耐久提升；两来源、三来源以及“已带灾变再加派生来源”均只保留 1 层灾变，原有真实的 Netherite/Unbreakable 升级不会被覆盖或丢失。
  3. 部件制作台：原料配方将腾炎锭解析为 ignitium、1 锭=1 单位；用匠魂真实的 `PartRecipe.partialMatch/matches/assemble` 和通用模板逐项验证 14 种可用图案及成本，产物材料均为 `tinkers_cataclysm:ignitium`；弓弦不在可用列表。
  4. 11 个自有配方数量正确、10 个 `ModifierRecipe` 解析后的材料数量/槽位/最高等级正确；熔岩行者已从护腿升级迁为靴子能力，无冶炼/浇筑/熔化配方。
  5. 炽热烙印叠层上限 5、15 秒/层；炽魂的暴击/满蓄力弓触发；燃烧之血回复；狂躁 +1/+2 与原有力量恢复；熔铸火焰 18/30 tick 剩余时 20 伤害变 8 并重置 30 tick；熔岩明视烙印与 10 秒冷却；火环点燃/20% 烙印；虚空侵蚀每级 +3%。
  6. 未焚之魂（0.2.11 服务端心跳架构）：用真实 `ItemStack.use` 开始蓄力后，自检明确验证服务端 `isUsingItem()==false`（模拟无本模组客户端原版预测被丢弃的路径），且工具没有匠魂 active modifier/旧 CHARGING NBT。按住期间每隔 `HOLD_REQUEST_INTERVAL_TICKS=5` tick 再发真实右键请求：不重置起点，第 29 tick 仍无法阵，原按下后的第 30 tick（1.5 秒）生成真实蓝色等待态 `Flame_Strike_Entity`，初始半径约 1.545 格。停止请求后，直到 `HOLD_TIMEOUT_TICKS=5` tick 仍保持蓄力，下一 tick 才由服务端判定松开、移除法阵并应用完整 10 秒冷却；从最后一次确认请求的 tick 计算蓄力时长，因此测试得到精确的 0.3 威力，不会把等待超时的空转计入强化。开始即零移速、击退抗性 +0.5、受伤减半；把玩家移动 1 格/抬高并赋速度，以及蓄力到 60 tick 后移动 7 格再赋速度，均只被服务端拉回水平 X/Z 锚点，Y 位移和竖直速度保留，同时验证原视角旋转（yaw 37.5 / pitch 18.25）不变；临时属性在结束/取消/死亡/退出/换维度时移除。法阵每 10 tick 对范围内目标造成恰好 3 点伤害，9 tick 不重复、第 10 tick 再造成 3 点，并以确定性随机种子验证 15% 烙印判定成功只加一层、失败不加层；范围外不受伤。松手释放从固定法阵中心爆炸：旧 2.25 格爆炸够不到但新 2.835 格半径内含的目标受伤，超出新半径的目标与施放者不受伤。强化暴击在玩家头顶上方 2 格生成蓝色 `Ignis_Fireball_Entity`；前 9 tick 未武装、仅每 tick 上浮 0.025 格，共 0.225 格，水平不漂移；第 10 tick 才朝目标当前中心发射并命中、伤害目标；第二枚火球在第 4 tick 清内存索引后从持久数据恢复，丢失目标仍按原进度上浮、第 10 tick 不取消并朝最后已知目标中心发射。最后验证正常释放与仅 25 tick 心跳的短蓄力都进入 10 秒冷却、冷却中无法再蓄力，且短蓄力不爆炸、不进入强化。
  7. 灼伤大气：默认启用、ELYTRA 标记；`reconcile` 会为旧胸甲补入数据驱动的 `scorching_atmosphere_wings`（`ComposableModifier`），关闭能力时该标记从 `tic_upgrades` 移除、胸甲 `canElytraFly` 立即变 false，再次开启恢复；创造模式且有 `mayfly/flying` 时启用能力会暂时让出创造飞行且保留 ELYTRA，关闭能力恢复 `mayfly`，再次开启重新让出；直接调用匠魂服务端 `InteractionHandler.startArmorInteract(fake, LEGS, NORMAL)`（即 `TinkerControlPacket` 到达后的同一服务端入口）同样触发切换。
  8. 熔岩行者（1.18.2 灾变熔化下界岩式，按配置值）：护腿上的旧位置不触发，靴子层才激活；在高空 11×11 熔岩池自检中，`LavaWalkerManager.tick` 按默认配置恰好把圆形半径 4 内 42 个合法熔岩源替换成 `cataclysm:melting_netherrack`（`age=0`），逐个验证 `scheduleTick` 已排期，并验证不传送、不改玩家速度；上方有方块、流动熔岩（`LEVEL=2`）、僵尸占位的格不被替换；潜行、创造飞行、无重力、空中不转换；移开上方遮挡后潜行仍不替换、取消潜行后立即替换；水不替换；激活时 `LivingAttackEvent(LAVA)` 被取消且 300 tick 着火被清零，潜行时不取消。灵锻与骇人之恶的半径 6 命中旧 4 格之外、8 格处不命中，灵锻 80 tick 冷却与骇人之恶低血量增益/冷却正常。
- 自检在无玩家专用服务端中以 Forge `FakePlayer` 运行，验证的是服务端行为、数据载入与 Mixin 桥接。**客户端实际碰撞预测与画面手感不能由 `FakePlayer` 验证**，仍需图形客户端实机确认；本次没有把源码推演或 FakePlayer 自检当作图形客户端验收。

### 最终产物校验值

| 产物 | 字节数 | 校验值 |
|---|---:|---|
| `tinkers_cataclysm-0.2.14.jar` | 134817 | SHA-256 `2bb7435d010c61fdfeb0706d5e35e59d839b92903470940b98fb859633021ff4` |
| `tinkers_cataclysm-server-resources-0.2.14.zip` | 82774 | SHA-256 `adacbfe181cf8ac032c1b6983365e2d35c77b21a9732ab064e534f82de431269`；SHA-1 `d3af8848cbbaa93fd323fd5e616259dcb27fa869` |

发布构建：`gradlew.bat build --offline`。0.2.14 的核心变更包括：① 全部特性数值改为 Forge 通用配置 `config/tinkers_cataclysm-common.toml`（新 `TCConfig`，12 个配置节；默认值与 0.2.13 一致；`/tcat_selftest` 已改为读取当前配置）；② 材料数值按用户定稿更新，头部采掘等级改为下界合金级 `minecraft:netherite`（头部 1650/8/4，手柄 1.2/1.5/0.85/1.35，弓臂 1650/-0.4/0.3/0，弓把 1.2/0/4，修复套件 825）；③ 保留 0.2.13 的熔岩行者熔化下界岩实现与 0.2.12 的灼伤大气隐藏翼修复；④ 资源包元数据版本标记修正为 0.2.14，资源包哈希随本次重建更新。

### 仓库目录

- `src/main/java/com/tinkerscataclysm/`：26 个 Java 源文件（服务端逻辑、注册、配置、Mixin、自检）。
- `src/main/resources/`：仅数据包（配方/材料/强化占位）、`mods.toml`、Mixin 配置与模组图标；无 `assets/`、无旧流体文件。
- `resourcepack/`：可选客户端显示资源包源码（中文为用户最终定稿，英文逐条同步；含材质生成配置、3 张调色板素材、120 张腾炎专属 PNG 与法阵无雾化着色器覆盖）。
- `docs/ignitium-material-preview.png`：README 使用的材质效果预览图。
- 构建输出、缓存、测试世界与本地依赖 jar 不纳入版本控制；维护中的 tools 校验工具与 docs 验证资料纳入版本控制；克隆后需按上表准备 `local-mods/` 才能本地构建。
- `/tcat_selftest` 仍保留在发布 jar 中，仅权限等级 2 可执行；若正式服不希望暴露，可在发布前移除 `SelfTestCommand`。
