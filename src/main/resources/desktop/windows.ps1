# 使用 Windows PowerShell 5.1，仅操作前台的 Codex 窗口及其控件。
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
Add-Type -AssemblyName @('UIAutomationClient', 'UIAutomationTypes', 'System.Windows.Forms')
Add-Type -Namespace Codex -Name Window -MemberDefinition @'
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern System.IntPtr GetForegroundWindow();
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool SetForegroundWindow(System.IntPtr hwnd);
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool IsIconic(System.IntPtr hwnd);
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool ShowWindowAsync(System.IntPtr hwnd, int command);
'@

function Get-CodexWindow {
    $front = [Codex.Window]::GetForegroundWindow()
    $windows = @(Get-Process -Name @('Codex', 'ChatGPT') -ErrorAction SilentlyContinue |
        Where-Object { $_.MainWindowHandle -ne [IntPtr]::Zero })
    $current = $windows | Where-Object { $_.MainWindowHandle -eq $front }
    if ($current) { return $current.MainWindowHandle }
    if ($windows.Count -eq 1) { return $windows[0].MainWindowHandle }
}

function Assert-CodexFocus {
    if ([Codex.Window]::GetForegroundWindow() -ne $window) { throw 'FOCUS' }
}

function Wait-Control($check, $ms, $failure) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        Assert-CodexFocus
        try {
            $value = & $check
            if ($value) { return $value }
        } catch [System.Windows.Automation.ElementNotAvailableException] {}
        Start-Sleep -Milliseconds 80
    } while ($timer.ElapsedMilliseconds -lt $ms)
    throw $failure
}

function Send-CodexKey($keys) {
    Assert-CodexFocus
    [System.Windows.Forms.SendKeys]::SendWait($keys)
}

function Confirm-Field($field, $value, $failure) {
    Assert-CodexFocus
    $focused = [System.Windows.Automation.AutomationElement]::FocusedElement
    if (!$focused -or ![System.Windows.Automation.Automation]::Compare($field, $focused) -or
        $field.GetCurrentPattern([System.Windows.Automation.ValuePattern]::Pattern).Current.Value -cne $value) {
        throw $failure
    }
}

function Set-Field($field, $value, $failure) {
    Assert-CodexFocus
    if (!$field.Current.HasKeyboardFocus) { throw $failure }
    $field.GetCurrentPattern([System.Windows.Automation.ValuePattern]::Pattern).SetValue($value)
    Start-Sleep -Milliseconds 110
    Confirm-Field $field $value $failure
}

function Find-ByName($name) {
    $condition = [System.Windows.Automation.PropertyCondition]::new(
        [System.Windows.Automation.AutomationElement]::NameProperty, $name)
    return $root.FindFirst([System.Windows.Automation.TreeScope]::Descendants, $condition)
}

function Open-CodexFile {
    $path = $env:IDEA_CODEX_FILE
    $line = $env:IDEA_CODEX_LINE
    $name = [IO.Path]::GetFileName($path)
    $window = Get-CodexWindow
    if (!$window) {
        Start-Process 'codex://launch'
        for ($i = 0; $i -lt 55 -and !$window; ++$i) {
            Start-Sleep -Milliseconds 100
            $window = Get-CodexWindow
        }
    }
    if (!$window) { throw 'APP' }
    if ([Codex.Window]::IsIconic($window)) { [void][Codex.Window]::ShowWindowAsync($window, 9) }
    [void][Codex.Window]::SetForegroundWindow($window)
    Start-Sleep -Milliseconds 300
    Assert-CodexFocus
    $root = [System.Windows.Automation.AutomationElement]::FromHandle($window)
    $processId = $root.Current.ProcessId
    $edit = [System.Windows.Automation.ControlType]::Edit
    $combo = [System.Windows.Automation.ControlType]::ComboBox
    Send-CodexKey '^p'
    $search = Wait-Control {
        $el = [System.Windows.Automation.AutomationElement]::FocusedElement
        if ($el.Current.ProcessId -eq $processId -and
            $el.Current.ControlType -in @($edit, $combo) -and
            $el.Current.Name -in @('Command menu','命令菜单','命令功能表','Search files','搜索文件','搜尋檔案')) {
            return $el
        }
    } 3200 'SEARCH'
    Set-Field $search $path 'SEARCH'
    [void](Wait-Control {
        Confirm-Field $search $path 'SEARCH'
        $match = Find-ByName ($name + ' ' + $path)
        if (!$match) { $match = Find-ByName ($name + ' ' + $path.Replace('\','/')) }
        return $match
    } 3500 'FILE')
    Confirm-Field $search $path 'SEARCH'
    Send-CodexKey '{ENTER}'
    Start-Sleep -Milliseconds 250
    $editor = Wait-Control {
        $el = Find-ByName $path
        if (!$el) { $el = Find-ByName $path.Replace('\','/') }
        if ($el -and $el.Current.IsKeyboardFocusable -and !$el.Current.IsOffscreen -and
            $el.Current.ControlType -in @($edit, [System.Windows.Automation.ControlType]::Document)) {
            return $el
        }
    } 4000 'LINE'
    Assert-CodexFocus
    $editor.SetFocus()
    [void](Wait-Control { $editor.Current.HasKeyboardFocus } 1200 'LINE')
    Send-CodexKey '^l'
    $field = Wait-Control {
        $el = [System.Windows.Automation.AutomationElement]::FocusedElement
        if ($el.Current.ProcessId -eq $processId -and $el.Current.ControlType -eq $edit -and
            $el.Current.Name -in @('Go to line','转到行','移至行','前往行')) { return $el }
    } 2000 'LINE'
    Set-Field $field $line 'LINE'
    Send-CodexKey '{ENTER}'
    [void](Wait-Control { $editor.Current.HasKeyboardFocus } 1600 'LINE')
    return 'OK'
}

try { Open-CodexFile } catch { $_.Exception.Message }
