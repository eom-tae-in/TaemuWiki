#!/bin/bash
# 새 "상태" Returned(반품)를 추가하면? → 처리하지 않은 함수가 전부 컴파일 오류로 나와요
J=${JAVA_HOME:+$JAVA_HOME/bin/}
cd "$(dirname "$0")/.." && rm -rf /tmp/evolve && mkdir -p /tmp/evolve
sed -e 's/permits Pending, Paid, Shipped, Cancelled {}/permits Pending, Paid, Shipped, Cancelled, Returned {}\n    record Returned(String trackingNo) implements OrderState {}/' \
    Orders.java > /tmp/evolve/Orders.java
${J}javac -d /tmp/evolve/out /tmp/evolve/Orders.java 2>&1 | grep -oE "Orders.java:[0-9]+: error: .*" | while IFS=: read -r f line rest; do
    method=$(head -n "$line" /tmp/evolve/Orders.java | grep -E "^\s+static " | tail -1 | sed -E 's/^\s+static [^ ]+ ([a-zA-Z]+)\(.*/\1/')
    echo "  고칠 곳 → ${method}()  (${line}행:${rest})"
done
