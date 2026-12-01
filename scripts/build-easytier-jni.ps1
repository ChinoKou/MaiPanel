param(
    [ValidateSet("all", "arm64-v8a", "armeabi-v7a", "x86", "x86_64")]
    [string[]]$Abis = @("arm64-v8a"),
    [string]$EasyTierRepo = ".local\external\EasyTier",
    [string]$OutputDir = ".local\external\easytier-android-out",
    [string]$ProxyUrl = ""
)

$ErrorActionPreference = "Stop"

if ($Abis -contains "all") {
    $Abis = @("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
}

$repoRoot = (Resolve-Path $EasyTierRepo).Path
$sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$ndkDir = (Get-ChildItem (Join-Path $sdkRoot "ndk") -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
if (-not $ndkDir) {
    throw "未找到本机 Android NDK 目录（SDK：$sdkRoot）"
}

if ($ProxyUrl) {
    $env:CARGO_HTTP_PROXY = $ProxyUrl
    $env:CARGO_NET_GIT_FETCH_WITH_CLI = "true"
    $env:HTTP_PROXY = $ProxyUrl
    $env:HTTPS_PROXY = $ProxyUrl
    $env:ALL_PROXY = $ProxyUrl
}

$env:ANDROID_NDK_HOME = $ndkDir
$env:ANDROID_NDK_ROOT = $ndkDir

$ndkLlvmPrebuilt = (Join-Path $ndkDir "toolchains\llvm\prebuilt\windows-x86_64") -replace '\\', '/'
$ndkSysroot = "$ndkLlvmPrebuilt/sysroot"
$env:LIBCLANG_PATH = "$ndkLlvmPrebuilt/bin"

$abiSpecs = @{
    "arm64-v8a" = @{
        RustTarget = "aarch64-linux-android"
        EnvKey = "AARCH64_LINUX_ANDROID"
        ClangTarget = "aarch64-linux-android29"
        IncludeSubdir = "aarch64-linux-android"
    }
    "armeabi-v7a" = @{
        RustTarget = "armv7-linux-androideabi"
        EnvKey = "ARMV7_LINUX_ANDROIDEABI"
        ClangTarget = "armv7a-linux-androideabi29"
        IncludeSubdir = "arm-linux-androideabi"
    }
    "x86" = @{
        RustTarget = "i686-linux-android"
        EnvKey = "I686_LINUX_ANDROID"
        ClangTarget = "i686-linux-android29"
        IncludeSubdir = "i686-linux-android"
    }
    "x86_64" = @{
        RustTarget = "x86_64-linux-android"
        EnvKey = "X86_64_LINUX_ANDROID"
        ClangTarget = "x86_64-linux-android29"
        IncludeSubdir = "x86_64-linux-android"
    }
}

$tmpDir = Join-Path (Resolve-Path ".local\external").Path "easytier-tmp"
New-Item -ItemType Directory -Force $tmpDir | Out-Null
$env:TMP = $tmpDir
$env:TEMP = $tmpDir
$env:TMPDIR = $tmpDir

$resolvedOutRoot = [System.IO.Path]::GetFullPath($OutputDir)
New-Item -ItemType Directory -Force $resolvedOutRoot | Out-Null

$jniDir = Join-Path $repoRoot "easytier-contrib\easytier-android-jni"
$readelf = Get-ChildItem (Join-Path $ndkDir "toolchains\llvm\prebuilt") -Recurse -Filter "llvm-readelf.exe" | Select-Object -First 1 -ExpandProperty FullName

Push-Location $jniDir
try {
    foreach ($abi in $Abis) {
        $spec = $abiSpecs[$abi]
        $rustTarget = $spec.RustTarget
        $envKey = $spec.EnvKey
        $clangTarget = $spec.ClangTarget
        $includeDir = "$ndkSysroot/usr/include/$($spec.IncludeSubdir)"

        Set-Item -Path "Env:CARGO_TARGET_${envKey}_RUSTFLAGS" -Value "-C link-arg=-Wl,-z,max-page-size=16384"
        Set-Item -Path "Env:CFLAGS_$($rustTarget -replace '-', '_')" -Value "-save-temps=obj"
        Set-Item -Path "Env:BINDGEN_EXTRA_CLANG_ARGS_$rustTarget" -Value "--target=$clangTarget --sysroot=$ndkSysroot -I$includeDir"

        Write-Output "=== 编译 EasyTier Android JNI [$abi] ($rustTarget) ==="
        cargo ndk -t $abi -P 29 -o $resolvedOutRoot build --release
        if ($LASTEXITCODE -ne 0) {
            throw "cargo ndk 编译 $abi 失败，退出码 $LASTEXITCODE"
        }

        $soPath = Join-Path (Join-Path $resolvedOutRoot $abi) "libeasytier_android_jni.so"
        if (-not (Test-Path $soPath)) {
            throw "未找到产物：$soPath"
        }
        $item = Get-Item $soPath
        $hash = (Get-FileHash $soPath -Algorithm SHA256).Hash.ToLower()
        Write-Output ("[$abi] SIZE=$([Math]::Round($item.Length / 1MB, 2)) MiB SHA256=$hash")
        if ($readelf) {
            $hasJniSymbol = (& $readelf --dyn-syms -W $soPath | Select-String "Java_com_easytier_jni_EasyTierJNI_runNetworkInstance")
            if (-not $hasJniSymbol) {
                throw "产物缺少 JNI 导出符号 Java_com_easytier_jni_EasyTierJNI_runNetworkInstance：$soPath"
            }
            $loadLines = & $readelf -lW $soPath | Select-String "^\s*LOAD"
            $loadLines | ForEach-Object { Write-Output $_.Line }
            if ($abi -eq "arm64-v8a" -or $abi -eq "x86_64") {
                foreach ($match in $loadLines) {
                    $alignHex = ($match.Line.Trim() -split '\s+')[-1]
                    if ([Convert]::ToInt64($alignHex, 16) -lt 16384) {
                        throw "64 位产物 $soPath 存在小于 16KB 的 LOAD 段对齐（$alignHex）"
                    }
                }
            }
        }
    }
} finally {
    Pop-Location
}

Write-Output "全部指定 ABI 编译完成：$($Abis -join ', ')"
Write-Output "请在 local.properties 中设置：maipanel.easytierJniLibsDir=$($OutputDir -replace '\\', '/')"
