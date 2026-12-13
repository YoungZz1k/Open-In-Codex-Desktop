# Open-In-Codex-Desktop

[English](README.md) | 简体中文

在 IDEA 编辑器按一次快捷键，切换到 Codex 桌面端当前会话，在文件侧栏打开本地源码并定位到主光标所在行。选中多行时仍取主光标实际所在行。跳转不会新建会话、发送消息、改写剪贴板或保存源文件。

| 系统 | IDEA 快捷键 | Codex 默认文件搜索 / 转到行 |
| --- | --- | --- |
| macOS | Option + Shift + P | ⌘P / ⌘L |
| Windows | Alt + Shift + P | Ctrl+P / Ctrl+L |

## 安装与使用

1. 使用 IntelliJ IDEA 2025.3 或更新版本。在 Settings → Plugins → ⚙ → Install Plugin from Disk 中选择 `build/distributions/Open-In-Codex-Desktop-0.6.1.zip`，按提示重启。
2. 在 Codex 桌面端打开本地项目会话，确认文件搜索能访问目标路径。多窗口时先激活要接收文件的窗口。
3. macOS 需要在「系统设置 → 隐私与安全性 → 辅助功能」中允许 IntelliJ IDEA。Windows 需要 Windows PowerShell 5.1 和 UI Automation，IDEA 与 Codex 请使用相同权限级别。
4. 在 IDEA 中保存当前本地文件，将光标放到目标行，按快捷键，等待跳转完成。也可从编辑器右键菜单选择 **Open File in Codex Sidebar**。若快捷键被占用，在 Settings → Keymap 中搜索该动作。

## 边界与排查

- 插件通过系统辅助功能操作 Codex 的文件搜索和转到行控件，依赖默认按键及中英文界面。应用升级可能改变控件。Windows 代码只做了静态语法检查，尚未在 Windows 桌面实测。
- 跳转期间切换窗口、远程工作区、未保存的文件、搜索范围受限等情况会使跳转失败。插件会在 IDEA 中提示原因。
- 变更审阅、只读或渲染预览可能没有可定位的编辑器。请切换到源码编辑视图后重试，或在文件中手动转到目标行。
- 已有的 Unix 本地 IDE 上下文服务独立运行，可响应本机 Codex 的 `ide-context` 请求，返回当前文件、选区、单选区文本（最多 40,000 字符）和已打开文件路径。快捷键不依赖该服务。
