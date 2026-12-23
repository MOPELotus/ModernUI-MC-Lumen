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

- 将所需的 Fabric API 最低版本从 0.155.3 修正为 0.145.1，以便 Minecraft 26.1、26.1.1 和 26.1.2 玩家能够使用与各自补丁版本匹配的官方 Fabric API。
- 加入受影响 Polydium 1.4.x 构建的 Fabric 兼容；已有上游支持时沿用上游实现。
- 修复隐藏加载界面的完成回调顺序，保留新版的输入穿透行为。
- 为 Lumen 启用 Polydium 的 Vulkan 回移后端，保留其他模组冲突和文本优化保护。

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
- 项目与游戏内显示名称使用 ModernUI Lumen；MiSans 版使用 ModernUI Lumen (MiSans)。保留原作者署名、许可证及兼容标识。
- 提供普通版、MiSans 版和各自配置，支持 Fabric 与 NeoForge。
- 改善低速文字滚动、字形采样、边缘裁剪与缓存复用，并按目标 Minecraft API 适配输入、提示框与资源格式。
- 完善图形后端之间的资源交接、音量淡出和窗口/缩放行为；具体兼容条件及能力限制见 [README](README.zh-CN.md)。
- 提供 MiSans 字体检查、用户主动下载、校验、重试与字重选择，详见[字体版本说明](docs/font-editions.md)。

## 上游历史概览

以下是上游功能发展的中文概览。**完整逐版本历史保留在[英文页的上游历史归档](changelogs.en.md#full-upstream-history)，该归档未逐条翻译**。历史记录中的旧 Minecraft 版本、加载器和功能描述反映当时范围，不表示当前维护承诺。

| 历史阶段 | 主要变化 |
| --- | --- |
| Modern UI 3.13 | Vulkan 后端、全局音量选项、主题与资源 API、文字和图形框架改进；包含 Beryl 兼容及 UI 线程加载修复。 |
| Modern UI 3.12–3.8 | 持续适配 Minecraft，完善文字排版与渲染、提示框、界面控件、资源加载和兼容性。 |
| Modern UI 3.7–3.2 | 改进原生界面、布局与图形框架，修复字体、输入、窗口和生命周期问题。 |
| Modern UI 3.1–3.0 | Minecraft 1.17.1 适配及框架、界面和文字系统演进。 |
| 1.16.x 系列 | 字体与 Unicode 排版、GUI 缩放、模糊、加载音效、文本输入和版本兼容修复。 |
| 1.15.2 系列 | 初始发布、动画与控件、背景效果、字体渲染和界面 API；随后持续修复布局与交互。 |

上游历史与本 Fork 的维护范围不同。当前维护分支见[分支表](README.md#维护分支)。
