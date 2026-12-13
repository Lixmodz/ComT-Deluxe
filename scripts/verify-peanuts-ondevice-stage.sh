#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STAGE="${1:-$ROOT/build/peanuts-ondevice/stage}"
fail() { echo "ERROR: $*" >&2; exit 1; }
[[ -d "$STAGE" ]] || fail "Missing on-device packer stage: $STAGE"

# Exact payload contract used by the pinned upstream PackNative / PackEngine implementation.
required=(
  lib/libpython3.14.so
  lib/libnxpack.so
  lib/libzbicdec.so
  lib/libcra.so
  lib/libdmsh_xlate.so
  lib/libSPIRV-Tools-shared.so
  lib/libdmsh_spvn.so
  lib/libdmsh_rwspin.so
  lib/libunoodle.so
  python/lib/python3.14/os.py
  python/lib/python3.14/site-packages/lz4/frame/__init__.py
  python/lib/python3.14/site-packages/lz4/frame/_frame.cpython-314-aarch64-linux-android.so
  python/lib/python3.14/lib-dynload/_nxyaz0.cpython-314-aarch64-linux-android.so
  python/bin/nxpack_worker
  bin/dm_pack_cli
)
for rel in "${required[@]}"; do
  [[ -s "$STAGE/$rel" ]] || fail "Missing required upstream packer payload: $rel"
done

# All libraries shipped to the Android app must be AArch64, not host x86-64 objects.
for lib in "$STAGE"/lib/*.so "$STAGE"/python/lib/python3.14/site-packages/lz4/frame/_frame.cpython-314-aarch64-linux-android.so "$STAGE"/python/lib/python3.14/lib-dynload/_nxyaz0.cpython-314-aarch64-linux-android.so; do
  file "$lib" | grep -Eqi 'ARM aarch64|AArch64' || fail "Not an AArch64 Android library: $lib ($(file -b "$lib"))"
done

echo "OK: pinned Peanuts Native on-device packer stage is complete."
du -sh "$STAGE"
