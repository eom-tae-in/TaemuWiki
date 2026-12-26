# 53장: 비밀을 지웠다고 생각한 자리에 아직 남아 있나. 가짜 값 하나를 여섯 길로 건네고 되찾아 봐요
. "$(dirname "$0")/../common.sh"; S=lab-only-9f2c; cd "$TMP"; found() { grep -q "$S" && echo "보임" || echo "안 보임"; }
row() { printf '%s\t%s\t%s\n' "$1" "$2" "$3"; }
mkdir img && cd img
cat > Dockerfile <<'EOF'
#region arg
FROM busybox:1.37
ARG TOKEN
RUN echo "$TOKEN" | sha256sum > /used       # 빌드에만 쓰고 파일로는 안 남겼어요
#endregion arg
EOF
cat > Safe <<'EOF'
#region mount
FROM busybox:1.37
RUN --mount=type=secret,id=token sha256sum /run/secrets/token > /used
#endregion mount
EOF
docker build -q --build-arg TOKEN=$S -t lab/leak:arg-$$ . > /dev/null; printf %s "$S" > ../t; docker build -q --secret id=token,src=../t -t lab/leak:mount-$$ -f Safe . > /dev/null; undo "docker rmi -f lab/leak:arg-$$ lab/leak:mount-$$"
docker run -d --name leak-$$ -e DB_PASSWORD=$S busybox:1.37 sleep 60 > /dev/null; undo "docker rm -fv leak-$$"; docker run -d --name leakf-$$ -v "$TMP/t:/run/secrets/db:ro" busybox:1.37 sleep 60 > /dev/null; undo "docker rm -fv leakf-$$"
cd .. && lgit init -q repo && cd repo && echo "password: $S" > db.yaml && lgit add . && lgit commit -qm "설정" && lgit rm -q db.yaml && lgit commit -qm "비밀번호 지움"; cd ..
mkdir tf && cd tf && tf_env "$PWD/.tf" && cat > main.tf <<'EOF'
#region state
variable "password" {
  type      = string
  sensitive = true            # 화면에만 가려요
}
resource "terraform_data" "db" { input = var.password }
#endregion state
EOF
tfq init > /dev/null; TF_VAR_password=$S tfq apply -auto-approve > out
{ printf '건넨 길\t되찾아 본 곳\t값이\n'
  row "빌드 인자 (ARG)" "docker history" "$(docker history --no-trunc lab/leak:arg-$$ | found)"; row "빌드 비밀 (--mount=type=secret)" "docker history" "$(docker history --no-trunc lab/leak:mount-$$ | found)"
  row "환경 변수" "docker inspect" "$(docker inspect leak-$$ | found)"; row "환경 변수" "그 안에서 켠 다른 프로그램" "$(docker exec leak-$$ sh -c 'sh -c env' | found)"
  row "파일로 붙임" "docker inspect" "$(docker inspect leakf-$$ | found)"; row "git에서 지움" "git log -p" "$(lgit -C "$TMP/repo" log -p | found)"
  row "Terraform, sensitive" "apply가 화면에 쓴 것" "$(found < out)"; row "Terraform, sensitive" "상태 파일" "$(found < terraform.tfstate)"; } | table
