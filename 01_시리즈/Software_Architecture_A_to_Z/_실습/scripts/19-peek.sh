#!/usr/bin/env bash
# 지도 기능이 대여의 저장소를 바로 부르게 해 봐요. 폴더만 옮긴 판과 public을 지운 판을 견줘요. 임시 폴더에서만 고쳐요.
cd "$(dirname "$0")/.." || exit 2
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT; src=java/src/main/java/ch19
peek() { # 이름, 원본 폴더, 지도 폴더, 저장소 패키지, public으로 되돌릴까
  local d; d=$(mktemp -d -p "$w"); cp -r "$src/$2" "$d/src"
  [ "$5" = open ] && sed -i 's/^class RideRepository/public class RideRepository/; s/^    java.util.List<RideLine> lines/    public java.util.List<RideLine> lines/' "$d/src/rental/RideRepository.java"
  printf 'package ch19.%s;\npublic class Peek {\n    int bikes() { return new ch19.%s.RideRepository().lines().size(); }\n}\n' "$(echo "$2/$3" | tr / .)" "$4" > "$d/src/$3/Peek.java"
  if javac -d "$d/out" $(find "$d/src" -name '*.java') 2> "$w/err"; then echo "$1: 컴파일됨. 지도가 대여의 속을 읽어요"
  else echo "$1: 컴파일 안 됨"; grep 'error:' "$w/err" | sed 's/.*error: /    /; s/; /\n    /' | head -2; fi; }
peek "계층별" layer service layer.repository
peek "폴더만 기능별로" feature map feature.rental open
peek "public까지 지움" feature map feature.rental
