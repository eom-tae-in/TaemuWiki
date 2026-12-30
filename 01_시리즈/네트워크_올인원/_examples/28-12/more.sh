# 28-12에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-12/more.sh
BOX2812="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; DAY="${TMPDIR:-/tmp}/day2812"
day()   { python3 "$BOX2812/day.py" > "$DAY.log"; python3 "$BOX2812/find.py" "$DAY.log"; }                  # day              하루 기록을 만들고 네 규칙으로 훑어요
seal()  { python3 "$BOX2812/chain.py" seal < "$DAY.log" > "$DAY.sealed"; python3 "$BOX2812/chain.py" check "$DAY.sealed"; }     # seal    지문을 이어 붙여요
wipe()  { grep -v '"do": "email"' "$DAY.sealed" > "$DAY.wiped"; echo "지운 줄 $(( $(wc -l < "$DAY.sealed") - $(wc -l < "$DAY.wiped") ))개"; python3 "$BOX2812/chain.py" check "$DAY.wiped"; }   # wipe    한 줄을 지우고 확인해요
cut()   { rules 28-01/layers.nft; docker exec net28 sh /ex/28-12/keep.sh; ( on app python3 -B /ex/28-12/hold.py & sleep 2.6; docker exec net28 sh /ex/28-12/cut.sh "$1"; wait ); }                 # cut behind       behind, front
