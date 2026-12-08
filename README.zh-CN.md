# OrbitalDeck

[English](README.md) | **简体中文**

**面向 Android 掌上设备的深空 HUD 风格桌面启动器。**

[![最新版本](https://img.shields.io/github/v/release/kashimliox/orbitaldeck?label=%E4%B8%8B%E8%BD%BD&color=63E7FF)](https://github.com/kashimliox/orbitaldeck/releases/latest)
[![许可证](https://img.shields.io/badge/license-MIT-63E7FF)](LICENSE)
[![minSdk](https://img.shields.io/badge/minSdk-26-63E7FF)](#三构建)

最新 APK 请从 [**Releases**](https://github.com/kashimliox/orbitaldeck/releases/latest) 下载——当前版本 **1.0.6**。

OrbitalDeck 是一个完整的桌面替代方案，围绕一个核心想法构建：系统外壳应当像飞船
座舱，而不是手机菜单。背景、时钟、应用网格、文件夹、Dock 全部由单个 `Canvas`
程序化绘制，因此它不携带主题引擎、不依赖图标包、也不是小部件宿主。

项目在 **Retroid Pocket Flip 2**（Android 13，1920×1080 横屏）上开发和测试，面向
16:9 的 Android 游戏掌机。

![OrbitalDeck 桌面截图](docs/screenshot.png)

*Retroid Pocket Flip 2 实机，默认青色主题：HUD 边框、实时遥测、分页与 Dock。*

**文档：** [用户手册](docs/manual.zh-CN.md) · [English manual](docs/manual.md) · [更新日志](CHANGELOG.md) · [发布流程](docs/RELEASING.md)

---

## 一、项目特征

| 项目 | 取值 |
|---|---|
| 包名 | `com.rphud.launcher` |
| 最低版本 | API 26（Android 8.0） |
| 目标版本 | API 33 |
| APK 体积 | 约 37 KB |
| 运行时依赖 | 无（仅使用 Framework API） |
| 构建方式 | `aapt2` + `javac` + `d8` + `apksigner` |
| 布局存储 | `SharedPreferences` 中的 JSON |
| 许可证 | MIT |

项目刻意不使用 AppCompat、Kotlin、Gradle 与任何第三方库。整个应用约 1500 行 Java、
6 个类，APK 与构建链都保持小而可审计。

---

## 二、功能

### 桌面

- **三页可滑动桌面。** 第一页由用户自行编排；第二、三页根据已安装应用自动生成
  （先模拟器，后其他应用）。页面位置由 HUD 指示点显示。
- **可配置网格。** 4×2、5×2、6×2、4×3、5×3，修改后立即生效并跨重启保留。
- **拖拽排序。** 长按图标拾起，拖到另一格松手即交换两者位置。
- **长按菜单。** 长按不动弹出「打开 / 应用信息 / 从桌面移除」；长按空格子弹出
  「添加应用 / 应用列表 / 设置」。
- **文件夹。** 内置 `EMULATORS` 与 `SOFT` 两个归档，成员在设置中编辑；新安装的
  应用会被自动分类归入。
- **Dock。** 四个固定位，可拖拽互换，各自带长按菜单。
- **角落按钮。** 右上角常驻「九宫格」与「齿轮」两个按钮，抽屉与设置随时一键可达。

### 个性化

- **主题色相** —— 一条色谱滑杆即可整体换色
- **单色图标** —— 所有应用统一着色，可一键恢复原始图标
- **界面语言** —— 跟随系统 / English / 简体中文，逐界面生效
- **网格与标签** —— 五种网格预设与名称显隐开关

### 实时设备数据

- 电量百分比与充电状态
- 电池温度（摄氏度）
- 处理器负载（采样自 `/proc/stat`）
- 内存占用（采样自 `/proc/meminfo`）
- 顶部设备型号

数值每 5 秒刷新，不可读时显示 `--`。

### 手势

| 手势 | 行为 |
|---|---|
| 左右滑动 | 上一页 / 下一页 |
| 上滑 | 打开应用抽屉 |
| 下滑 | 打开设置 |
| 点击 | 启动应用 |
| 长按不动 | 上下文菜单 |
| 长按拖动 | 拖拽换位 |
| 返回键 | 关抽屉 → 回上一页 → 不退出 |

### 应用抽屉

列出所有可启动应用，支持按显示名称与包名实时搜索过滤。

### 设置

网格尺寸、标签显隐、单色图标开关、主题色相、文件夹成员（已安装应用复选列表）、
应用列表刷新、界面语言与布局重置。

### 视觉系统

程序化星空、行星地平线边缘、扫描线叠层、暗角、HUD 边角框、侧边刻度、遥测文案，
以及带辉光的 24 小时时钟。所有元素以 1920×1080 设计空间为基准缩放，在其它 16:9
面板上保持比例。

### 真实遥测

界面读数显示真实设备状态，每 5 秒刷新一次：

| 字段 | 数据来源 |
|---|---|
| 剩余电量 | `BatteryManager` 容量属性 |
| 供电状态 | `ACTION_BATTERY_CHANGED` 的 plugged 字段 |
| 电池温度 | `EXTRA_TEMPERATURE`（0.1°C 为单位） |
| 处理器负载 | 两次采样的 `/proc/stat` 差值 |
| 内存占用 | `/proc/meminfo`（总量 − 可用） |
| 设备名称 | `Build.MODEL` |

`/sys/class/thermal` 下的 SoC 温区对普通应用通常不可读，因此改用电池温度并在界面上
如实标注。无法读取的字段会显示 `--`。

### 界面语言

启动器内置英文与简体中文。设置 →「语言」提供「跟随系统 / English / 简体中文」，选择
按应用保存，并通过 `attachBaseContext` 生效，桌面文字、菜单、抽屉、文件夹与设置页
全部即时切换，无需重启进程。

所有界面文案位于 `res/values/strings.xml`（英文）与
`res/values-zh-rCN/strings.xml`（中文）；新增语言只需再建一个
`values-<locale>` 目录，并在 `Lang` 中补一项。

### 配色主题

整个界面由单一色相驱动。设置 →「Accent hue」打开色谱滑杆，拖动即可整体换色：HUD
描边、时钟辉光、地平线光晕、卡片边框、对比色点缀、次级文字、背景渐变，以及单色应用
图标都会随之改变，保证任意色相下界面仍然协调。

该值以浮点数（角度 0–359）保存，默认 190°，可在选择器中一键恢复。

### 图标统一

每个已安装应用都由两层构成：统一的切角 HUD 底板，以及通过颜色矩阵转换为单色青色
渐变的原始图标。这样既能保持应用可辨识，又不会把杂色带入界面。

转换结果按包名与尺寸缓存；可在设置中关闭「HUD 单色图标」，关闭后直接显示原始图标。

### 动效

界面以 30 fps 为目标进行动画渲染，窗口不可见时自动挂起：

- 应用网格后方的双向旋转虚线环与雷达指针
- 自上而下缓慢扫过的扫描光带
- 闪烁星场与流动的侧边刻度
- 时钟辉光、地平线光晕与当前页指示点的呼吸效果
- 按压反馈：图标轻微缩小、边框提亮
- 启动闪光：打开应用前一次短暂的青色脉冲

---

## 三、构建

### 环境要求

- JDK 17 或更高（`JAVA_HOME`，或 Android Studio 自带 JBR）
- Android SDK，包含 `platforms;android-34` 与 `build-tools;35.0.0`
  （`ANDROID_SDK_ROOT` / `ANDROID_HOME`，或标准安装路径）

### 命令

```powershell
pwsh -NoProfile -File build.ps1
```

脚本会自动定位 JDK 与 SDK，完成资源编译、源码编译、dex、对齐与签名。产物：

```
build/OrbitalDeck.apk
```

首次构建会在 `keystore/debug.keystore` 生成本地签名密钥，该目录已被版本控制忽略。
构建过程不需要网络。

### 脚本执行的步骤

1. `aapt2 compile` —— 将 `res/` 编译为资源包
2. `aapt2 link` —— 结合 `AndroidManifest.xml` 链接资源并生成 `R.java`
3. `javac` —— 编译应用源码与生成的资源类
4. `d8` —— 生成 dex，最低 API 26
5. `zipalign` + `apksigner` —— 对齐并签名

---

## 四、安装

从 [Releases](https://github.com/kashimliox/orbitaldeck/releases/latest) 下载 `OrbitalDeck.apk` 安装，
或本地构建后安装：

```bash
adb install -r build/OrbitalDeck.apk
adb shell cmd package set-home-activity com.rphud.launcher/.HomeActivity
adb shell input keyevent KEYCODE_HOME
```

恢复系统桌面：

```bash
adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
```

卸载：

```bash
adb uninstall com.rphud.launcher
```

### 签名

正式发布的 APK 必须始终使用同一把密钥签名，否则 Android 会拒绝覆盖升级已安装的版本。
构建脚本会优先读取 `keystore/release.keystore`：

```powershell
$env:HUD_KEYSTORE_PASS = "<密钥库口令>"
$env:HUD_KEY_ALIAS     = "orbitaldeck"
$env:HUD_KEY_PASS      = "<密钥口令>"
pwsh -NoProfile -File build.ps1
```

若该文件不存在，脚本会退回到自动生成的调试密钥并打印警告；这类产物仅供本地测试，
无法升级正式版本。`keystore/` 目录已被 git 忽略，切勿提交。

---

## 五、代码结构

```
src/com/rphud/launcher/
  Core.java               应用仓库、图标缓存、JSON 布局存储、
                          文件夹分类、安装时同步
  HomeView.java           Canvas 桌面：背景、时钟、网格、Dock、
                          分页、拖拽、手势分发
  HomeActivity.java       全屏宿主、系统栏处理、上下文菜单、槽位读写
  AppDrawerActivity.java  应用列表与实时搜索
  FolderActivity.java     文件夹内容页
  SettingsActivity.java   网格、标签、文件夹编辑、重置
```

布局序列化为 JSON，存放在 `hud_launcher` 首选项文件的 `layout_v1` 键下。模型刻意
保持扁平——页面列表、每页的槽位列表，外加 Dock 列表与文件夹映射——便于后续做备份、
迁移与外部工具。

---

## 六、路线图

以下为已知缺口而非缺陷，按预期处理顺序排列：

1. 跨页拖拽
2. 手动新建、删除与重排页面
3. 桌面小部件宿主
4. 启动器侧图标包支持（Apex `appfilter.xml`）
5. 布局导出与导入
6. 适配竖屏与非 16:9 面板

欢迎针对以上任意一项提交贡献，详见 [CONTRIBUTING.md](CONTRIBUTING.md)。

---

## 七、验证情况

已在实机（Retroid Pocket Flip 2，Android 13）通过自动输入注入与截图比对验证：

- 安装、首次启动、进程重启后仍可用
- 从网格、文件夹、抽屉启动应用
- 翻页、抽屉与设置手势
- 长按菜单与拖拽换位
- 网格配置修改及跨重启持久化

渲染效果另与参考设计就亮度分布与 HUD 强调色覆盖率做过比对。

---

## 八、许可证

以 MIT 许可证发布，详见 [LICENSE](LICENSE)。

