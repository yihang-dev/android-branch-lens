# BranchLens / 枝览

[简体中文](#简体中文) | [English](#english)

<a id="简体中文"></a>

## 简体中文

BranchLens（枝览）是一款 Android 进程查看工具，可浏览正在运行的进程、查看资源占用，并按应用类别筛选。它支持普通模式、Root、Shizuku/ADB 和自动模式。

### 功能

- 查看进程名称、PID、RAM 占用和 CPU 使用率。
- 按应用分组进程，并展开查看同一应用的进程。
- 按用户应用、系统应用和 Linux/无包关联进程筛选。
- 搜索进程，并按 RAM、CPU 或名称排序。
- 查看进程 UID、状态、线程数、启动时间和可执行文件路径等详情。
- 在支持的设备上通过 Root 或 Shizuku 查看更完整的进程信息。
- 支持简体中文和英文，可跟随系统语言或在应用内切换。

### 数据模式

| 模式 | 说明 |
| --- | --- |
| 普通 | 使用 Android 系统 API，信息受系统限制。 |
| Root | 通过设备 Root shell 读取 `/proc`，需由 Root 管理器授权。 |
| Shizuku / ADB | 使用 Shizuku 的 shell 权限读取进程信息，需先启动 Shizuku 并授权。 |
| 自动 | 依次尝试 Root、Shizuku，并在不可用时回退到普通模式。 |

首次启动时可以选择模式；之后可在设置页更改。Root 和 Shizuku 模式不会授予 Android 应用运行时权限，授权流程由对应管理器处理。

### 下载与兼容性

从 [GitHub Releases](https://github.com/yihang-dev/android-branch-lens/releases) 下载 APK。当前发行包面向 Android 9（API 28）及以上，包含 `arm64-v8a`、`armeabi-v7a`、`x86` 和 `x86_64` 原生 ABI。

> **版本安装提示：** `0.0.1 (versionCode 1)` 低于曾发布的 `1.1 (versionCode 2)`。从 1.1 安装的设备不能直接覆盖降级安装；需要先卸载旧版。卸载可能清除应用数据。请在安装前备份重要数据。

### 构建

需要 Android Studio / Android SDK，以及项目使用的 Java 21 工具链。调试构建：

```powershell
./gradlew :app:assembleDebug
```

正式构建：

```powershell
./gradlew :app:assembleRelease
```

Release APK 需要在项目根目录配置未纳入版本控制的 `keystore.properties` 和签名 keystore。请妥善备份签名文件及密码；丢失后，无法使用同一签名身份发布可覆盖安装的更新。

### 权限与包可见性

应用使用 `QUERY_ALL_PACKAGES` 查询运行中 UID 对应的应用包信息，以区分系统应用和用户应用，并显示应用名称及图标。此权限不会弹出运行时确认对话框，但它属于应用商店需要审核用途的敏感权限。Root/Shizuku 负责读取进程数据；包查询用于将进程映射回安装的应用。

### 隐私说明

进程列表在设备本地采集与显示。应用包含 GitHub 更新检查和下载功能；仅在用户触发检查或下载时访问项目 GitHub Release。调试日志默认关闭，可在关于页的调试选项中启用。

### 技术栈

- Kotlin、Jetpack Compose
- Miuix Compose UI
- AndroidX Activity、Lifecycle
- Shizuku API

### 项目信息

- 应用 ID：`com.yihang.branchlens`
- 最低 Android 版本：Android 9 / API 28
- 源码与问题反馈：[yihang-dev/android-branch-lens](https://github.com/yihang-dev/android-branch-lens)

---

<a id="english"></a>

## English

BranchLens is an Android process viewer. It lists running processes, shows resource usage, and lets you filter processes by app category. It supports Normal, Root, Shizuku/ADB, and Automatic modes.

### Features

- View process names, PIDs, RAM usage, and CPU usage.
- Group processes by app and expand a group to inspect its processes.
- Filter user apps, system apps, and Linux or unassociated processes.
- Search processes and sort by RAM, CPU, or name.
- Inspect details such as UID, state, thread count, start time, and executable path.
- Read more complete process information through Root or Shizuku on supported devices.
- Use Simplified Chinese or English, follow the system language, or choose a language in the app.

### Data modes

| Mode | Description |
| --- | --- |
| Normal | Uses Android system APIs; the information available is limited by the system. |
| Root | Reads `/proc` through a rooted shell. Your root manager must grant access. |
| Shizuku / ADB | Uses Shizuku shell privileges. Shizuku must be running and authorized. |
| Automatic | Tries Root, then Shizuku, and falls back to Normal mode when neither is available. |

Choose a mode during first-run setup, or change it later in Settings. Root and Shizuku access are handled by their respective managers; they are not Android runtime permissions requested by BranchLens.

### Downloads and compatibility

Download APKs from [GitHub Releases](https://github.com/yihang-dev/android-branch-lens/releases). The current release targets Android 9 (API 28) and later and includes the `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` native ABIs.

> **Version installation note:** `0.0.1 (versionCode 1)` is lower than the previously published `1.1 (versionCode 2)`. Android will not install it as an in-place downgrade over 1.1. Uninstall the older version first; uninstalling may erase app data. Back up important data before proceeding.

### Build

Use Android Studio / Android SDK and the Java 21 toolchain configured by the project. Build a debug APK:

```powershell
./gradlew :app:assembleDebug
```

Build a release APK:

```powershell
./gradlew :app:assembleRelease
```

A release build requires a signing keystore and a local `keystore.properties` file in the project root. These signing files are excluded from version control. Keep secure backups of the keystore and passwords: losing them prevents future updates signed with the same identity.

### Permissions and package visibility

BranchLens uses `QUERY_ALL_PACKAGES` to resolve packages for running UIDs, distinguish system apps from user apps, and display app names and icons. It does not trigger a runtime permission dialog, but app stores may review this sensitive permission and its declared use. Root/Shizuku provide process data; package visibility maps processes back to installed apps.

### Privacy

Process data is collected and displayed locally on the device. The app includes GitHub update-check and download features; it contacts the project’s GitHub Releases only when the user checks for or downloads an update. File-based debug logging is off by default and can be enabled from the Debug section on the About screen.

### Tech stack

- Kotlin and Jetpack Compose
- Miuix Compose UI
- AndroidX Activity and Lifecycle
- Shizuku API

### Project

- Application ID: `com.yihang.branchlens`
- Minimum Android version: Android 9 / API 28
- Source and issue tracker: [yihang-dev/android-branch-lens](https://github.com/yihang-dev/android-branch-lens)
