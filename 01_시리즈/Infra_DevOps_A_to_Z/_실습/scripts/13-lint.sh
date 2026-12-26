# 13장: 켜기 전에 읽어서 찾는 검사. Dockerfile과 Compose (C01)
. "$(dirname "$0")/../common.sh"
say "[나쁜 Dockerfile에 hadolint]"; hadolint --no-color "$LAB/images/ch13/bad.Dockerfile" | sed -E 's/^[^:]*:([0-9]+) (DL|SC)([0-9]+) [a-z]+: /  \1번째 줄 \2\3: /' | sed -E 's/^(.{84}).{2,}/\1…/'; say "  종료 코드 ${PIPESTATUS[0]}"
say; say "[이 책의 Dockerfile 셋]"; for f in lab08/demo/Dockerfile apps/labapp/Dockerfile capstone/app/Dockerfile; do hadolint "$LAB/$f" && say "  $f: 지적 0건"; done
say; say "[Compose가 마지막에 쓰는 값]"; docker compose -f "$LAB08/compose.yaml" config --quiet && docker compose -f "$LAB08/compose.yaml" config | grep -E '^    (image|mem_limit|read_only|stop_grace_period):|MAP_ENABLED|RELEASE_ID|host_ip|published|target: 8080' | sed -E 's/^ +/  /'
