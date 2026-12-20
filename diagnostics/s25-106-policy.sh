#!/bin/sh
# Exercise the exact staged functions with fake properties and clock files.
set -eu
script=${1:?oneios_switch.sh}
sh -n "$script"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
for fn in s25_family clocks_top_pick clock_top clocks_save cap_battery_level cap_case_level cap_pct; do
    sed -n "/^${fn}()/,/^}/p" "$script" >> "$work/functions"
done
. "$work/functions"
getprop() {
    case "$1" in
        ro.product.model) echo "$model" ;;
        ro.product.device) echo "$board" ;;
        ro.soc.model) echo "$soc" ;;
    esac
}
soc=SM8750
for row in SM-S931B:pa1q SM-S936B:pa2q SM-S938U:pa3q; do
    model=${row%:*} board=${row#*:}
    s25_family
    for ENGINE in ikernel xnu; do
        clocks_top_pick false
        test "$CLOCKS_TOP:$S25_POLICY" = oneui:1
    done
done
board=pa2q
if s25_family; then exit 1; fi
model=SM-S936B soc=SM8650
if s25_family; then exit 1; fi
soc=SM8750
T=$work/tree CTL=$work/control
cpu=$T/sys/devices/system/cpu
pol=$cpu/cpufreq/policy6
kgsl=$T/sys/class/kgsl/kgsl-3d0
mkdir -p "$CTL/base" "$pol" "$cpu/cpufreq_limit" "$kgsl" "$T/sys/kernel/gpu"
echo 4473600 > "$pol/cpuinfo_max_freq"
echo 1017600 > "$pol/cpuinfo_min_freq"
echo 1017600 > "$pol/scaling_min_freq"
echo 1747200 > "$pol/scaling_max_freq"
echo 1747200 > "$cpu/cpufreq_limit/cpufreq_max_limit"
echo -1 > "$cpu/cpufreq_limit/cpufreq_min_limit"
echo 600000000 > "$kgsl/max_gpuclk"
echo "1200000000 600000000" > "$kgsl/gpu_available_frequencies"
echo 600 > "$T/sys/kernel/gpu/gpu_max_clock"
echo "1200 600" > "$T/sys/kernel/gpu/gpu_freq_table"
clocks_save
grep -q 'scaling_max_freq 1747200 1747200$' "$CTL/base/clocks"
grep -q 'cpufreq_max_limit 1747200 1747200$' "$CTL/base/clocks"
if grep -q 'gpu' "$CTL/base/clocks"; then exit 1; fi
CASE_POLICY=s25-balanced CAP_CELL_LIMIT=470 SOC_ON=0
for pair in 419:0 420:1 439:1 440:2 469:2 470:3; do
    cap_battery_level "${pair%:*}" 0
    test "$LV" = "${pair#*:}"
done
for pair in 419:0 420:1 439:1 440:2 459:2 460:3; do
    cap_case_level "${pair%:*}" 0
    test "$LV" = "${pair#*:}"
done
cap_case_level 420 20
test "$LV" = 2
cap_battery_level 419 20
test "$LV" = 1
BATTERY_LEVEL=2 CASE_LEVEL=1
cap_pct
test "$PCT" = 60
CASE_LEVEL=3
cap_pct
test "$PCT" = 50
CASE_POLICY=standard CAP_CELL_LIMIT=550
cap_battery_level 470 0
test "$LV" = 0
echo 'S25 clock, temperature, hysteresis and isolation checks passed.'
