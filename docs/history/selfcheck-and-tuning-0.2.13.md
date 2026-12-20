# 0.2.13 · 全模组自检结果 + 数值修改地图

自检时间：2026-12-18 04:04:54（服务端在线，HsMourait 在线期间通过 RCON 执行 `/tcat_selftest`）。
环境：MC 1.18.2 / Forge 40.3.0 / Tinkers 3.7.2.167 / Mantle 1.9.54 / Cataclysm 0.51 / Citadel 1.11.3。
构建：`build/libs/tinkers_cataclysm-0.2.13.jar`，SHA-256 `f380c175558ae9967100c2ad1d4db0411cec38f76c90e7a361b86b38cc45a102`。

## 结果

- `/tcat_selftest` → **17/17 passed**（log 04:04:54.980–.982）；latest.log 无 ERROR/Exception。
- 启动：`Loaded 108 dynamic modifiers and 17 modifier redirects`、`Loaded 48 materials`。
- 运行中 `latest.log` 无 ERROR。

| 清单项 | `/tcat_selftest` 对应 | 结果 |
|---|---|---|
| §0 注册/材料数据/13 强化 hooks | registries and material data | PASS |
| §1 部件图案 + 成本（14 个，无弓弦） | craftable tier 1 material at the Part Builder | PASS |
| §1 材料属性数值 1600 / 8.5 / 3.75 等 | selftest 未逐项断言，按 stats JSON 对数 | 数据一致 |
| §1 灾变（下界合金+不毁）与派生 | Cataclysm binding, built-in gifts and derivation | PASS |
| §1 11 个配方（材料数/槽位/等级） | all 11 recipes present with no smeltery recipes | PASS |
| §2 炽魂（暴击/满蓄） | Blazing Soul crit and full draw | PASS |
| §2 烙印叠层上限 | blazing brand stacking | PASS |
| §2 狂躁（阈值/恢复） | Mania Strength levels and restore | PASS |
| §3 燃烧之血治疗 | Burning Blood healing | PASS |
| §3 熔岩明视（烙印+冷却） | Lava Sight brand and cooldown | PASS |
| §3 火环（点燃+烙印） | Fire Ring ignition and brand | PASS |
| §3 虚空侵蚀（+3%/级） | Void Erosion scaling | PASS |
| §3 骇人之恶（低血爆发） | Monstrous low-health blast | PASS |
| §3 灵锻（震击+冷却） | Soul Forging quake and cooldown | PASS |
| §3 未焚之魂（蓄力/爆炸/强化火球） | Unburned Soul charge, explosion and crit empowerment | PASS |
| §4 熔铸火焰（动态减伤公式） | Molten Flame dynamic DR formula | PASS |
| §4 熔岩行者（熔化下界岩） | Lava Walker melting-netherrack shelf | PASS |
| §4 灼伤大气（开关+ELYTRA） | Scorching Atmosphere toggle and elytra flag | PASS |
| §5 资源包 / 客户端观感 | 不在 FakePlayer 自检范围 | 需实机/目视 |

手工感受项（手感、画面、粒子观感、延迟、多人可见）仍需实机确认。

## 数据在哪改

### A. 数据文件（JSON，改完重启生效）

| 要改什么 | 文件 |
|---|---|
| 材料六类属性（1600 / 8.5 / 3.75 / 1.15 …） | `src/main/resources/data/tinkers_cataclysm/tinkering/materials/stats/ignitium.json` |
| 材料 tier / craftable / sortOrder | `.../tinkering/materials/definition/ignitium.json` |
| 哪个部位带哪条特性 | `.../tinkering/materials/traits/ignitium.json` |
| 10 个强化配方：输入材料、`amount_needed`、`slots`、`max_level`、`tools.tag` | `.../recipes/tools/modifiers/ability/*.json`（6 个）/ `upgrade/*.json`（4 个） |
| 1 腾炎锭 = 1 材料单位 | `.../recipes/tools/materials/ignitium/ingot.json` |

### B. 强化数值（Java）

