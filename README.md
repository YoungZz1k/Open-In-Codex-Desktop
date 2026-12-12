# Open-In-Codex-Desktop

English | [简体中文](README.zh-CN.md)

A JetBrains/IntelliJ plugin that exposes the current editor file, selection,
and open tabs to **Codex Desktop** through Codex's local IDE-context IPC. It also
provides a configurable shortcut that opens a projectless Codex session through
`codex://new`, with the current file path and line range prefilled as a prompt.

## Features

- Join the Codex IPC router at `~/.codex/ipc/ipc.sock` (with the native
  `TMPDIR/codex-ipc/ipc-<uid>.sock` fallback).
- Answer Codex `ide-context` requests with:
  - active file path and absolute `fsPath`;
  - primary selection and multiple caret selections;
  - selected text, capped at 40,000 characters;
  - open editor tab paths.
- Reconnect automatically when Codex restarts.
- `Open File In Codex` action in the editor context menu and Keymap.

## Shortcut

The action is registered under:

```text
Settings | Keymap | Plugins | Open In Codex Desktop | Open File In Codex
```

Default mapping:

```text
macOS: Option + Shift + P
Windows/Linux: Alt + Shift + P
```

If your keymap already uses this combination, IDEA marks it as a conflict;
reassign it in Keymap. The action remains available from the editor context
menu whenever a project is open.
