#!/usr/bin/env bash
# 대여의 속에 있는 칸 이름 returnedAt을 closedAt으로 바꾸고, 다른 모듈의 파일이 몇 개 깨지는지 봐요. 임시 복사본에서만 고쳐요.
cd "$(dirname "$0")/.." || exit 2
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT; src=java/src/main/java/ch20
rename() { # 이름, 폴더
  cp -r "$src/$2" "$w/$2"; sed -i 's/Instant returnedAt/Instant closedAt/' "$w/$2/rental/RentalRow.java"
  local touched; touched=$(grep -lE 'returnedAt\(\)' "$w/$2"/rental/*.java | wc -l); sed -i 's/\.returnedAt()/.closedAt()/' "$w/$2"/rental/*.java
  javac -d "$w/out-$2" "$w/$2"/*/*.java 2> "$w/err"
  local broken; broken=$(grep 'error:' "$w/err" | sed "s|$w/$2/||; s|:.*||" | sort -u)
  echo "$1"; echo "  대여 안에서 고친 파일: $((1 + touched))개"; echo "  다른 모듈에서 깨진 파일: $(grep -c . <<< "$broken")개"; [ -z "$broken" ] || echo "    $(sed 's|.*/||' <<< "$broken" | paste -sd' ')"; }
rename "[문 없이 표의 클래스를 바로 씀]" open
rename "[문은 있지만 속의 모양을 돌려줌]" leaky
rename "[문의 모양을 따로 둠]" door
