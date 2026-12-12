# Open-In-Codex-Desktop

[English](README.md) | 简体中文

一个 IntelliJ / JetBrains IDEA 插件。它通过 Codex 本机的 IDE-context IPC，
把当前编辑器文件、选区和已打开标签提供给 **Codex Desktop**；同时提供一个
可配置快捷键，用于通过 `codex://new` 打开一个不带项目的 Codex 会话，
并把当前文件路径和行范围作为提示预填。

## 功能

- 响应 Codex 的 `ide-context` 请求，提供：
  - 当前文件路径及绝对 `fsPath`；
  - 主选区和多光标选区；
  - 选中文本，最大 40,000 字符；
  - IDEA 当前打开文件的路径。
- Codex 重启后自动重连。
- 提供 `Open File In Codex` 动作：编辑器右键菜单可见，也可在
  Keymap 中重新绑定。

## 快捷键

动作位置：

```text
Settings | Keymap | Plugins | Open In Codex Desktop | Open File In Codex
```

默认快捷键：

```text
macOS：Option + Shift + P
Windows / Linux：Alt + Shift + P
```

如果该组合键已被其他 action 占用，IDEA 会在 Keymap 中提示冲突；直接改成
自己的组合键即可。打开项目后，右键菜单动作始终可用。
