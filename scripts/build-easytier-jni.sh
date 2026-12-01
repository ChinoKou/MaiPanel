#!/usr/bin/env bash
set -euo pipefail

ABIS=()
EASYTIER_REPO=".local/external/EasyTier"
OUTPUT_DIR=".local/external/easytier-android-out"
NDK_DIR=""
PROXY_URL=""
VERIFY_ONLY="false"
INSTALL_RUST_TARGET="false"
REQUIRE_ELF_TOOLS="false"

usage() {
  cat <<'EOF'
用法: build-easytier-jni.sh [选项]

选项:
  --abi <abi>              目标 ABI（all | arm64-v8a | armeabi-v7a | x86 | x86_64），可重复指定或逗号分隔；默认 arm64-v8a
  --easytier-repo <path>   EasyTier 源码根目录，默认 .local/external/EasyTier
  --output-dir <path>      输出 jniLibs 根目录，默认 .local/external/easytier-android-out
  --ndk-dir <path>         指定 Android NDK 根目录，未提供时自动探测
  --proxy <url>            可选代理地址，供 cargo 与 git 拉取依赖
  --install-rust-target    在 EasyTier 源码目录内执行 rustup target add，确保安装到其 rust-toolchain.toml 对应工具链
  --require-elf-tools      缺少 llvm-readelf/readelf 时直接失败退出，不跳过 ELF 校验
  --verify-only            仅校验已有产物（文件、16KB 页对齐与 JNI 符号），不执行编译
  -h, --help               显示帮助
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --abi)
      [[ $# -ge 2 ]] || { echo "缺少 --abi 参数值" >&2; exit 1; }
      IFS=',' read -r -a parsed_abis <<< "$2"
      for item in "${parsed_abis[@]}"; do
        [[ -n "${item}" ]] && ABIS+=("${item}")
      done
      shift 2
      ;;
    --easytier-repo)
      [[ $# -ge 2 ]] || { echo "缺少 --easytier-repo 参数值" >&2; exit 1; }
      EASYTIER_REPO="$2"
      shift 2
      ;;
    --output-dir)
      [[ $# -ge 2 ]] || { echo "缺少 --output-dir 参数值" >&2; exit 1; }
      OUTPUT_DIR="$2"
      shift 2
      ;;
    --ndk-dir)
      [[ $# -ge 2 ]] || { echo "缺少 --ndk-dir 参数值" >&2; exit 1; }
      NDK_DIR="$2"
      shift 2
      ;;
    --proxy)
      [[ $# -ge 2 ]] || { echo "缺少 --proxy 参数值" >&2; exit 1; }
      PROXY_URL="$2"
      shift 2
      ;;
    --install-rust-target)
      INSTALL_RUST_TARGET="true"
      shift
      ;;
    --require-elf-tools)
      REQUIRE_ELF_TOOLS="true"
      shift
      ;;
    --verify-only)
      VERIFY_ONLY="true"
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "未知参数：$1" >&2
      usage >&2
      exit 1
      ;;
  esac
done

if [[ ${#ABIS[@]} -eq 0 ]]; then
  ABIS=("arm64-v8a")
fi

RESOLVED_ABIS=()
for abi in "${ABIS[@]}"; do
  if [[ "${abi}" == "all" ]]; then
    RESOLVED_ABIS=("armeabi-v7a" "arm64-v8a" "x86" "x86_64")
    break
  fi
  case "${abi}" in
    armeabi-v7a|arm64-v8a|x86|x86_64)
      RESOLVED_ABIS+=("${abi}")
      ;;
    *)
      echo "不支持的 ABI：${abi}" >&2
      exit 1
      ;;
  esac
done

abi_rust_target() {
  case "$1" in
    armeabi-v7a) echo "armv7-linux-androideabi" ;;
    arm64-v8a)   echo "aarch64-linux-android" ;;
    x86)         echo "i686-linux-android" ;;
    x86_64)      echo "x86_64-linux-android" ;;
  esac
}

abi_env_key() {
  case "$1" in
    armeabi-v7a) echo "ARMV7_LINUX_ANDROIDEABI" ;;
    arm64-v8a)   echo "AARCH64_LINUX_ANDROID" ;;
    x86)         echo "I686_LINUX_ANDROID" ;;
    x86_64)      echo "X86_64_LINUX_ANDROID" ;;
  esac
}

abi_clang_target() {
  case "$1" in
    armeabi-v7a) echo "armv7a-linux-androideabi29" ;;
    arm64-v8a)   echo "aarch64-linux-android29" ;;
    x86)         echo "i686-linux-android29" ;;
    x86_64)      echo "x86_64-linux-android29" ;;
  esac
}

