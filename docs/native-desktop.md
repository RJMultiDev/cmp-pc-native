# 原生桌面接入

| 目标 | 宿主 | 运行依赖 |
| --- | --- | --- |
| `mingwX64` | Win32 | [Windows 运行库与打包](integration.md) |
| `linuxX64` | SDL2 + Skia 软件光栅化 | `libCmpLinux.so`、SDL2、Fontconfig、GL 和系统字体 |
| `macosArm64` | JetBrains Compose 的 AppKit Window | Apple Silicon，使用上游 macOS 依赖 |

## 复用入口

在已有项目的 `settings.gradle.kts` 添加 `includeBuild("cmp-win-native")`。以下示例假设独立的桌面入口模块已启用 Kotlin Multiplatform 和 Kotlin Compose 编译器插件。库通过本地组合构建解析，无需发布到 Maven。

```kotlin
// desktopNative/build.gradle.kts
val runtime = rootProject.layout.projectDirectory.dir("cmp-win-native/build/linux")
kotlin {
    linuxX64 {
        binaries.executable {
            entryPoint = "example.main"
            linkerOpts("-L${runtime.asFile.absolutePath}", "-lCmpLinux")
        }
    }
    macosArm64 {
        binaries.executable { entryPoint = "example.main" }
    }
    sourceSets.commonMain.dependencies {
        implementation("rj.compose:cmp-win-native:0.1.5")
    }
}
```

在两个目标各自的源码集里使用下列代码。也可以把同一个入口目录通过 `kotlin.srcDir` 加给两个目标。Material 3 在 Linux 上来自移植模块，在 macOS 上来自 JetBrains 发布的库。不要把依赖 JVM、Android 或 Apple 专有 API 的代码放进共享目录。

```kotlin
package example

import androidx.compose.material3.Text
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "My App") {
        Text("Hello, Compose")
    }
}
```

此调用形式与 Compose Desktop 的单窗口示例一致。`application` 在主线程同步运行，`Window` 的内容是 Composable。状态和副作用请放进窗口内部。关闭回调可以暂缓退出，例如保存完成后在 UI 线程调用 `exitApplication()`。旧的 `windowsApplication` 布尔关闭回调仍然可用。

目前只提供单窗口入口。尚未实现应用级组合、`rememberWindowState`、多窗口和动态窗口参数。Linux 使用基础键鼠、滚轮和文本提交，未覆盖完整 IME 预编辑、无障碍、拖放和分屏 DPI。Windows 的 Room、FileKit 等可选模块没有随入口移植。

## Linux x64

在库根目录使用 JDK 21。Ubuntu 24.04 示例：

```bash
sudo apt install clang cmake build-essential binutils curl unzip libsdl2-dev libfontconfig1-dev libgl-dev fonts-dejavu-core
./tools/prepare-linux.sh
./gradlew :linkDebugExecutableLinuxX64 -PdesktopSmoke
LD_LIBRARY_PATH="$PWD/build/linux" build/bin/linuxX64/debugExecutable/DesktopSmoke.kexe
```

脚本校验 [JetBrains Skia Linux x64 Release ZIP](https://github.com/JetBrains/skia/releases/download/m150-a3f509bf52/Skia-m150-a3f509bf52-linux-Release-x64.zip)，并在 `build/linux` 生成共享库。已有 ZIP 可以用 `./tools/prepare-linux.sh /path/to/skia.zip`。SHA-256 为 `03623be99d095b1426956b496cc291e397e96e189006aa131471d868c7c797de`。

接入后在项目根目录运行 `./gradlew :desktopNative:linkDebugExecutableLinuxX64`，启动时把上面的库路径改为 `$PWD/cmp-win-native/build/linux`。分发时携带共享库并配置加载路径，建议在所支持的最旧发行版上构建。无显示器的 CI 可以用 `xvfb-run -a` 启动。

## macOS arm64

安装 Xcode 和 JDK 21，在库根目录运行：

```bash
./gradlew :linkDebugExecutableMacosArm64 -PdesktopSmoke
build/bin/macosArm64/debugExecutable/DesktopSmoke.kexe
```

接入后在项目根目录运行 `./gradlew :desktopNative:linkDebugExecutableMacosArm64`。macOS 入口直接使用 AppKit，无需运行 Linux 或 Windows 的准备脚本。
