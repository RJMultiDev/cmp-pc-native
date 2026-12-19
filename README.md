# cmp-pc-native

为 Compose Multiplatform 提供实验性原生桌面入口。Windows 使用 Win32，Linux 使用 SDL2，macOS 复用 JetBrains 的 AppKit 窗口。应用运行无需 JVM。

[三端入口与构建指南](docs/native-desktop.md) · [Linux / macOS CI](https://github.com/RJMultiDev/cmp-pc-native/actions/workflows/desktop.yml) · [Windows 接入文档](docs/integration.md) · [Windows CI](https://github.com/RJMultiDev/cmp-pc-native/actions/workflows/windows-runtime.yml) · [上游源码与许可说明](vendor/README.md)

## 支持平台

| 平台 | Kotlin/Native 目标 | 窗口与渲染 |
| --- | --- | --- |
| Windows x64 | `mingwX64` | Win32、Skiko、GDI |
| Linux x64 | `linuxX64` | SDL2、Skia 软件光栅化 |
| macOS Apple Silicon | `macosArm64` | JetBrains Compose 原生 Window、AppKit |

三端统一依赖 `rj.compose:cmp-pc-native:0.1.5`，共享 Compose UI、Foundation 和 Material 3。Room、FileKit 和 Markdown 适配模块目前仅支持 Windows。

macOS 的 [应用入口](src/macosArm64Main/kotlin/androidx/compose/ui/window/Application.macos.kt) 负责 AppKit 生命周期与关闭请求，窗口和输入使用 JetBrains 发布的原生实现。[上游窗口源码](vendor/compose-multiplatform-core/compose/ui/ui/src/macosMain/kotlin/androidx/compose/ui/window/ComposeWindow.macos.kt) 已随仓库保留。

## 单窗口入口

```kotlin
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "My App") {
        App()
    }
}
```

目前只有窗口内容参与重组。应用级 `remember`、动态窗口属性和多窗口尚未支持。已有 `rj.compose.windowsApplication` 调用可以保留。

## Windows 快速接入

在已有 CMP 仓库根目录运行以下命令。Windows 检出前请用 `git config --global core.longpaths true` 启用 Git 长路径。

```powershell
git submodule add https://github.com/RJMultiDev/cmp-pc-native.git cmp-pc-native
./cmp-pc-native/tools/prepare-runtime.ps1
```

在根项目的 `settings.gradle.kts` 中加入 `includeBuild("cmp-pc-native")`。Windows 入口模块添加 `rj.compose:cmp-pc-native:0.1.5`，使用上面的入口打开共享界面。[完整 Gradle 配置、示例入口和打包步骤](docs/integration.md)

准备脚本默认下载并校验 JetBrains 的 Skia Windows x64 预构建包。也可以[手动下载和校验](docs/integration.md#下载-windows-x64-release-zip)，再通过 `-SkiaArchive` 使用本地 ZIP。

## 技术栈

| 组件 | 版本或实现 |
| --- | --- |
| Kotlin / Gradle | Kotlin 2.4.21 / Gradle 9.6.1 |
| Compose Multiplatform | 1.12.2 |
| Material 3 | 1.13.0-rc01 |
| Windows 宿主 | Win32、GDI、Kotlin/Native `mingwX64` |
| 渲染 | Skiko 0.150.2、固定版本 JetBrains Skia、C ABI 桥接 |

## Windows 构建与验证

构建机需要 Windows x64、JDK 21、PowerShell 7、CMake 3.21+，以及包含 Windows SDK、MSVC x64 工具和 ClangCL 的 Visual Studio Build Tools。

```powershell
./gradlew.bat :windowsComposeRuntime:linkDebugExecutableMingwX64
& ./experiments/windows-compose-runtime/build/bin/mingwX64/debugExecutable/CmpWinRuntimeSmoke.exe --smoke
```

原生桥接和 Material 3 示例的构建命令见[接入文档](docs/integration.md#验证-material-3)。CI 还验证 Skiko 渲染、Win32 窗口输入和 Room 数据库重开。

## Android Native 实验

[arm64 构建](https://github.com/RJMultiDev/cmp-pc-native/actions/workflows/android-native.yml) 将 Compose Runtime 和自定义 Applier 编译为 Kotlin/Native 静态库，再用 NDK 28.2.13676358 链接 NativeActivity。示例使用 ANativeWindow 绘制，点击三个圆形可以切换选中项。APK 无应用 DEX。当前只验证 Runtime 和原生画布，尚不能直接运行 Compose UI 或 Material 3 应用。

在 Linux x64 安装 JDK 21、Android SDK 37.0、Build Tools 37.0.0 和上述 NDK，设置 ANDROID_HOME 后运行：

```bash
./gradlew -PandroidNative :androidNative:linkDebugStaticAndroidNativeArm64 :androidNative:linkDebugExecutableLinuxX64
androidNative/build/bin/linuxX64/debugExecutable/CanvasSmoke.kexe
./tools/package-android.sh
```

输出为 `androidNative/build/native-apk/ComposeNative.apk`。Linux 测试复用同一画布代码，检查选中项变更与行跨度。触控、生命周期和实际显示仍需 arm64 真机验证。
