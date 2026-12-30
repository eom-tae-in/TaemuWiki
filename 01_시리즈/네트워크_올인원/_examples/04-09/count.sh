#!/bin/bash
# 케이블 l1을 1초 동안 지나간 프레임 수를 세요.
rx() { cat /sys/class/net/l1a/statistics/rx_packets; }
A=$(rx); sleep 1; echo "1초 동안 $(( $(rx) - A ))개"
