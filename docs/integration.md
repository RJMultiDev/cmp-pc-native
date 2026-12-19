# 接入现有 Compose Multiplatform 项目

下面从已有 `:composeApp` 与 `App()` 的项目出发，新增一个 `:windowsApp` 模块。已有平台继续使用原来的 Compose 依赖，Windows 入口复用共享 UI 源码。示例采用 Kotlin 2.4.21、Gradle 9.6.1、JDK 21，以及 README 所列的 Windows 构建工具。

## 1. 添加子模块

在应用仓库根目录执行。

```powershell
git config --global core.longpaths true
git submodule add https://github.com/RJMultiDev/cmp-win-native.git cmp-win-native
```

更新已包含该子模块的仓库时，运行 `git submodule sync --recursive` 和 `git submodule update --init --recursive`。Git 记录库提交，团队成员和 CI 会检出同一版本。

在应用根目录的 `settings.gradle.kts` 中新增两行。保留项目现有的插件和依赖仓库配置。构建所需仓库为 Maven Central、Google Maven 和 Gradle Plugin Portal。

```kotlin
includeBuild("cmp-win-native")
include(":windowsApp")
```

## 2. 添加 Windows 入口模块

把以下内容保存为 `windowsApp/build.gradle.kts`。插件版本使用应用根项目现有的版本目录。`kotlin.srcDir` 指向项目的共享 UI 源码目录。

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val windowsRuntime = rootProject.layout.projectDirectory.dir("build/cmp-win-native/Release")

kotlin {
    mingwX64 {
        binaries.executable {
            baseName = "WindowsApp"
            entryPoint = "example.main"
            linkerOpts(windowsRuntime.file("CmpWinSkiko.lib").asFile.absolutePath, "-limm32", "-mwindows")
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(rootProject.file("composeApp/src/commonMain/kotlin"))
            dependencies {
                implementation("rj.compose:cmp-win-native:0.1.5")
            }
        }
    }
}
```

`cmp-win-native` 是 Git composite build 的统一依赖入口，已公开 Material 3、Foundation、Compose UI 和 Win32 宿主。复用已有源码时，`windowsApp` 还需要声明这些源码所用、且提供 `mingwX64` 变体的业务依赖。把 Android、JVM 或 Apple 专属实现留在各自源集，给共享代码里的 `expect` 补上 Windows `actual`。Compose Resources 生成的 `Res` 调用和平台专属库需要单独适配。Windows 源集应使用本库提供的 UI 依赖，避免同时拉入官方未提供 Windows 原生变体的 UI 工件。

在 `windowsApp/src/mingwX64Main/kotlin/example/Main.kt` 中调用已有根界面。按项目实际包名修改 `App` 的 import。

```kotlin
package example

import your.app.App
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "My App") {
        App()
    }
}
```

首次试跑也可以把 `App()` 换成 `androidx.compose.material3.Text("Hello, Windows!")`。

## 3. 构建和运行

在应用仓库根目录执行。准备脚本会下载并校验 JetBrains 的 Skia 预构建包，构建 x64 原生桥接，并把 `.lib`、`.dll` 和 ICU 数据放在统一目录。已下载的归档和 CMake 构建目录可复用。

```powershell
./cmp-win-native/tools/prepare-runtime.ps1
./gradlew.bat :windowsApp:linkReleaseExecutableMingwX64

$runtime = 'build/cmp-win-native/Release'
$bin = 'windowsApp/build/bin/mingwX64/releaseExecutable'
Copy-Item "$runtime/CmpWinSkiko.dll", "$runtime/icudtl.dat" $bin
& "$bin/WindowsApp.exe"
```

分发时把 EXE、DLL 和 `icudtl.dat` 放在同一目录。也可以把三者作为安装器的文件清单。CI 使用递归检出子模块，并在构建前运行同一个准备脚本。

## 使用 JetBrains 预构建包

使用 JetBrains 发布的 [`Skia-m150-a3f509bf52-windows-Release-x64.zip`](https://github.com/JetBrains/skia/releases/download/m150-a3f509bf52/Skia-m150-a3f509bf52-windows-Release-x64.zip)。应用构建使用归档中的 Windows x64 静态库与 ICU 数据，因而只需要编译 `CmpWinSkiko.dll` 桥接层。

### 下载 Windows x64 Release ZIP

通过[官方发布页的 Assets](https://github.com/JetBrains/skia/releases/expanded_assets/m150-a3f509bf52) 下载 `Skia-m150-a3f509bf52-windows-Release-x64.zip`（约 64 MB）。文件名应以 `windows-Release-x64.zip` 结尾。也可以从应用仓库根目录用 PowerShell 下载并校验到默认缓存目录。

```powershell
$name = 'Skia-m150-a3f509bf52-windows-Release-x64.zip'
$dir = 'build/cmp-win-native'
New-Item -ItemType Directory -Force $dir | Out-Null
$zip = Join-Path $dir $name
curl.exe --fail --location --retry 3 --output $zip "https://github.com/JetBrains/skia/releases/download/m150-a3f509bf52/$name"
if ($LASTEXITCODE -ne 0) { throw 'Skia 下载失败。' }

