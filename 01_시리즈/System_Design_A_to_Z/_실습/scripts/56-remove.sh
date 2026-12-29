# V1에서 부품을 하나씩 빼고 같은 시험을 돌려요. 무엇이 빨개지나요? 먼저 ./box up pg. 3분쯤 걸려요
. ./capstone.sh; W=$PWD/.runtime/remove; rm -rf "$W"; mkdir -p "$W"
cat > "$W/cut.py" <<'P'
import pathlib, sys
S = "src/main/java/modutta/"; SQL = "src/main/resources/db/migration/V1__core.sql"
# #region parts
PARTS = {    # 이름: [(파일, 있던 글, 바꾼 글)]
  "요청 키 확인": [(S + "rental/RentalService.java", "if (first == 0) return replay(who, key, bikeId);", "")],
  "확보할 때의 조건": [(S + "rental/RentalService.java", " AND held_by IS NULL AND in_service", "")],
  "유효 대여 유일 인덱스": [(SQL, "CREATE UNIQUE INDEX one_live_ride", "CREATE INDEX one_live_ride")],
  "조건과 인덱스 둘 다": [(S + "rental/RentalService.java", " AND held_by IS NULL AND in_service", ""),
                    (SQL, "CREATE UNIQUE INDEX one_live_ride", "CREATE INDEX one_live_ride")],
  "모름 상태": [(S + "device/CommandSender.java", "? RideState.UNKNOWN :", "? RideState.CANCELLED :")],
  "장치의 확인": [(S + "device/CommandSender.java", "AND status = 'PENDING'\").param(c.id()).update();",
               "AND status = 'PENDING'\").param(c.id()).update(); rides.move(c.rideId(), RideState.ACTIVE);")],
  "명령의 임대 기한": [(S + "device/CommandSender.java", "(lease_until IS NULL OR lease_until < now())", "lease_until IS NULL")],
  "지급 고유 키": [(SQL, "  PRIMARY KEY (tenant_id, reason, ride_id)\n", "  CHECK (points > 0)\n")],
  "지역 조건": [(S + "rental/RentalService.java", "WHERE id = ? AND tenant_id = ? AND (user_id", "WHERE id = ? AND ? <> '' AND (user_id")],
}
# #endregion
root = pathlib.Path(sys.argv[2])
for name, old, new in PARTS[sys.argv[1]] if sys.argv[1] in PARTS else sys.exit("모르는 부품"):
    p = root / name; s = p.read_text(); assert s.count(old) == 1, (name, old, s.count(old)); p.write_text(s.replace(old, new))
P
one() { # one 번호 부품. 복사본에서 그 부품만 빼고 시험해요. 원래 코드는 그대로예요
  local d=$W/$1; mkdir -p "$d/capstone" "$d/sql"; cp -r "$CAP"/{gradle,gradlew,*.kts,gradle.properties,src} "$d/capstone/"; cp sql/56-check.sql "$d/sql/"
  [ "$2" = "그대로" ] || python3 "$W/cut.py" "$2" "$d/capstone" || return
  docker exec "$PG_BOX" psql -q -U postgres -c "CREATE DATABASE rm$1"
  (cd "$d/capstone" && PG_URL="${PG_URL/\/postgres?/\/rm$1?}" ./gradlew -q test --tests modutta.RulesTest > "$d/log.txt" 2>&1)
  python3 "$W/read.py" "$2" "$d/capstone/build/test-results/test/TEST-modutta.RulesTest.xml" > "$d/said.txt"
}
cat > "$W/read.py" <<'P'
import re, sys, unicodedata as u, xml.etree.ElementTree as X
wide = lambda s: sum(2 if u.east_asian_width(c) in "WF" else 1 for c in s)
red, off = set(), set()
for c in X.parse(sys.argv[2]).getroot().findall("testcase"):
    f = c.find("failure"); f = c.find("error") if f is None else f
    if f is None: continue
    off |= set(re.findall(r'"(I\d)  [^"]*<- 어긋남"', f.text))                              # 시험 뒤의 대사가 찾은 규칙
    if not re.match(r'\S+\s+Expecting all elements of:\s+\["I1 ', f.text): red.add(c.get("name")[:2])  # 시험의 본문이 실패
cell = lambda s, n: s + " " * (n - wide(s))
print("  " + cell(sys.argv[1], 24) + cell(" ".join(sorted(red)) or "없음", 20) + (" ".join(sorted(off)) or "없음"))
P
echo "  뺀 부품                 빨개진 시험         대사에서 어긋난 규칙"
i=0; for p in "그대로" "요청 키 확인" "확보할 때의 조건" "유효 대여 유일 인덱스" "조건과 인덱스 둘 다" "모름 상태" "장치의 확인" "명령의 임대 기한" "지급 고유 키" "지역 조건"; do
  i=$((i+1)); one $i "$p" & [ $((i % 3)) -ne 0 ] || wait; done; wait
for n in $(seq $i); do cat "$W/$n/said.txt"; done
