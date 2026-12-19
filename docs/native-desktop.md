# Native Desktop

目标是让现有 Compose Desktop 应用复用同一段单窗口启动代码。保留 mingwX64 的旧入口，增加 linuxX64（SDL2 + Skia 软件光栅化）和 macosArm64（JetBrains AppKit Window）。

验收包括各目标编译、Linux 无显示器绘制与退出、macOS 原生链接与启动、Windows 既有冒烟测试。
