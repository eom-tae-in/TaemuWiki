# 결정이 두 번 바뀐 뒤 "처음에는 왜 한 커밋이었나요?"를 찾아요. 한 팀은 같은 파일을 고쳐 쓰고, 한 팀은 새 결정문을 더해요
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
export GIT_AUTHOR_NAME=lab GIT_AUTHOR_EMAIL=lab@example.com GIT_COMMITTER_NAME=lab GIT_COMMITTER_EMAIL=lab@example.com GIT_CONFIG_GLOBAL=/dev/null
first='# 저장 방법
한 커밋으로 저장한다. 까닭: 반납 화면에서 잔액을 바로 보여 준다.'
second='# 저장 방법
커밋을 나눈다. 까닭: 지급 오류가 반납을 멈췄다.'
mkdir "$work/edit" "$work/add"
(cd "$work/edit" && git init -q . && echo "$first" > 저장_방법.md && git add . && git commit -qm "저장 방법" && echo "$second" > 저장_방법.md && git commit -qam "저장 방법 정리")
(cd "$work/add" && git init -q . && echo "$first" > ADR-001.md && git add . && git commit -qm "ADR-001" && echo "$second" > ADR-002.md && echo "상태: 대체됨 → ADR-002" >> ADR-001.md && git add . && git commit -qm "ADR-002, 001을 대체")
for d in edit add; do cd "$work/$d" || exit 2
  [ $d = edit ] && echo "[같은 파일을 고쳐 쓴 팀]" || echo "[새 결정문을 더한 팀]"
  echo "지금 파일에서 '잔액을 바로' 찾기: $(grep -l '잔액을 바로' * || echo 없음)"
  echo "바뀐 기록까지 파기: $(git log --format='%s' -S'잔액을 바로' | paste -sd, | sed 's/,/, /')"
  echo "지금 폴더의 결정문: $(ls | paste -sd' ')"; echo
done | sed '$d'
