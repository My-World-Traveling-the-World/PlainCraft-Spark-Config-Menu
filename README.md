<div align="center">

# PlainCraft Spark Config Menu

**为 Spark 的 Mod Menu 条目提供仅限本次会话的后台性能分析开关**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)
![Loader Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)
![Java 21+](https://img.shields.io/badge/Java-21%2B-ED8B00?style=flat-square)
![Version 0.2.0-local](https://img.shields.io/badge/Version-0.2.0--local-2F81F7?style=flat-square)
![Environment Universal](https://img.shields.io/badge/Env-%E5%8F%8C%E7%AB%AF-555555?style=flat-square)
![License 未声明](https://img.shields.io/badge/License-%E6%9C%AA%E5%A3%B0%E6%98%8E-lightgrey?style=flat-square)
[![GitHub Stars](https://img.shields.io/github/stars/My-World-Traveling-the-World/PlainCraft-Spark-Config-Menu?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Spark-Config-Menu/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/My-World-Traveling-the-World/PlainCraft-Spark-Config-Menu?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Spark-Config-Menu/issues)

</div>

---

## 简介

`PlainCraft Spark Config Menu` 是面向「云游四海」整合包的独立 Fabric 辅助模组，在不修改 Spark 原版 JAR 的前提下，为 Mod Menu 中的 Spark 条目挂载 Cloth Config 设置界面，用于安全控制 `backgroundProfiler`（后台持续性能分析）的临时开关。

在配备 Chunky、C2ME 及高频 G1GC 回收的整合包环境下，长期开启 Spark 后台全线程采样会增加 `ThreadDump` 与 safepoint 停顿压力。本模组确保每次重新启动游戏时自动将其重置为关闭，同时保留会话内即时调试的灵活性。

## 核心特性

- **启动强制复位**：通过 Fabric `preLaunch` 入口在每次启动时将 `config/spark/config.json` 中的 `backgroundProfiler` 复位为 `false`。
- **双挂载配置界面**：通过 Mod Menu API 同时为自身及 `spark` 条目（`parent = "spark"`）提供 Cloth Config 开关界面。
- **主菜单预置与局内热切换**：
  - 主菜单开启后，保存配置并在打开本地单人世界时生效；
  - 进入本地世界后开启或关闭，通过集成服务端线程热更新 `BackgroundSamplerManager` 状态并启停后台采样器。
- **不干扰手动采样**：仅管理 `isRunningInBackground` 为 `true` 的后台采样器，手动执行的 `/spark profiler` 命令与采样任务保持原样不受影响。
- **配置文件原子写入与容错**：使用 `.plaincraft.tmp` 临时文件与原子替换写入配置；遇到格式损坏的 JSON 文件时自动备份为 `config.plaincraft-broken-<时间戳>.json` 后重建。

## 工作流程

```mermaid
flowchart TD
    A["游戏启动 (preLaunch)"] --> B["SparkConfigPreLaunch.onPreLaunch"]
    B --> C["读取或创建 config/spark/config.json"]
    C --> D["强制重置 backgroundProfiler = false"]
    E["玩家在 Mod Menu 打开 Spark 设置"] --> F["SparkConfigModMenu 保存会话开关"]
    F --> G{"是否存在本地集成服务端?"}
    G -- "否 (主菜单)" --> H["仅写入 config.json，待开档生效"]
    G -- "是 (游戏内)" --> I["server.execute 调用 SparkRuntimeController"]
    I --> J{"开关状态与当前采样器"}
    J -- "开启且无活跃采样器" --> K["启动后台采样器"]
    J -- "关闭且当前为后台采样器" --> L["停止后台采样器"]
    J -- "当前为手动 /spark profiler" --> M["保持手动采样器不变"]
```

## 模组信息与依赖

| 项目 | 值 |
| --- | --- |
| **Mod ID** | `plaincraft_spark_config_menu` |
| **当前版本** | `0.2.0-local` |
| **运行环境** | `*`（启动复位可在双端执行，界面与热切换面向客户端集成服务端） |
| **强制依赖** | `fabricloader >= 0.16.0`、`minecraft = 1.21.1`、`java >= 21`、`spark *` |
| **建议搭配** | `modmenu *`、`cloth-config *` |
| **元数据定义** | [fabric.mod.json](src/main/resources/fabric.mod.json) |

## 构建说明

本工程使用 **Gradle + Fabric Loom（Official Mojang Mappings）** 与 **JDK 21** 构建。

> **环境提示**：[build.gradle](build.gradle) 当前通过 `instanceMods` 变量从本地整合包目录检索 `modmenu` 与 `cloth-config` 的 Fabric JAR 作为 `modCompileOnly` 依赖。在其他环境构建前，请确保对应目录下存在匹配版本的 JAR 或按本地路径调整依赖配置。

```powershell
.\gradlew build
```

构建产物位于 `build/libs/plaincraft-spark-config-menu-0.2.0-local.jar`。

## 目录结构

```text
plaincraft-spark-config-menu/
├── .github/
│   ├── ISSUE_TEMPLATE/
│   │   ├── bug_report.md
│   │   └── feature_request.md
│   └── PULL_REQUEST_TEMPLATE.md
├── src/main/
│   ├── java/local/plaincraft/sparkconfig/
│   │   ├── SparkConfigModMenu.java        # Mod Menu + Cloth Config 设置界面
│   │   ├── SparkConfigPreLaunch.java      # preLaunch 启动复位入口
│   │   ├── SparkConfigStore.java          # spark/config.json 原子读写与损坏备份
│   │   └── SparkRuntimeController.java    # 反射热启停 Spark 后台采样器
│   └── resources/
│       └── fabric.mod.json
├── build.gradle
├── gradle.properties
└── settings.gradle
```

## 许可证

本仓库源码与构建配置中未包含 `LICENSE` 文件，[fabric.mod.json](src/main/resources/fabric.mod.json) 亦未声明 `license` 字段（**未声明**），仅限 PlainCraft /「云游四海」整合包内部维护与使用。
---

## 🧩 云游四海生态

本项目属于 **[云游四海（PlainCraft）](https://github.com/My-World-Traveling-the-World)** Minecraft 1.21.1 Fabric 开源模组生态：

- 🌏 **[云游四海组织主页](https://github.com/My-World-Traveling-the-World)** — 全生态 44 个公开模组/组件索引与世界生成架构总览
- 🔌 **[PlainCraft-Worldgen-API](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API)** — 公共世界生成与负载协同前置契约（`roadweaver_api`）
- 🌊 **[Streams-Reflowing](https://github.com/My-World-Traveling-the-World/Streams-Reflowing)** → 🏯 **[PlainCraft-Great-Wall](https://github.com/My-World-Traveling-the-World/PlainCraft-Great-Wall)** → 🛤️ **[Roadweaver-Remastered](https://github.com/My-World-Traveling-the-World/Roadweaver-Remastered)** — 主世界严格串行生成核心三部曲
