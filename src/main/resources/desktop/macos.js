// 通过 macOS 的 JXA 脚本操作 Codex，只向已确认的 Codex 进程发送按键。
ObjC.import('Cocoa')
ObjC.import('ApplicationServices')

function attribute(element, name) {
    if (!element) return null
    const out = Ref()
    if ($.AXUIElementCopyAttributeValue(element, $('AX' + name), out) !== 0) return null
    return ObjC.castRefToObject(out[0])
}

function read(element, name) {
    const value = attribute(element, name)
    return value ? ObjC.unwrap(value) : null
}

function ancestor(element, subrole) {
    for (let n = 0; element && n < 25; n++, element = attribute(element, 'Parent')) {
        if (read(element, 'Subrole') === subrole) return element
    }
    return null
}

// 限制辅助功能控件树的遍历范围，避免遍历源码正文和聊天记录。
function find(root, match, depth = 40, budget = {left: 700}) {
    if (!root || depth < 0 || --budget.left < 0) return null
    const role = read(root, 'Role')
    if (match(root, role)) return root
    if (['AXTextArea', 'AXStaticText', 'AXButton', 'AXTextField', 'AXRadioButton',
         'AXComboBox', 'AXScrollBar', 'AXImage', 'AXOutline'].includes(role)) return null
    const children = read(root, 'Children') || []
    for (let i = children.length - 1; i >= 0; --i) {
        const found = find(children[i], match, depth - 1, budget)
        if (found) return found
    }
    return null
}

function waitFor(check, timeout, failure) {
    const end = Date.now() + timeout
    do {
        const result = check()
        if (result) return result
        delay(0.06)
    } while (Date.now() < end)
    throw failure
}

function jump(path, line) {
    if (!$.AXIsProcessTrusted()) return 'ACCESS'
    const workspace = $.NSWorkspace.sharedWorkspace
    const bundle = 'com.openai.codex'
    // 后台运行的 osascript 可能报告激活成功，但 IDEA 仍在前台。
    // 通过系统启动服务唤起 Codex，再核对前台应用的进程 ID。
    if (ObjC.unwrap(workspace.frontmostApplication.bundleIdentifier) !== bundle) {
        const launch = $.NSTask.alloc.init
        launch.launchPath = '/usr/bin/open'
        launch.arguments = ['-b', bundle]
        launch.standardError = $.NSFileHandle.fileHandleWithNullDevice
        launch.launch
        launch.waitUntilExit
        if (launch.terminationStatus !== 0) return 'LAUNCH'
    }

    const pid = waitFor(() => {
        const front = workspace.frontmostApplication
        return ObjC.unwrap(front.bundleIdentifier) === bundle && front.processIdentifier
    }, 6000, 'ACTIVATE')
    const app = $.AXUIElementCreateApplication(pid)
    if (!read(app, 'EnhancedUserInterface')) {
        $.AXUIElementSetAttributeValue(app, $('AXEnhancedUserInterface'), $(true))
    }
    function guard() {
        if (workspace.frontmostApplication.processIdentifier !== pid) throw 'FOCUS'
    }
    function focus() {
        guard()
        return attribute(app, 'FocusedUIElement')
    }
    function key(code, command) {
        guard()
        for (const down of [true, false]) {
            const event = $.CGEventCreateKeyboardEvent(null, code, down)
            $.CGEventSetFlags(event, command ? 1048576 : 0)
            $.CGEventPostToPid(pid, event)
        }
    }
    function checkInput(input, value, failure) {
        const current = focus()
        if (!current || !$.CFEqual(input, current) || read(current, 'Value') !== value) throw failure
    }
    function fill(input, value, failure) {
        const current = focus()
        if (!current || !$.CFEqual(current, input)) throw failure
        if ($.AXUIElementSetAttributeValue(input, $('AXValue'), $(value)) !== 0) throw failure
        delay(0.09)
        checkInput(input, value, failure)
    }

    const name = path.split('/').pop()
    const isEditor = (el, role) => role === 'AXTextArea' && read(el, 'Title') === path
    const isPanel = el => read(el, 'Subrole') === 'AXTabPanel' && read(el, 'Title') === name
    // 即使没有控件获得焦点，窗口仍能响应 Command+P。
    const initial = waitFor(() => focus() || attribute(app, 'FocusedWindow'), 3500, 'WINDOW')
    if (!isEditor(initial, read(initial, 'Role'))) {
        key(35, true) // 按 Command+P 搜索文件
        const input = waitFor(() => {
            const el = focus()
            return read(el, 'Role') === 'AXComboBox' && ancestor(el, 'AXApplicationDialog') &&
                ['命令菜单', 'Command menu', 'Command Menu', '命令功能表'].includes(read(el, 'Title')) && el
        }, 3000, 'SEARCH')
        const dialog = ancestor(input, 'AXApplicationDialog')
        fill(input, path, 'SEARCH')
        waitFor(() => {
            checkInput(input, path, 'SEARCH')
            return find(dialog, (el, role) => {
                if (role !== 'AXStaticText') return false
                const text = read(el, 'Value')
                return text === name + ' ' + path || text === path
            }, 9)
        }, 3500, 'FILE')
        checkInput(input, path, 'SEARCH')
        key(36, false) // 仅在确认焦点仍位于目标搜索框后按回车
        delay(0.18)
    }

    // 复用已打开的标签页时，搜索结束后键盘焦点可能仍停留在网页区域。
    const panel = waitFor(() => {
        const current = focus()
        if (read(current, 'Role') === 'AXComboBox') return null
        const tab = ancestor(current, 'AXTabPanel') || find(attribute(app, 'FocusedWindow'), isPanel)
        return isPanel(tab) && find(tab, isEditor, 20) && tab
    }, 4000, 'LINE')
    const focusedPanel = ancestor(focus(), 'AXTabPanel')
    if (!focusedPanel || !$.CFEqual(panel, focusedPanel)) {
        guard()
        $.AXUIElementSetAttributeValue(panel, $('AXFocused'), $(true))
        waitFor(() => isPanel(ancestor(focus(), 'AXTabPanel')), 1200, 'LINE')
    }
    key(37, true) // 按 Command+L 打开行号输入框
    const field = waitFor(() => {
        const el = focus()
        return read(el, 'Role') === 'AXTextField' && isPanel(ancestor(el, 'AXTabPanel')) &&
            ['转到行', 'Go to line', '前往行', '移至行'].includes(read(el, 'Title')) && el
    }, 2000, 'LINE')
    fill(field, line, 'LINE')
    key(36, false)
    waitFor(() => {
        const el = focus()
        return isEditor(el, read(el, 'Role'))
    }, 1600, 'LINE')
    return 'OK'
}

function run(args) {
    try {
        return jump(args[0], args[1])
    } catch (error) {
        if (typeof error === 'string') return error
        throw error
    }
}
