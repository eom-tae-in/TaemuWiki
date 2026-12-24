#!/bin/bash
# DB 실습을 실행하고 결과를 _실습/기록/db/에 남겨요. 먼저 _실습에서 docker compose up -d mysql postgres
#   ./db/record.sh                사건표 전부와 프로그램 전부
#   ./db/record.sh 13             이름이 13으로 시작하는 사건표만
#   ./db/record.sh LastStation    프로그램 하나만
cd "$(dirname "$0")/../app"; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/db
run() { if ./gradlew -q --console=plain :sessions:go -Pmain=$1 > /tmp/$1.txt 2>/tmp/$1.err; then cp /tmp/$1.txt ../기록/db/$1.txt; echo "통과 $1"
        else echo "실패 $1"; cat /tmp/$1.txt; grep -v 'Picked up' /tmp/$1.err | head -12; fi; }
case "${1:-}" in
  [A-Z]*) run "$1" ;;
  *) ./gradlew -q --console=plain :sessions:play -Pt="${1:-}" 2>/dev/null; [[ -z ${1:-} ]] && for p in LastStation InspectTwo; do run $p; done ;;
esac