$expected = 'B7891ECC225D7D7E890E42E92B9C7F959529DB469F6A052FA95DEF5D92E2D5B6'
if ((Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash -ne $expected) {
    throw 'Skia ZIP 的 SHA-256 与官方发布值不一致。'
}
./cmp-win-native/tools/prepare-runtime.ps1 -SkiaArchive $zip
```

### 使用已有的 ZIP 或解压目录

如果已保存官方 ZIP，用下面的命令替代第 3 步的准备命令。脚本检查 SHA-256，直接解压本地归档，省去 Skia 下载。Room 项目可以同时加上 `-WithSqlite`。

```powershell
./cmp-win-native/tools/prepare-runtime.ps1 -SkiaArchive 'D:/deps/Skia-m150-a3f509bf52-windows-Release-x64.zip'
```

若已解压同一个归档，`SKIA_ROOT` 指向含 `include` 和 `out/Release-windows-x64` 的目录。以下命令生成相同目录结构，第 3 步的 Gradle 链接和打包命令可以直接复用。

```powershell
$skiaRoot = 'D:/deps/skia-m150-a3f509bf52'
$bridge = 'build/cmp-win-native'
cmake -S cmp-win-native/experiments/windows-compose-runtime/skia-bridge -B $bridge -A x64 -T ClangCL "-DSKIA_ROOT=$skiaRoot"
cmake --build $bridge --config Release --target CmpWinSkiko --parallel 2
```

JetBrains 的 [Skiko AWT runtime](https://github.com/JetBrains/skiko/releases/tag/v0.150.2) 面向 Desktop JVM。这里的 `mingwX64` 可执行文件通过 C ABI 调用 `CmpWinSkiko.dll`，并使用该桥接层的 Windows ICU 和日期格式接口。预构建方式需要 ClangCL 编译桥接层。

## 可选组件

| 用途 | Gradle 坐标 | 原生文件 |
| --- | --- | --- |
| Room / SQLite | `rj.compose:windowsPersistence:0.1.5` | 准备脚本加 `-WithSqlite`，链接 `CmpWinSQLite.lib`，随 EXE 分发 `CmpWinSQLite.dll` |
| 文件对话框 | `rj.compose:windowsFileKit:0.1.5` | 链接 `-lole32`、`-lcomdlg32` |
| Markdown | `rj.compose:windowsMarkdownRenderer:0.1.5` | 使用相同的 Skiko 运行文件 |

Room 还需在应用中配置 KSP 和 `androidx.room:room-compiler:2.8.5`，使用 `kspMingwX64` 生成数据库实现。

## 验证 Material 3

以下命令从 `cmp-win-native` 仓库根目录运行，适合在接入应用前验证本机工具链。

```powershell
./tools/prepare-runtime.ps1
$runtime = (Resolve-Path build/cmp-win-native/Release).Path
./gradlew.bat :windowsComposeMaterial3:linkDebugExecutableMingwX64 "-PwindowsSkikoImportLibrary=$runtime/CmpWinSkiko.lib"
$bin = 'experiments/windows-compose-material3/build/bin/mingwX64/debugExecutable'
Copy-Item "$runtime/CmpWinSkiko.dll", "$runtime/icudtl.dat" $bin
& "$bin/CmpWinMaterial3Smoke.exe"
```

## 常见问题

| 现象 | 检查项 |
| --- | --- |
| Gradle 找不到 `cmp-win-native` | 确认子模块已检出、`includeBuild` 指向正确目录，并使用 `rj.compose:cmp-win-native:0.1.5` |
| 依赖提示没有 `mingwX64` 变体 | 检查 Windows 入口是否引入了 JVM、Android 或 Apple 库，以及重复的官方 Compose UI 组件 |
| CMake 找不到 ClangCL 或 Windows SDK | 在 Visual Studio Installer 中安装 Clang、MSVC x64 工具及 Windows SDK |
| EXE 启动时缺少 DLL 或文本渲染异常 | 检查 EXE 旁是否有来自同一次构建的 `CmpWinSkiko.dll` 与 `icudtl.dat` |
