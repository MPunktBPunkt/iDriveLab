#!/bin/sh
exec >/home/martin/projects/idrivelab/tmp/debug-channel-full.log 2>&1
set -x
. /home/martin/projects/mobile/android-lab/logs/adb-lab.env
export ADB_REVERSE_PORT=18765
export RHMI_DEBUG_QUICK=1
/home/martin/projects/idrivelab/scripts/lab-basic-rhmi-debug-channel.sh
echo EXIT=$?