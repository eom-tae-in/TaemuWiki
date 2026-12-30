# 열쇠 대리인(ssh-agent)에 열쇠를 넣고 db에 접속해서, db에서 내 열쇠를 부탁할 수 있는지 봐요.  agent.sh [-A]
eval "$(ssh-agent)" >/dev/null; ssh-add -q /office/mina
ssh "$@" -F /office/config -J bastion db "ssh-add -l" 2>&1
ssh-agent -k >/dev/null
