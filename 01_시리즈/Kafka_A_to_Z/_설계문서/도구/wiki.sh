#!/usr/bin/env bash
# 클라우드 원고를 위키 복제본에 옮기고 기능 단위로 커밋해요. main에는 올리지 않아요.
#   복제본: git clone https://github.com/eom-tae-in/taemuwiki /home/user/taemuwiki
set -euo pipefail; export LC_ALL=C.UTF-8
W=${W:-/home/user/taemuwiki}; S=${S:-/home/user/kf/Kafka_A_to_Z}; D="01_시리즈/Kafka_A_to_Z"; N="Kafka A to Z"
cd "$W"; git config core.quotePath false
git fetch -q origin main; git checkout -q -B kafka-a-to-z origin/main
rm -rf "$D"; mkdir -p "$D"
tar -C "$S" --exclude build --exclude .gradle --exclude __pycache__ --exclude '*.class' --exclude .kotlin --exclude .runtime -cf - . | tar -C "$D" -xf -
c() { local m=$1; shift; git add -- "$@"; git diff --cached --quiet && { echo "빈 커밋: $m"; return; }
  GIT_AUTHOR_NAME=eom-tae-in GIT_AUTHOR_EMAIL=101633465+eom-tae-in@users.noreply.github.com GIT_COMMITTER_NAME=eom-tae-in GIT_COMMITTER_EMAIL=101633465+eom-tae-in@users.noreply.github.com \
  git commit -q -m "docs: [$m"; echo "$(git show --stat --format=%s HEAD | sed -n '1p;$p' | paste -sd'|')"; }
cd "$W/$D"
c "$N] 집필 지시서와 작성 규칙, 도구 추가" _설계문서
c "$N] 통합 프로젝트 코드 추가" _실습/capstone
mapfile -t G < <(find _실습 -mindepth 1 -maxdepth 1 ! -name capstone ! -name 기록); c "$N] 부별 실습 코드 추가" "${G[@]}"
c "$N] 실습 실행 기록 추가" _실습/기록
declare -A T=([1]="한 번 반납한 사건을 따라가다 (00~03장)" [2]="저장된 로그를 직접 읽다 (04~07장)" [3]="보내는 쪽의 성공 조건 (08~11장)" [4]="누구에게 어떤 순서로 보일까 (12~15장)" [5]="읽은 위치와 끝낸 위치 (16~19장)" [6]="한 번 처리했다는 말의 범위 (20~23장)" [7]="DB와 Kafka 사이의 빈틈 (24~27장)" [8]="Java와 Spring에서 동작을 확인하다 (28~31장)" [9]="실패한 레코드를 다루다 (32~35장)" [10]="사건에서 상태와 통계를 만들다 (36~39장)" [11]="브로커와 컨트롤러가 고장 났을 때 (40~43장)" [12]="지연과 비용과 접근 권한과 복구 (44~47장)" [13]="돌멩이 서비스 통합 프로젝트 (48~51장)")
for p in $(seq 1 13); do a=$(((p-1)*4)); f=(KF-"${p}"부_*.md)
  g=(); for i in 0 1 2 3; do n=$(printf %02d $((a+i))); while IFS= read -r x; do g+=("$x"); done < <(find assets -name "kf-$n-*"); done
  c "$N] ${p}부 ${T[$p]} 작성" "${f[@]}" "${g[@]}"; done
c "$N] 연습문제 52개와 해설 작성" KF_연습문제.md KF_연습문제_해설.md
c "$N] 면접 질문 52개 작성" KF_면접_질문.md
c "$N] 버전별 설정표와 용어 사전 작성" KF_버전별_설정표.md KF_용어_사전.md
c "$N] 장애 대응서와 설계 결정문 작성" KF_장애_대응서.md KF_설계_결정문.md
c "$N] 검증 기록과 참고자료 작성" KF_검증_기록과_참고자료.md
c "$N] 학습 로드맵과 실습 안내 작성" KF_학습_로드맵.md KF_실습_안내.md
c "$N] 올인원 합본 작성" Kafka_All_in_One.md
cd "$W"; python3 -I "$S/_설계문서/도구/wiki_reg.py"
c "위키 안내] Kafka A to Z를 시리즈 목록에 등록" README.md 00_TaemuWiki_홈.md CLAUDE.md 99_가이드
git status --short | head; git log --format='%an %cn %s' origin/main..HEAD | tac
