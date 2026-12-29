#!/bin/bash
# "하루 5,000원까지만 받는 C 지역"을 두 버전에 더하면서 무엇이 바뀌는지 세요
D=$(cd "$(dirname "$0")" && pwd); T=$(mktemp -d); trap 'rm -rf $T' EXIT
run() { rm -rf $T/out; mkdir $T/out; if javac -d $T/out $T/$1/*.java $D/Checks.java 2> $T/err; then java -cp $T/out Checks C; else echo "    컴파일 오류: $(grep -m1 error $T/err | sed 's/.*error: //')"; fi; }
count() { local m=0 a=0; for f in $T/$1/*.java; do b=$(basename $f); if [ ! -f $D/$1/$b ]; then a=$((a+1)); elif ! cmp -s $f $D/$1/$b; then m=$((m+1)); fi; done
  echo "    고친 파일 $m개, 새 파일 $a개"; }

echo "[조건문이 흩어진 버전]"
cp -r $D/scattered $T/
echo "  1) 아무것도 안 고치고 C 지역을 열면"; run scattered
sed -i 's|        return minutes \* 100;|        if (region.equals("C")) return Math.min(5_000, minutes * 100);\n&|' $T/scattered/Fee.java
echo "  2) 요금만 고치고 안내문을 잊으면"; run scattered
sed -i 's|        return "1분에 100원이에요.";|        if (region.equals("C")) return "1분에 100원이고 하루에 5,000원까지만 받아요.";\n&|' $T/scattered/Notice.java
echo "  3) 다 고치면"; run scattered; count scattered

echo "[정책을 분리한 버전]"
cp -r $D/policy $T/
echo "  1) 아무것도 안 고치고 C 지역을 열면"
rm -rf $T/out; mkdir $T/out; javac -d $T/out $T/policy/*.java $D/Checks.java; java -cp $T/out Checks C 2>&1 | grep -m1 Exception | sed 's/^/    /'
grep -v "notice" $D/add_c/RegionC.java > $T/policy/RegionC.java
sed -i 's|"B", new RegionB());|"B", new RegionB(),\n            "C", new RegionC());|' $T/policy/Policies.java
echo "  2) 안내문을 잊으면"; run policy
cp $D/add_c/RegionC.java $T/policy/
echo "  3) 다 쓰면"; run policy; count policy

echo "[간접 호출] 요금 하나를 계산할 때 지나가는 메서드"
cat > $T/Trace.java <<'J'
public class Trace { static void show() { System.out.println("    " + StackWalker.getInstance().walk(s -> s.skip(1).map(f -> f.getClassName() + "." + f.getMethodName()).filter(n -> !n.contains("Go")).toList().reversed())); } }
J
echo 'public class Go { public static void main(String[] a) { Rental.fee("B", 12); } }' > $T/Go.java
for v in scattered policy; do rm -rf $T/w; cp -r $D/$v $T/w; cp $T/Trace.java $T/Go.java $T/w/
  sed -i -E 's/(static int of\(String region, int minutes\) \{|public int fee\(int minutes\) \{)/\1 Trace.show();/' $T/w/*.java
  rm -rf $T/out; javac -d $T/out $T/w/*.java && java -cp $T/out Go; done

echo "[거꾸로] 지역이 아니라 할 일(환불 계산)을 하나 더하면"
rm -rf $T/w; cp -r $D/policy $T/w; sed -i 's|String notice();|String notice();\n    int refund(int minutes);|' $T/w/RentalPolicy.java
rm -rf $T/out; javac -d $T/out $T/w/*.java 2>&1 | grep -oE "Region[A-Z] is not abstract.*refund" | sed 's/ and does not override abstract method/에 없는 메서드:/; s/ is not abstract//; s/^/    분리한 버전: /'
echo "    흩어진 버전: 새 파일 Refund.java 하나로 끝나요. 기존 지역별 코드는 안 건드려요"
