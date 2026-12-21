#!/usr/bin/env bash
# Synthetic test values only. Keep the key and PIN out of the iKernel argument list.
set -euo pipefail
binary=$1
umask 077
dir=$(mktemp -d)
trap 'rm -f -- "$dir/oneios.lock" "$dir/oneios.bag"; rmdir -- "$dir"' EXIT
request() {
    local actual=0
    printf '%s%s' 12345678901234567890123456789012 "$2" |
        timeout 40 qemu-aarch64 "$binary" --oneios-keybag "$dir" "$1" || actual=$?
    if [[ $actual != "$3" ]]; then
        echo "Unexpected exit code $actual for $1 (expected $3)" >&2
        exit 1
    fi
}
request enroll 024681024681 0
test "$(stat -c '%a:%s' "$dir/oneios.bag")" = '600:140'
request enroll 000000000000 5
request verify 024680 3
request verify 024681 0
request change 024681003579003579 0
request verify 024681 3
request verify 003579 0
echo 'ARM64 iKernel keybag smoke test passed'
