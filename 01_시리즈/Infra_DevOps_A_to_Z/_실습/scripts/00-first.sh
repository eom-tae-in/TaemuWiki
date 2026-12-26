# 00장: 지시서의 전환 실험을 그대로 돌리고, 배포 담당자가 본 것과 이용자가 본 것을 나란히 놓아요
. "$(dirname "$0")/../common.sh"; J=$(jar)
say "[단위 테스트]"; grep -h -o 'tests="[0-9]*" errors="[0-9]*" skipped="[0-9]*" failures="[0-9]*"' "$LAB08"/demo/target/surefire-reports/TEST-*.xml
say; say "[같은 JAR, 설정 두 가지]"; env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS $PY "$LAB08/release_lab.py"
