# 项目地图

本目录对应服务端版 0.2.14。双端版 0.3.0 在相邻工程中继续开发，服务端版的代码、资源和版本号不要与双端工程混合复制。

## 文件职责

| 路径 | 作用 | 维护方式 |
|---|---|---|
| `src/main/java/com/tinkerscataclysm/` | 26 个 Java 源文件 | 正式源码，保留 |
| `src/main/resources/` | 配方、材料属性、显示占位、Mixin 配置和元数据 | 随 jar 发布 |
| `resourcepack/` | 双语文本、材质、贴图与光束着色器覆盖 | 单独打包 0.2.14 zip |
| `tools/` | 数据校验、产物校验、材质生成、RCON 辅助工具 | 纳入 Git，保留可复现能力 |
| `docs/` | 当前说明、预览及有价值的历史记录 | 纳入 Git |
| `gradle/`、`gradlew*` | 构建 Wrapper | 构建所需，保留 |
| `local-mods/` | 四个第三方模组的本地 Maven 仓库 | 本地依赖，禁止当缓存删除 |
| `run/` | 开发服配置、世界、日志和运行资源 | 本轮未修改，删除前备份世界 |
| `build/` | 构建输出与模组开发插件的中间依赖 | 可再生成，本轮保留当前产物及有用缓存 |
| `.gradle/` | 本项目 Gradle 缓存与锁 | 本轮保留，构建运行中勿删 |
| `.git/` | 提交历史 | 保留 |

## 功能入口

| 要修改的内容 | 主要位置，相对于 Java 包目录 |
|---|---|
| 模组入口、配置注册 | `TinkersCataclysm.java` |
| 强化注册 | `registry/Modifiers.java` |
| 特性配置与默认值 | `config/TCConfig.java` |
| 单个强化行为 | `modifiers/` |
| 伤害、治疗等事件分发 | `events/CombatEvents.java` |
| 熔岩变为熔化下界岩 | `logic/LavaWalkerManager.java` |
| 狂躁状态维护 | `logic/ManiaManager.java` |
| 魂焰法阵与火球 | `logic/SoulSigilManager.java`、`logic/SoulFlameEffects.java` |
| 原灾变内容适配 | `compat/CataclysmCompat.java` |
| 匠魂交互入口桥接 | `mixin/InteractionHandlerMixin.java` |
| 游戏内自检 | `test/SelfTestCommand.java`、`test/SelfTests.java` |

材料属性位于 `src/main/resources/data/tinkers_cataclysm/tinkering/materials/`，配方位于同一命名空间的 `recipes/`。客户端文本位于 `resourcepack/assets/tinkers_cataclysm/lang/`。

配置中的 12 节分别控制 blazing_soul、mania、burning_blood、lava_sight、fire_ring、molten_flame、monstrous、soul_forging、void_erosion、lava_walker、unburned_soul 和 cataclysm。材料属性仍由 JSON 数据定义。

## 常见修改流程

1. 修改 Java 行为时，核对配置默认值和 `SelfTests` 中对应断言。
2. 修改配方、材料属性时，同步 `tools/validate_data.py` 与游戏内数据断言。
3. 修改翻译时，同步两种语言及 `tools/expected_locales.json`。这份 fixture 保留此前定稿文本，避免无意覆盖。
4. 修改材质生成逻辑时，使用 `python tools/generate_ignitium_textures.py`。需要 Pillow 和本地依赖 jar，预览直接输出至 `docs/ignitium-material-preview.png`。
5. 执行数据校验、构建、产物校验。涉及玩法时，在测试世界执行 `/tcat_selftest`，再做客户端实机验证。

## 验证工具的含义

- `validate_data.py` 核对源码中的配方、材料、强化显示占位、语言与资源包结构。部分断言锁定当前产品规格，规格变动后需要主动同步。
- `validate_artifact.py` 检查成品 jar 的内容边界和元数据，逐文件比较 zip 与资源包源码。它不能证明 Java 字节码一定来自当前源码，需要配合重新构建。
- `/tcat_selftest` 在 Minecraft 服务端执行 17 项集成测试。它会生成实体、临时改方块，并尝试恢复现场。不要在重要世界里把它当作只读检查。
- `rcon.py` 连接本地开发服执行管理命令。密码由 `TCAT_RCON_PASSWORD` 环境变量提供，默认连接 127.0.0.1 的 25576 端口。

## 已识别的维护问题

- `SelfTests.java` 约 100 KB，随正式 jar 发布。此次保留既有功能，未来可考虑拆分测试职责或独立开发源集。
- 可选资源包覆盖原版信标光束着色器，也影响共享该着色器的其他光束。保留现有外观方案，具体行为见详细说明。
- 当前没有独立 JUnit 测试源。构建成功与游戏内测试通过需要分别记录。
- 开发服的空监听地址、离线模式和 RCON 设置需要在公开部署前检查。
