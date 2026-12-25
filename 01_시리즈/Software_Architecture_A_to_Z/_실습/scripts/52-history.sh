# 옛 저장소를 흉내 낸 git 저장소를 만들고, 기록에서 까닭을 찾아요. 진짜 저장소의 기록이 아니에요
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT; cd "$work" || exit 2
export GIT_AUTHOR_NAME=lab GIT_AUTHOR_EMAIL=lab@example.com GIT_COMMITTER_NAME=lab GIT_COMMITTER_EMAIL=lab@example.com GIT_CONFIG_GLOBAL=/dev/null; git init -q .
c() { local d=$1 m=$2; shift 2; for f in "$@"; do echo "$d $m" >> "$f"; done; [ -z "$LINE" ] || echo "$LINE" >> ReturnService.java; git add -A; GIT_AUTHOR_DATE="${d}T09:00:00+09:00" GIT_COMMITTER_DATE="${d}T09:00:00+09:00" git commit -q -m "$m"; LINE=; }
c 2018-03-02 "반납 화면" ReturnService.java returns.html
LINE='if (min < 3) p = 0;'; c 2019-07-11 "3분 안에 되돌려 놓으면 안 탄 것으로" ReturnService.java
LINE='if (cnt >= 10) p = 0;'; c 2021-05-20 "fix: 같은 자전거로 하루 80번 반납한 계정 막기 (#1182)" ReturnService.java PointDao.java
c 2022-02-08 "화면 색 바꾸기" returns.html; c 2023-04-01 "fix: 영수증 금액" ReturnService.java Receipt.java
LINE="if (memo != null && memo.contains(\"비\")) p = p + 100;"; c 2024-06-30 "장마 행사" ReturnService.java
c 2024-10-12 "fix: 행사 뒤에도 100점이 붙는다는 문의, 확인 중" PointDao.java; c 2025-11-03 "fix: 반납 두 번 눌림" ReturnService.java PointDao.java; c 2026-01-15 "안내 문구" returns.html
echo "[자주 바뀐 파일]"; git log --format= --name-only | sort | uniq -c | sort -rn
echo; echo "[고친 기록과 함께 바뀐 파일]"; git log --grep='^fix' --format= --name-only | sort | uniq -c | sort -rn
echo; echo "[이 줄은 언제, 왜 들어왔나]"
for s in 'cnt >= 10' 'contains("비")'; do echo "$s"; git log -S "$s" --format='   %as %s'; done
