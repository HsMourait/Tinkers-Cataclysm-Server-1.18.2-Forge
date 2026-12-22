要说的是，下面全是GPT写的；这个服务端模组是某种根据私人需求而定制的，所以真正发布的应当是另外一个相似内容的双端模组，不过，1.18大概也就到这了。


# Tinkers' Cataclysm Server

Minecraft 1.18.2 / Forge 40.3.0 的匠魂 3 × 灾变兼容模组，当前版本 **0.2.14**。

本工程提供腾炎材料、13 个材料特性与强化，以及可选的客户端显示资源包。模组 jar 安装在服务端，客户端安装原有依赖并按需启用资源包。

## 版本边界

- 本仓库只维护 **服务端版**，远程仓库为 [HsMourait/Tinkers-Cataclysm-Server-1.18.2-Forge](https://github.com/HsMourait/Tinkers-Cataclysm-Server-1.18.2-Forge)。
- 双端版 0.3.0 位于相邻的 `Tinkers' Cataclysm-1.18.2-Forge` 工程，当前仍独立开发，未合并到本仓库。
- 两个版本使用相同的 modId `tinkers_cataclysm`，不能同时放进同一侧的 `mods/`。

## 从这里开始

- 查看安装方式、配方与全部效果，阅读 [详细说明](docs/DETAILS.md)。
- 查找功能的代码位置，阅读 [项目地图](docs/PROJECT.md)。
- 了解本轮删除内容、验证结果和遗留问题，阅读 [清理记录](docs/CLEANUP.md)。
- 旧版测试清单和调参记录保存在 [历史资料](docs/history/README.md)。

## 构建与校验

Java 源码使用 JDK 17。Gradle Wrapper 固定为 9.5.1，本机已验证的 Gradle 启动环境为 JDK 21，另需安装 JDK 17 供编译工具链使用。不要仅凭系统 PATH 中的 `java` 判断环境，Wrapper 优先使用 `JAVA_HOME`。

`local-mods/` 为本地 Maven 仓库，需包含下列 jar 及对应 POM，目录结构为 `local/mods/<artifact>/<version>/`。

| artifact | version |
|---|---|
| mantle | 1.18.2-1.9.54 |
| tconstruct | 1.18.2-3.7.2.167 |
| cataclysm | 1.18.2-0.51 |
| citadel | 1.18.2-1.11.3 |

在 PowerShell 中执行下列命令。Python 命令使用可用的 Python 3 解释器。

```powershell
.\gradlew.bat build --offline --console=plain
python tools/validate_data.py
python tools/validate_artifact.py
```

`--offline` 适用于依赖已缓存的机器。首次构建需要准备本地模组依赖，并允许 Gradle 获取其余构建依赖。

| 输出 | 用途 |
|---|---|
| `build/libs/tinkers_cataclysm-0.2.14.jar` | 发布到服务端 mods 目录 |
| `build/libs/tinkers_cataclysm-server-resources-0.2.14.zip` | 客户端可选显示资源包 |
| `build/devlibs/` | 开发中间产物 |

修改版本号的入口为 `gradle.properties`。产物校验工具会自动读取该文件。

## 开发服务器

```powershell
.\gradlew.bat runServer --offline --console=plain
```

也可双击 `start-test-server.bat`。运行配置和测试世界位于 `run/`，本轮完整保留。

**当前运行配置存在外部访问风险。** `run/server.properties` 的 `server-ip` 为空、`online-mode=false`，并开启 RCON。游戏端口为 25575，RCON 端口为 25576。实际可达范围取决于网络与防火墙，启动脚本本身不会限制为本机。请勿在未检查这些配置时直接用于公开服务器。本轮未改动现有配置或密码。

游戏内 `/tcat_selftest` 需要权限等级 2，会创建测试实体并临时修改世界中的测试区域，宜在测试世界执行。Gradle 的 `test` 当前没有测试源，不会运行这 17 项集成自检。

## 当前验证边界

当前仓库已完成离线构建、源码数据校验和产物内容校验。保存的 [17/17 服务端自检日志](docs/verification/server-selftest-0.2.14.log) 来自 2026-12-18，记录的是最终 0.2.14 源码。熔岩行者的客户端预测、移动手感和图形表现仍需实机确认。

![腾炎材质预览](docs/ignitium-material-preview.png)
