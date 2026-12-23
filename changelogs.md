[CN](changelogs.md) | [EN](changelogs.en.md)

# 更新记录

## 尚未发布

## ModernUI Lumen 3.13.0.17

修复在 OpenGL 下与 ImmediatelyFast 一起使用时，调整窗口大小后主菜单倒影残留在其他页面的问题。现在可以保留 ImmediatelyFast 的帧缓冲优化。感谢 Mathamagic1010 反馈 [#4](https://github.com/MOPELotus/ModernUI-MC-Lumen/issues/4)。

修复覆盖 Minecraft 1.21.6–1.21.11 和 26.1–26.4.1。Minecraft 1.21 和 1.21.1 已有恢复帧缓冲的逻辑，本次仅更新版本号和文档。

## ModernUI Lumen 3.13.0.16

在 Minecraft 1.21.9–1.21.11 和 26.2–26.4.1 上，修复告示牌等世界文字中希伯来文和阿拉伯文顺序颠倒、阿拉伯文无法连写的问题。发光描边和英文、数字混排也一并修复。所选字体缺少从右向左书写的字符时，会尝试使用系统字体补齐。感谢 Mathamagic1010 反馈 [#3](https://github.com/MOPELotus/ModernUI-MC-Lumen/issues/3)。

Minecraft 1.21–1.21.1、1.21.6–1.21.8 和 26.1–26.1.2 使用另一套文字渲染方式，本次仅同步版本号和文档。

## ModernUI Lumen 3.13.0.14

- 3.13.0.14 统一版本发布。当前分支无额外功能更新。

## ModernUI Lumen 3.13.0.13

- Fabric Loader 的最低版本改为 0.20.1，Fabric API 的最低版本与实测环境对齐。

## ModernUI Lumen 3.13.0.12

- 修复多段逐字歌词等场景中，替换 Span 测量后续段落时的越界崩溃。
- 修复截取文本时段落 Span 的范围，以及复制大量 Span 后查找不存在的 Span 时返回错误结果的问题。
- 修复空缩进和左右缩进列表不等长时的排版问题，避免布局缓存反复存储同一个超长单词。
- 文本布局删除对象或回收临时布局时，清除对旧对象的引用。
- 修复深层双向文字的光标移动，以及同一布局使用超过 256 种字体时选错字形字体的问题。

## ModernUI Lumen 3.13.0.11

- 修复 Vulkan 退出时的资源释放顺序：先等待 GPU 完成并回收 Lumen 自己的资源，再关闭分配器。
- 退出时关闭剩余界面、取消待执行的帧回调，并忽略迟到的输入。旧界面的回调也不会再关闭新界面。
- 修复 Span 列表扩容时丢失范围和标记的问题；OpenGL 纹理销毁后跳过排队中的标签更新。
- Fabric 内置 MixinExtras 0.5.5，无需另装即可使用新版的重定向注解。
- 原生 TextView 和 Canvas 支持彩色 Emoji，包括组合 Emoji；重载资源后，保留的文本也能正常显示。

## ModernUI Lumen 3.13.0.10

- 修复在当前界面切换模糊效果后未即时生效的问题，并保留屏幕排除规则与背景淡入。
- 统一 ModernUI Lumen 项目、游戏内名称及成品命名，保留原作者署名和许可证；模组 ID 与配置路径保持兼容。
- 提供普通版与 MiSans 版，分别使用独立客户端配置；MiSans 版提供用户确认的字体安装与九档字重。
- 适配 Minecraft 1.21.9 的 Fabric 与 NeoForge，包含 tooltip 参数与 uniform、输入修饰键、文字采样、界面测量及窗口行为适配。
- 完善 VulkanMod 集成中的同步、着色器布局、运行时 ABI 与资源生命周期处理。后端和依赖范围见 [README](README.zh-CN.md)。
- 构建与 CPU 检查覆盖关键接口；完整客户端、物理显卡及交互验收另行记录，不由本更新记录宣称完成。

## 上游历史概览

本 Fork 基于 BloCamLimb 的 Modern UI for Minecraft 与 ModernUI 框架，保留上游署名和许可证。

- 3.13 系列：扩展渲染后端、主题、资源系统、文字与窗口接口，并完善多个加载器适配。
- 3.12 系列：持续更新界面框架、文字引擎、图形与着色器编译器。
- 更早版本：逐步完善 Unicode 排版、字体回退、控件、tooltip、渲染性能及 Minecraft 版本适配。

完整上游版本条目按原文保留在[英文更新记录的上游历史归档](changelogs.en.md#upstream-history-archive)，未逐条翻译。历史条目中的版本、加载器和功能范围仅指对应上游版本，不代表本分支当前支持或验收范围。
