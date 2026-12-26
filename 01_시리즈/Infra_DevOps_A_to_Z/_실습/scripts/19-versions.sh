# 19장: 지운 사진을 되살릴 수 있나. 가짜 S3에서 버전 관리를 끈 통과 켠 통을 견줘요
. "$(dirname "$0")/../common.sh"; fake_aws if-19v-$$; docker pull -q amazon/aws-cli:2.31.0 > /dev/null
cat > "$TMP/run.sh" <<'S'
s() { aws s3api "$@" 2>&1; }; O=photos-off; N=photos-on; K="--key b17.txt"
for b in $O $N; do s create-bucket --bucket $b --create-bucket-configuration LocationConstraint=ap-northeast-2 > /dev/null; done
#region ways
s put-bucket-versioning --bucket $N --versioning-configuration Status=Enabled
for b in $O $N; do
  echo "처음 사진" > /tmp/f;          s put-object --bucket $b $K --body /tmp/f
  echo "잘못 덮어쓴 사진" > /tmp/f;   s put-object --bucket $b $K --body /tmp/f
  s delete-object --bucket $b $K
done > /dev/null
#endregion ways
get() { b=$1; shift; aws s3api get-object --bucket $b $K "$@" /tmp/o > /dev/null 2> /tmp/e && cat /tmp/o || grep -oE '\([A-Za-z]+\)' /tmp/e; }
cnt() { s list-object-versions --bucket $1 --query 'length(Versions || `[]`)'; }
printf '한 일\t버전 관리 끔\t버전 관리 켬\n'
printf '덮어쓰고 지운 뒤 그냥 읽기\t%s\t%s\n' "$(get $O)" "$(get $N)"
printf '남아 있는 옛 버전\t%s개\t%s개\n' "$(cnt $O)" "$(cnt $N)"
printf '첫 버전을 골라 읽기\t없음\t%s\n' "$(get $N --version-id "$(s list-object-versions --bucket $N --query 'Versions[-1].VersionId' --output text)")"
S
chmod 755 "$TMP"; docker run --rm --network host --entrypoint bash -e AWS_ENDPOINT_URL -e AWS_ACCESS_KEY_ID -e AWS_SECRET_ACCESS_KEY -e AWS_REGION -e LC_ALL=C.UTF-8 -v "$TMP/run.sh:/run.sh:ro" amazon/aws-cli:2.31.0 /run.sh | table
