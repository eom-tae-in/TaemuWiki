#!/bin/bash
# 임시 폴더에 저장소를 만들어 git이 무엇을 저장하는지 봐요. 여러분의 저장소는 건드리지 않아요
T=$(mktemp -d); trap 'rm -rf $T' EXIT; cd $T; export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null
export GIT_AUTHOR_NAME=lab GIT_AUTHOR_EMAIL=lab@example.com GIT_COMMITTER_NAME=lab GIT_COMMITTER_EMAIL=lab@example.com GIT_AUTHOR_DATE="2026-01-01T00:00:00Z" GIT_COMMITTER_DATE="2026-01-01T00:00:00Z"
git init -q -b main; echo "status=AVAILABLE" > bike.txt; echo "대여 서버" > README; git add .; git commit -qm "처음"
echo "status=HELD" > bike.txt; git add .; git commit -qm "B17을 확보"
short() { sed -E 's/\b([0-9a-f]{7})[0-9a-f]{33}\b/\1/g'; }
echo "[1] 커밋은 스냅숏(tree)과 부모를 가리켜요";  git cat-file -p HEAD | short | grep -v "^author\|^committer"
echo "[2] 두 커밋의 스냅숏. README는 같은 내용이라 같은 번호예요"
echo "    처음"; git ls-tree HEAD~1 | short | sed 's/^/      /'; echo "    지금"; git ls-tree HEAD | short | sed 's/^/      /'
echo "[3] 내용이 같으면 번호도 같아요"; echo "      echo 대여 서버 | git hash-object: $(echo "대여 서버" | git hash-object --stdin | short)"
echo "[4] 브랜치는 커밋 번호가 적힌 이름표예요"; echo "      .git/refs/heads/main = $(cat .git/refs/heads/main | short)"
OLD=$(git rev-parse HEAD); git commit -q --amend -m "B17을 U1에게 확보"
echo "[5] 커밋 글을 고치면 새 커밋이 생겨요"; echo "      전 $(echo $OLD | short), 후 $(git rev-parse HEAD | short), 옛 커밋이 아직 있나? $(git cat-file -t $OLD)"
echo "[6] 지운 줄 알았던 커밋 찾기"; git reset -q --hard HEAD~1; git reflog --format='      %h %gs' | head -3
