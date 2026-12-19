# LuxMeter

![Static Badge](https://img.shields.io/badge/Language-Kotlin-%237F52FF?style=flat-square&logo=kotlin)
![GitHub License](https://img.shields.io/github/license/1ctrl-cv/LuxMeter?style=flat-square&color=brightgreen&link=https%3A%2F%2Fgithub.com%2F1ctrl-cv%2FLuxMeter%2Fblob%2Fmaster%2FLICENSE)

LuxMeter（照度计）是一个基于 Android 的光照强度测量应用，使用 Kotlin 与 Jetpack Compose 编写。它通过设备的光线传感器实时检测环境光照强度，适用于室内外照明检测、植物生长环境监测等场景。

## 功能特性

- **真实读数状态**：区分传感器不可用、等待首个样本、测量中、已停止；没有真实读数时显示 `--`，不会写入占位数据。停止后保留上次结果，再次开始视为新会话。
- **实时统计与图表**：默认显示最近 60 秒，可双指缩放到约 6–600 秒；图表、最小/平均/最大统计始终使用同一个时间窗口，历史样本保留 10 分钟。平均值按分段恒定的读数持续时间加权，没有样本的时段不会被当作 0。
- **线性校准**：显示值 = 原始值 × 倍数 + 偏移。输入在失焦或按键盘「完成」时校验并保存；倍数须为有限正数，偏移须为有限数。历史保存原始样本，修改校准会立即重算当前值、曲线和统计。
- **采样率设置**：最快（设备最高速率）、较快（约 50 Hz）、标准（约 15 Hz，默认）、省电（约 5 Hz）；实际频率由设备光线传感器决定。测量中切换立即生效并保留已有历史。
- **后台记录**：退到后台、熄屏或切到设置页时只暂停图表的高频刷新，传感器监听与样本记录保持运行；回到测量页后自动追赶。未使用前台服务，系统在后台或熄屏时是否继续派发传感器事件取决于系统与设备。
- **外观**：明亮 / 深色 / 跟随系统，完整 Material 3 橙色色板，可跟随系统动态取色；AMOLED 模式保留强调色，但所有表面与容器均为纯黑。
- **语言与其它**：English / 简体中文 / 跟随系统；图表提供读屏描述，缩放后可在图表下方一键恢复默认 60 秒。

## 技术栈

- 单模块 Android 应用，`minSdk 24`、`compileSdk/targetSdk 37`
- Kotlin、Jetpack Compose、Material 3、DataStore Preferences
- ViewModel + StateFlow，手动依赖注入以便单元测试；JUnit 4 + `kotlinx-coroutines-test`

## 构建与测试

使用 Android Studio 打开项目并运行 `app` 配置，或在项目根目录执行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
```

## 许可证

本项目基于 GNU General Public License v3.0 开源。
