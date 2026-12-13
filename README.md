# Open-In-Codex-Desktop

English | [简体中文](README.zh-CN.md)

Press a shortcut in the IDEA editor to switch to the current Codex Desktop conversation, open the local source file in the sidebar, and jump to the line containing the primary caret. If you select multiple lines, the plugin still uses the primary caret’s position. It does not start a new conversation, send a message, change the clipboard, or save the source file.

| Platform | IDEA shortcut | Default Codex shortcuts for file search / go to line |
| --- | --- | --- |
| macOS | Option + Shift + P | ⌘P / ⌘L |
| Windows | Alt + Shift + P | Ctrl+P / Ctrl+L |

## Installation and usage

1. In IntelliJ IDEA 2025.3 or later, go to Settings → Plugins → ⚙ → Install Plugin from Disk. Select `build/distributions/Open-In-Codex-Desktop-0.6.1.zip` and restart IDEA if prompted.
2. Open a conversation for a local project in Codex Desktop and confirm that file search can find the target path. If you have multiple windows open, first activate the window where you want the file to open.
3. On macOS, grant IntelliJ IDEA access under System Settings → Privacy & Security → Accessibility. On Windows, you need Windows PowerShell 5.1 and UI Automation. Run IDEA and Codex at the same privilege level.
4. Save the local file in IDEA, place the caret on the target line, press the shortcut, and wait for the jump to finish. You can also right-click in the editor and choose **Open File in Codex Sidebar**. If another action uses the same shortcut, search for this action under Settings → Keymap.

## Limitations and troubleshooting

- The plugin uses system accessibility features to operate the file search and go-to-line controls in Codex. It relies on the default shortcuts and a Chinese or English interface. App updates may change these controls. The Windows script has passed a static syntax check but has not been tested on a Windows desktop.
- Switching windows during a jump, using a remote workspace, leaving changes unsaved, or restricting the search scope can cause the jump to fail. The plugin displays the reason in IDEA.
- Change reviews, read-only views, and rendered previews may lack an editor that supports line navigation. Switch to the source editor and try again, or navigate to the target line manually.
- The existing local IDE context service runs independently on Unix. It responds to local Codex `ide-context` requests with the current file, selections, the selected text for a single selection (up to 40,000 characters), and the paths of open files. The shortcut works even when this service is unavailable.
