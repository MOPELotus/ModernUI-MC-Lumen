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

## ModernUI Lumen 3.13.0.15 (Minecraft 26.4–26.4.1)

- 适配 Minecraft 26.4.1，继续兼容 26.4。
- 兼容 NeoForge 改名后的 HUD 图层事件和菜单工厂接口，修复新版启动崩溃，并保留原有准星隐藏和菜单参数传递。

## ModernUI Lumen 3.13.0.14

- 修复 NeoForge 在 Linux/macOS 上可能选错 TinyFD 原生库的问题，避免打开文件选择器时因缺少平台原生库而失败。

- 在 Fabric 新版控件 tooltip 路径中保留物品信息，恢复自适应边框颜色，并防止不同提示之间串用物品信息。

- 主分支适配 Minecraft 26.4；26.3 改由独立的 `26.3` 分支维护。
- 适配新版界面提取、键鼠输入、多行 tooltip 标题、纹理注册和文字渲染，包括新的透明渲染流程。
- 更新后处理着色器和 NeoForge 正式包的 OpenGL 访问规则；NeoForge 已修复的 Vulkan 管线清理沿用原生实现。
- 为受影响的 Polydium 1.4.x 构建加入 Fabric 兼容，根据版本和实际实现选择隐藏加载界面修复；已有原生支持时沿用上游实现。

## ModernUI Lumen 3.13.0.13

- Fabric Loader 的最低版本改为 0.20.1，Fabric API 的最低版本与实测环境对齐。
- 修复 OpenGL 下部分 Iris 光影的地形和天空错画，以及打开 ModernUI 菜单后世界画面变黑的问题。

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
- Fork 更名为 ModernUI Lumen，仓库使用 ModernUI-MC-Lumen；保留 BloCamLimb 原作者署名并添加维护者 MOPELotus。模组 ID、API 和配置路径保持兼容。
- 提供普通版与 MiSans 版，采用各自的客户端配置文件；详见[字体版本说明](docs/font-editions.md)。
- 维护 README 所列八个 Minecraft 版本分支，包括由 `1.21.8` 统一覆盖的 1.21.6–1.21.8。
- 包含走马灯分数像素布局与采样、tooltip uniform 布局、输入修饰键及逐版本后端适配。兼容条件和验证边界见 [README](README.zh-CN.md)。
- 当前版本仍按准确 Minecraft / 加载器 / 后端 / 字体版本进行验收；版本号和本记录不代表已发布 Release 或全部组合已通过。

## 上游历史概览

上游 3.13 系列完善 Vulkan 渲染、主题、字体与文字排版、界面和加载兼容；3.12 及更早版本持续改进 ModernUI Core、文本引擎和各加载器扩展。

此处是中文历史概览，**不是逐条译文**。完整英文上游记录从 Modern UI 3.13.0.5 起保留在[英文历史档案](changelogs.en.md#upstream-history)，其日期、版本和功能描述属于对应历史版本，不代表本 Fork 当前已验收或发布的状态。
