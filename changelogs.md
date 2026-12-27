[CN](changelogs.md) | [EN](changelogs.en.md)

# 更新记录

## 尚未发布

## ModernUI Lumen 3.13.0.18

- 首页按游戏语言显示最近的中文或英文更新记录，离线也能查看。调整界面缩放后保留当前页面和滚动位置。数字设置显示实际保存的值，快速拖动滑块时不再误切页。
- 修复长物品提示贴近屏幕边缘时边框被裁掉、调整窗口大小时界面短暂消失，以及聊天界面被意外模糊的问题。在 Minecraft 1.21.x 中，撤销 Emoji 替换后再移动光标，简码不会再次自动展开。
- 音乐加载失败后会清空旧的播放信息。曲目结束后可从新选的位置继续播放。低帧率下能看清频谱峰值，NeoForge 26.3–26.4.1 上的 Ctrl+K 等组合键也更可靠。
- 修复重载资源和退出游戏时的图像、音频清理问题。绘制界面后恢复先前的 OpenGL 着色器。修复部分 VulkanMod 和 Reforged 版本的地形绘制与窗口缩放问题，以及 Minecraft 1.21.11 上 Reforged 在 Linux 下启动时可能卡住的问题。
- 在 Minecraft 1.21.9–1.21.10 上关闭 Beryl 光影后，文字颜色恢复正常。在 1.21.6–1.21.8 和 1.21.10 上，即使未安装 Mod Menu，也能从 OneConfig 打开 Lumen 设置。

## ModernUI Lumen 3.13.0.17

修复在 OpenGL 下与 ImmediatelyFast 一起使用时，调整窗口大小后主菜单倒影残留在其他页面的问题。现在可以保留 ImmediatelyFast 的帧缓冲优化。感谢 Mathamagic1010 反馈 [#4](https://github.com/MOPELotus/ModernUI-MC-Lumen/issues/4)。

修复覆盖 Minecraft 1.21.6–1.21.11 和 26.1–26.4.1。Minecraft 1.21 和 1.21.1 已有恢复帧缓冲的逻辑，本次仅更新版本号和文档。

## ModernUI Lumen 3.13.0.16

在 Minecraft 1.21.9–1.21.11 和 26.2–26.4.1 上，修复告示牌等世界文字中希伯来文和阿拉伯文顺序颠倒、阿拉伯文无法连写的问题。发光描边和英文、数字混排也一并修复。所选字体缺少从右向左书写的字符时，会尝试使用系统字体补齐。感谢 Mathamagic1010 反馈 [#3](https://github.com/MOPELotus/ModernUI-MC-Lumen/issues/3)。

Minecraft 1.21–1.21.1、1.21.6–1.21.8 和 26.1–26.1.2 使用另一套文字渲染方式，本次仅同步版本号和文档。

## ModernUI Lumen 3.13.0.14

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
- 项目名为 ModernUI-MC-Lumen，游戏内显示为 ModernUI Lumen；保留原作者 BloCamLimb 署名，维护者为 MOPELotus。
- 本分支面向 Minecraft 1.21.11，提供 Fabric、NeoForge 两种加载器的普通版与 MiSans 版。
- 保留文字滚动、分数像素采样、裁剪与缓存适配，以及 tooltip uniform、输入参数与锁定键处理。
- 字体版本、配置与构建方式见 [字体说明](docs/font-editions.md)。

以上描述源码与构建目标；实际运行验收状态需按游戏版本、加载器及后端分别确认。

## 上游历史索引

完整上游英文更新记录保存在 [English changelog](changelogs.en.md)。历史记录未逐条翻译；其中旧版本支持范围与当时功能描述不代表当前分支的兼容性或测试结论。

- 3.13 系列：Core、文字引擎、主题、图形接口及版本适配。
- 3.12 及更早系列：历史 UI、排版、渲染、平台兼容及修复记录。
- 维护分支和当前安装说明见 [README](README.zh-CN.md)。