abi_include_subdir() {
  case "$1" in
    armeabi-v7a) echo "arm-linux-androideabi" ;;
    arm64-v8a)   echo "aarch64-linux-android" ;;
    x86)         echo "i686-linux-android" ;;
    x86_64)      echo "x86_64-linux-android" ;;
  esac
}

resolve_ndk_dir() {
  if [[ -n "${NDK_DIR}" ]]; then
    echo "${NDK_DIR}"
    return 0
  fi
  if [[ -n "${ANDROID_NDK_HOME:-}" && -d "${ANDROID_NDK_HOME}" ]]; then
    echo "${ANDROID_NDK_HOME}"
    return 0
  fi
  if [[ -n "${ANDROID_NDK_ROOT:-}" && -d "${ANDROID_NDK_ROOT}" ]]; then
    echo "${ANDROID_NDK_ROOT}"
    return 0
  fi
  local sdk_root="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  if [[ -z "${sdk_root}" ]]; then
    if [[ "$(uname -s)" == "Darwin" ]]; then
      sdk_root="${HOME}/Library/Android/sdk"
    else
      sdk_root="${HOME}/Android/Sdk"
    fi
  fi
  if [[ -d "${sdk_root}/ndk" ]]; then
    local latest
    latest="$(ls -1 "${sdk_root}/ndk" | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1 || true)"
    if [[ -n "${latest}" && -d "${sdk_root}/ndk/${latest}" ]]; then
      echo "${sdk_root}/ndk/${latest}"
      return 0
    fi
  fi
  return 1
}

find_readelf() {
  local ndk_path="${1:-}"
  if [[ -n "${ndk_path}" && -d "${ndk_path}/toolchains/llvm/prebuilt" ]]; then
    local found
    found="$(find "${ndk_path}/toolchains/llvm/prebuilt" -maxdepth 3 -type f -name "llvm-readelf" 2>/dev/null | head -n 1 || true)"
    if [[ -n "${found}" ]]; then
      echo "${found}"
      return 0
    fi
  fi
  if [[ -n "${ANDROID_SDK_ROOT:-}" && -d "${ANDROID_SDK_ROOT}/ndk" ]]; then
    local found
    found="$(find "${ANDROID_SDK_ROOT}/ndk" -type f -name "llvm-readelf" 2>/dev/null | head -n 1 || true)"
    if [[ -n "${found}" ]]; then
      echo "${found}"
      return 0
    fi
  fi
  if command -v llvm-readelf >/dev/null 2>&1; then
    command -v llvm-readelf
    return 0
  fi
  if command -v readelf >/dev/null 2>&1; then
    command -v readelf
    return 0
  fi
  return 1
}

compute_sha256() {
  local target_file="$1"
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "${target_file}" | awk '{print $1}'
  else
    shasum -a 256 "${target_file}" | awk '{print $1}'
  fi
}

verify_so() {
  local abi="$1"
  local so_path="$2"
  local readelf_bin="${3:-}"

  if [[ ! -f "${so_path}" ]]; then
    echo "未找到产物：${so_path}" >&2
    exit 1
  fi
  local size_bytes hash
  size_bytes="$(wc -c < "${so_path}" | tr -d ' ')"
  hash="$(compute_sha256 "${so_path}")"
  printf '[%s] SIZE=%s bytes SHA256=%s\n' "${abi}" "${size_bytes}" "${hash}"

  if [[ -z "${readelf_bin}" ]]; then
    if [[ "${REQUIRE_ELF_TOOLS}" == "true" ]]; then
      echo "未找到 llvm-readelf 或 readelf，无法完成 ELF 符号与 16KB 页对齐校验" >&2
      exit 1
    fi
    echo "警告：未找到 llvm-readelf 或 readelf，跳过 ELF 符号与页对齐检查" >&2
    return 0
  fi

  if ! "${readelf_bin}" --dyn-syms -W "${so_path}" | grep -F "Java_com_easytier_jni_EasyTierJNI_runNetworkInstance" >/dev/null; then
    echo "产物缺少 JNI 导出符号 Java_com_easytier_jni_EasyTierJNI_runNetworkInstance：${so_path}" >&2
    exit 1
  fi

  local load_lines
  load_lines="$("${readelf_bin}" -lW "${so_path}" | awk '$1 == "LOAD"')"
  echo "${load_lines}"

  if [[ "${abi}" == "arm64-v8a" || "${abi}" == "x86_64" ]]; then
    while IFS= read -r line; do
      [[ -z "${line}" ]] && continue
      local align_hex align_dec
      align_hex="$(awk '{print $NF}' <<< "${line}")"
      align_dec=$((align_hex))
      if (( align_dec < 16384 )); then
        echo "64 位产物 ${so_path} 存在小于 16KB 的 LOAD 段对齐（${align_hex}）" >&2
        exit 1
      fi
    done <<< "${load_lines}"
  fi
}

