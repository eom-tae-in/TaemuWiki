#: cd $RUN; short() { sed -E 's/127\.0\.0\.1:[0-9]+/(주소)/g'; }
# 컨트롤러만 하는 101번
grep -E '^(process|node|contr|listeners|adv)' node101/node.properties \
  | short
# 브로커만 하는 1번
grep -E '^(process|node|contr|listeners|adv)' node1/node.properties \
  | short
# 컨트롤러에게 물으면
kafka-metadata-quorum.sh --bootstrap-server $BS describe --replication \
  | awk '{ printf "%-8s %s\n", $1, $NF }'
