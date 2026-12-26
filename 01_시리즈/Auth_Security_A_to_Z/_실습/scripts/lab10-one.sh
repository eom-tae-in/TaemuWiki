#!/usr/bin/env bash
# 기준 파일의 파이썬 하나를 그대로 돌려요. scripts/lab10-one.sh quick
cd "$(dirname "$0")/../lab10" && exec "${PY:-python3}" -B "$1.py"
