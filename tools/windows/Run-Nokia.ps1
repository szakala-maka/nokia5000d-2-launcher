# Windows PowerShell 5.1. Use a private AVD directory, never a user's phone.
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$DataRoot = "$env:LOCALAPPDATA\Nokia5000Preview",
    [ValidateRange(5554,5682)][int]$Port = 5576,
    [string]$Apk,
    [switch]$Headless
)
$ErrorActionPreference = 'Stop'
if (!$Sdk) { $Sdk = $env:ANDROID_SDK_ROOT }
if (!$Sdk) { $Sdk = "$env:LOCALAPPDATA\Android\Sdk" }
if (!$Apk) {
    $files = @(Get-ChildItem -LiteralPath $PSScriptRoot -Filter 'Nokia-5000d-2-Native-Launcher-v*.apk')
    if ($files.Count -ne 1) { throw "Extract the whole ZIP first. Keep exactly one Nokia launcher APK next to this script." }
    $Apk = $files[0].FullName
}
$Apk = (Resolve-Path -LiteralPath $Apk).Path
if ($Port % 2) { throw "Choose an even emulator port." }
$adb = "$Sdk\platform-tools\adb.exe"
$emu = "$Sdk\emulator\emulator.exe"
$image = 'system-images\android-36\default\x86_64'
if (!(Test-Path $adb) -or !(Test-Path $emu) -or !(Test-Path "$Sdk\$image\system.img")) {
    $manager = "$Sdk\cmdline-tools\latest\bin\sdkmanager.bat"
    if (!(Test-Path $manager)) {
        throw "Install Android Studio and Android SDK Command-line Tools (latest) in SDK Manager. See README.txt. Checked $Sdk"
    }
    if (!$env:JAVA_HOME -and (Test-Path "$env:ProgramFiles\Android\Android Studio\jbr\bin\java.exe")) {
        $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
    }
    Write-Host "The Android emulator, platform tools or Android 36 x86_64 default image is missing."
    if ($Headless -or (Read-Host "Install these packages from Google into $Sdk (several GB)? [y/N]") -ne 'y') { throw 'SDK setup cancelled.' }
    & $manager "--sdk_root=$Sdk" 'platform-tools' 'emulator' 'system-images;android-36;default;x86_64'
    if ($LASTEXITCODE -ne 0 -or !(Test-Path "$Sdk\$image\system.img")) { throw "Android SDK installation failed. See README.txt." }
}
$env:ANDROID_HOME = $Sdk
$env:ANDROID_AVD_HOME = [IO.Path]::GetFullPath($DataRoot)
$avd = 'Nokia5000Preview'
$serial = "emulator-$Port"
$dir = "$env:ANDROID_AVD_HOME\$avd.avd"
$ini = "$env:ANDROID_AVD_HOME\$avd.ini"
function Invoke-PreviewDevice {
    & $adb -s $serial @args
    if ($LASTEXITCODE -ne 0) { throw "Android command failed on $serial." }
}
function Test-PreviewDevice {
    $name = & $adb -s $serial emu avd name 2>$null
    return ($LASTEXITCODE -eq 0 -and $name -contains $avd)
}
$devices = & $adb devices
if ($LASTEXITCODE -ne 0) { throw "Failed to start Android platform tools." }
if ($devices -match "^$serial\s") {
    if (!(Test-PreviewDevice)) { throw "$serial is busy. Close the other emulator or use -Port with another even number." }
} else {
    if (!(Test-Path -LiteralPath $ini)) {
        if (Test-Path -LiteralPath $dir) { throw "Unexpected existing folder $dir. Use another -DataRoot." }
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
        $utf8 = New-Object Text.UTF8Encoding($false)
        [IO.File]::WriteAllLines("$dir\config.ini", @(
            "AvdId=$avd","avd.ini.displayname=Nokia 5000 Preview",'avd.ini.encoding=UTF-8',
            'abi.type=x86_64','hw.cpu.arch=x86_64','hw.cpu.ncore=2','hw.ramSize=2048',
            'hw.lcd.height=640','hw.lcd.width=480','hw.lcd.density=180',
            'hw.keyboard=yes','hw.dPad=yes','hw.mainKeys=yes','showDeviceFrame=no',
            'hw.audioInput=no','hw.camera.back=none','hw.camera.front=none',
            'disk.dataPartition.size=4G','tag.id=default',"image.sysdir.1=$image\"
        ),$utf8)
        [IO.File]::WriteAllLines($ini,@('avd.ini.encoding=UTF-8',"path=$dir",'target=android-36'),$utf8)
    }
    $arguments = "-avd $avd -port $Port -no-snapshot -no-boot-anim -gpu software"
    if ($Headless) { $arguments += ' -no-window -no-audio' }
    Write-Host 'Starting Android. First boot may take a few minutes.'
    $style = if ($Headless) { "Hidden" } else { "Normal" }
    $process = Start-Process -FilePath $emu -ArgumentList $arguments -WindowStyle $style -PassThru -RedirectStandardOutput "$DataRoot\boot.log" -RedirectStandardError "$DataRoot\error.log"
}
$deadline = (Get-Date).AddMinutes(15)
do {
    Start-Sleep -Seconds 2
    if (($process -and $process.HasExited) -or (Get-Date) -gt $deadline) { throw "Android did not start. Check virtualization and $DataRoot\error.log." }
    $connected = (& $adb devices) -match "^$serial\s+device$"
} until ($connected -and ((Invoke-PreviewDevice shell getprop sys.boot_completed) -eq '1'))
if (!(Test-PreviewDevice)) { throw 'Unexpected virtual device. Installation cancelled.' }
Invoke-PreviewDevice shell input keyevent WAKEUP
Invoke-PreviewDevice shell wm dismiss-keyguard
Invoke-PreviewDevice shell svc power stayon true
Invoke-PreviewDevice install --no-incremental -r $Apk
Invoke-PreviewDevice shell am start -W -n org.retro.nokia/.Home
if ($Headless) { return }
Write-Host @'
Use the emulator keyboard or focus this console for translated keys.
Arrows navigate     Enter selects      F1 / F2 are the softkeys
0-9 * # dial/type   Backspace clears   Esc cancels or exits a game
C calls             End sends End call      F12 closes this console
Close the Android window to shut down the virtual device.
'@
$map = @{UpArrow=19;DownArrow=20;LeftArrow=21;RightArrow=22;Enter=23;F1=131;F2=132;Backspace=67;Escape=111;C=5;End=6}
while ($true) {
    $key = [Console]::ReadKey($true)
    $name = $key.Key.ToString()
    if ($name -eq 'F12') { break }
    $code = $map[$name]
    if ($key.KeyChar -match '^[0-9]$') { $code = 7 + [int]([string]$key.KeyChar) }
    if ($key.KeyChar -eq '*') { $code = 17 }
    if ($key.KeyChar -eq '#') { $code = 18 }
    if ($null -ne $code) {
        if (!(Test-PreviewDevice)) { break }
        Invoke-PreviewDevice shell input keyevent $code
    }
}