if [[ "${VERIFY_ONLY}" == "true" ]]; then
  READELF_BIN="$(find_readelf "${NDK_DIR}" || true)"
  for abi in "${RESOLVED_ABIS[@]}"; do
    verify_so "${abi}" "${OUTPUT_DIR}/${abi}/libeasytier_android_jni.so" "${READELF_BIN}"
  done
  exit 0
fi

RESOLVED_NDK="$(resolve_ndk_dir || true)"
if [[ -z "${RESOLVED_NDK}" || ! -d "${RESOLVED_NDK}" ]]; then
  echo "未找到 Android NDK 目录，请设置 ANDROID_NDK_HOME 或通过 --ndk-dir 指定" >&2
  exit 1
fi

if [[ ! -d "${EASYTIER_REPO}" ]]; then
  echo "未找到 EasyTier 源码目录：${EASYTIER_REPO}" >&2
  exit 1
fi

if [[ -n "${PROXY_URL}" ]]; then
  export CARGO_HTTP_PROXY="${PROXY_URL}"
  export CARGO_NET_GIT_FETCH_WITH_CLI="true"
  export HTTP_PROXY="${PROXY_URL}"
  export HTTPS_PROXY="${PROXY_URL}"
  export ALL_PROXY="${PROXY_URL}"
fi

export ANDROID_NDK_HOME="${RESOLVED_NDK}"
export ANDROID_NDK_ROOT="${RESOLVED_NDK}"

NDK_LLVM="$(find "${RESOLVED_NDK}/toolchains/llvm/prebuilt" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
if [[ -z "${NDK_LLVM}" || ! -d "${NDK_LLVM}/sysroot" ]]; then
  echo "无法在 NDK 中定位 LLVM sysroot：${RESOLVED_NDK}" >&2
  exit 1
fi
NDK_SYSROOT="${NDK_LLVM}/sysroot"

mkdir -p "${OUTPUT_DIR}"
RESOLVED_OUT_ROOT="$(cd "${OUTPUT_DIR}" && pwd)"
RESOLVED_REPO_ROOT="$(cd "${EASYTIER_REPO}" && pwd)"
JNI_DIR="${RESOLVED_REPO_ROOT}/easytier-contrib/easytier-android-jni"
READELF_BIN="$(find_readelf "${RESOLVED_NDK}" || true)"

for abi in "${RESOLVED_ABIS[@]}"; do
  rust_target="$(abi_rust_target "${abi}")"
  rust_target_env="${rust_target//-/_}"
  env_key="$(abi_env_key "${abi}")"
  clang_target="$(abi_clang_target "${abi}")"
  include_subdir="$(abi_include_subdir "${abi}")"

  export "CARGO_TARGET_${env_key}_RUSTFLAGS=-C link-arg=-Wl,-z,max-page-size=16384"
  bindgen_clang_args="--target=${clang_target} --sysroot=${NDK_SYSROOT} -I${NDK_SYSROOT}/usr/include/${include_subdir}"
  export "BINDGEN_EXTRA_CLANG_ARGS_${rust_target_env}=${bindgen_clang_args}"

  echo "=== 编译 EasyTier Android JNI [${abi}] (${rust_target}) ==="
  (
    cd "${JNI_DIR}"
    if [[ "${INSTALL_RUST_TARGET}" == "true" ]]; then
      rustup target add "${rust_target}"
    fi
    rustc --version
    # cargo-ndk v4.1.2 会覆写下划线键名 BINDGEN_EXTRA_CLANG_ARGS_<target_underscored> 且省略 --target API 级别，
    # bindgen 优先读取带连字符的原始 target 键名，经 env 透传可避免 NDK r30 cdefs.h 报无版本号三元组错误。
    env "BINDGEN_EXTRA_CLANG_ARGS_${rust_target}=${bindgen_clang_args}" \
      cargo ndk -t "${abi}" -P 29 -o "${RESOLVED_OUT_ROOT}" build --release
  )

  verify_so "${abi}" "${RESOLVED_OUT_ROOT}/${abi}/libeasytier_android_jni.so" "${READELF_BIN}"
done

echo "全部指定 ABI 编译完成：${RESOLVED_ABIS[*]}"
echo "可在 local.properties 中设置：maipanel.easytierJniLibsDir=${OUTPUT_DIR}"
