#!/bin/sh
# 두 사람을 동시에 실행해요. 07-02 폴더에서: sh ../07-06/run.sh
docker compose exec -T peer-pc java /java/Peer.java pc &
docker compose exec -T peer-friend java /java/Peer.java friend
wait
