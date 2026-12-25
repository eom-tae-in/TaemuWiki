#!/usr/bin/env bash
# 자바 자체의 모듈(module-info.java)이 속 패키지를 컴파일 때 막는지 봐요. 기준 코드의 대여 규칙 파일을 임시 폴더로 가져와 써요.
cd "$(dirname "$0")/.." || exit 2
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT; mkdir -p "$w/rental/ride/rental/domain" "$w/rewards/ride/rewards"
cp lab09/src/main/java/ride/rental/RentalReturned.java "$w/rental/ride/rental/"; cp lab09/src/main/java/ride/rental/domain/Rental.java "$w/rental/ride/rental/domain/"
echo 'module rental { exports ride.rental; }' > "$w/rental/module-info.java"; echo 'module rewards { requires rental; }' > "$w/rewards/module-info.java"
try() { printf "package ride.rewards;\nimport $2;\nclass Use { }\n" > "$w/rewards/ride/rewards/Use.java"; printf '%s: ' "$1"; if javac -d "$w/out" --module-source-path "$w" --module rental,rewards 2> "$w/err"; then echo "컴파일됨"; else echo "컴파일 안 됨"; grep -E 'error:|does not export' "$w/err" | sed 's/.*error: /    /; s/^  */    /' | head -2; fi; }
try "공개한 패키지의 RentalReturned" ride.rental.RentalReturned
try "속 패키지의 public Rental" ride.rental.domain.Rental
sed -i 's/}/exports ride.rental.domain; }/' "$w/rental/module-info.java"; try "같은 패키지를 exports에 더하면" ride.rental.domain.Rental