| 强化 | 要改的值（当前值） | 文件:行 |
|---|---|---|
| 炽魂 | 每层 15s（`BRAND_TICKS`）；上限 5（`MAX_STACKS`） | `modifiers/BlazingSoulModifier.java:26-27` |
| 狂躁 | 阈值 0.33 → +2，0.66 → +1 | `logic/ManiaManager.java:40-41` |
| 燃烧之血 | `5.0f * level`（=5×烙印层数） | `modifiers/BurningBloodModifier.java:49` |
| 熔岩明视 | 冷却 200t（`COOLDOWN_TICKS`）；+1 层 15s / 上限 5 | `modifiers/LavaSightModifier.java:17`, `:25` |
| 火环 | 烙印概率 0.20；着火 5s；烙印 15s / 5 层 | `modifiers/FireRingModifier.java:17`, `:27`, `:30` |
| 熔铸火焰 | 窗口 `10 * totalLevel` tick；减伤比例 = 剩余/窗口 | `events/CombatEvents.java:81`（公式 75–78） |
| 骇人之恶 | 冷却 350；半径 6.0；爆炸 1.0；前移 0.75；触发血线 0.5；伤害 = 攻击×0.5；击退 1.5 / 0.15；Monstrous 200t | `modifiers/MonstrousModifier.java:23,25,26,27,34,38,45,53` |
| 灵锻 | 冷却 80；半径 6.0；血线 0.5；伤害 = 攻击属性；Y 速度 ×2；点燃 5s | `modifiers/SoulForgingModifier.java:30,32,52,53,61,63` |
| 虚空侵蚀 | 每级 +3% `BONUS_PER_LEVEL`；最高 5 级在 recipe JSON | `modifiers/VoidErosionModifier.java:13`；`recipes/.../upgrade/void_erosion.json` |
| 熔岩行者 | 半径 4；计划刻 60–120；浮力 0.5 / 0.08 / 0.16 | `logic/LavaWalkerManager.java:37-39`；`modifiers/LavaWalkerModifier.java:42,51,53` |
| 灼伤大气 | 无数值可调（开关 + ELYTRA 标记） | `modifiers/ScorchingAtmosphereModifier.java` |
| 灾变 | 耐久 +20%、韧性 +1、击退抗性 +0.05、攻击 +20%、采掘 +25%、弹速 +10%、工具伤害 ×0 | `modifiers/CataclysmModifier.java:31-40` |
| 灾变派生 | 派生等级 1（只派生一次） | `modifiers/CataclysmDerivedModifier.java:25,32` |

### C. 未焚之魂（单独列）

| 参数（当前值） | 文件:行 |
|---|---|
| 蓄力 30–200t；法阵半径 1.2–3.5；爆炸倍率 1.5；火球速度 0.9–1.5；头顶 +2.0；延迟 10t；上浮 0.025/t | `logic/SoulFlameEffects.java:24-36` |
| 强化窗口 `40 + 160×power` | `logic/SoulFlameEffects.java:100` |
| 法阵脉冲 10t / 3.0 伤害；烙印 15% / 200t / 5 层；Y 偏移 0.18 | `logic/SoulSigilManager.java:32-37` |
| 冷却 200t；心跳间隔 5t；松手超时 5t；确认宽限 2t；击退抗性 +0.5；移速 −100%（−1.0） | `modifiers/UnburnedSoulModifier.java:52,54,56,58,68,177` |
| 蓄力时受伤 ×0.5 | `events/CombatEvents.java:58-60` |

### D. 改数值后必须同步的地方

- `src/main/java/com/tinkerscataclysm/test/SelfTests.java` 里的硬编码断言：
  - 各强化：`testBrand` 439、`testBlazingSoul` 449、`testBurningBlood` 478、`testMania` 492、`testMoltenFlame` 520、`testLavaSight` 538、`testFireRing` 554、`testVoidErosion` 572、`testUnburnedSoul` 603、`testScorching` 952、`testLavaWalker` 1003、`testSoulForging` 1144、`testMonstrous` 1170。
  - 配方数量/槽位/最高级：`testRecipes` 331（材料数量表 348–359、槽位数 379、max level 380）。
  - 部件成本表：`testPartBuilding` 388（421–436）。
- 改描述文本：`resourcepack/assets/tinkers_cataclysm/lang/{zh_cn,en_us}.json`，并同步 `tools/expected_locales.json`（validate_data 会比对）。
- 改配方后跑 `python tools/validate_data.py`、`python tools/validate_artifact.py`（路径在 `tools/`，本地校验用，不入 git）。
- 改完：`gradlew.bat build --offline` → 起服 → `/tcat_selftest`；必要时 `gradle.properties` 升版本号。
