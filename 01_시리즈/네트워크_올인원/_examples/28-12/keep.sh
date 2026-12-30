pkill -f 'serve.py pay'; pkill -f 28-12/keep.py; sleep 0.2; ip netns exec pay setsid python3 -B /ex/28-12/keep.py >/dev/null 2>&1 &
sleep 0.5
