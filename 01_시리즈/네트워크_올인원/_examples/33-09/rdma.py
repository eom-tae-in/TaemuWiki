"""상대의 프로그램을 깨우지 않고 상대의 메모리에 바로 써요. 진짜 장비 대신 커널의 rdma_rxe를 써요.
python3 rdma.py wait 장치 10.8.0.2          메모리를 열어 두고 가만히 있어요(받는 코드가 없어요)
python3 rdma.py write 장치 10.8.0.2 글 [틀린열쇠]      그 메모리에 써요.   글 대신 size=1000000이면 그만큼 써요"""
import json, socket, sys, time
from pyverbs.addr import AHAttr, GlobalRoute
from pyverbs.cq import CQ
from pyverbs.device import Context
from pyverbs.mr import MR
from pyverbs.pd import PD
from pyverbs.qp import QP, QPAttr, QPCap, QPInitAttr
from pyverbs.wr import SGE, SendWR
import pyverbs.enums as e
way, dev, host = sys.argv[1:4]; SIZE = 1_000_000
c = Context(name=dev); pd = PD(c); cq = CQ(c, 16)
mr = MR(pd, SIZE, e.IBV_ACCESS_LOCAL_WRITE | (e.IBV_ACCESS_REMOTE_WRITE if way == "wait" else 0))
gid = next(i for i in range(8) if str(c.query_gid(1, i)).startswith("0000:0000:0000:0000:0000:ffff"))          # IPv4로 만든 이름을 골라요
qp = QP(pd, QPInitAttr(qp_type=e.IBV_QPT_RC, scq=cq, rcq=cq, cap=QPCap(16, 16, 1, 1)), QPAttr())
me = {"qpn": qp.qp_num, "gid": str(c.query_gid(1, gid)), "addr": mr.buf, "rkey": mr.rkey}
def meet(sock):                                                                            # 처음 한 번만 TCP로 서로의 이름, 메모리 주소, 열쇠를 바꿔요
    f = sock.makefile("rw"); f.write(json.dumps(me) + "\n"); f.flush(); you = json.loads(f.readline())
    a = QPAttr(port_num=1); a.dest_qp_num = you["qpn"]; a.path_mtu = e.IBV_MTU_1024; a.min_rnr_timer = 12; a.max_rd_atomic = a.max_dest_rd_atomic = 1
    a.timeout = 14; a.retry_cnt = a.rnr_retry = 7; a.qp_access_flags = e.IBV_ACCESS_REMOTE_WRITE
    from pyverbs.addr import GID
    a.ah_attr = AHAttr(port_num=1, is_global=1, gr=GlobalRoute(dgid=GID(you["gid"]), sgid_index=gid, hop_limit=4)); qp.to_rts(a); qp.modify(a, e.IBV_QP_ACCESS_FLAGS); f.write("ok\n"); f.flush(); f.readline(); return you
if way == "wait":
    print("열쇠:", hex(mr.rkey), "주소:", hex(mr.buf), flush=True); s = socket.create_server((host, 7471)).accept()[0]; meet(s); before = mr.read(40, 0)
    print("처음:", before.rstrip(b"\0").decode() or "비어 있음", flush=True); t = time.time()
    while mr.read(40, 0) == before and time.time() - t < 6: time.sleep(0.2)               # 받기 함수가 없어요. 내 메모리를 볼 뿐이에요
    print("지금:", mr.read(60, 0).rstrip(b"\0").decode() or "그대로 비어 있음", flush=True); s.recv(1)
else:
    s = socket.create_connection((host, 7471)); you = meet(s); word = sys.argv[4]; n = int(word[5:]) if word.startswith("size=") else len(word.encode())
    mr.write(b"x" * n if word.startswith("size=") else word.encode(), n)
    w = SendWR(opcode=e.IBV_WR_RDMA_WRITE, num_sge=1, sg=[SGE(mr.buf, n, mr.lkey)], send_flags=e.IBV_SEND_SIGNALED); w.set_wr_rdma(you["rkey"] ^ (len(sys.argv) > 5), you["addr"])          # 뒤에 아무 글이나 붙이면 열쇠를 한 비트 틀리게 내요
    t = time.perf_counter(); qp.post_send(w); got = 0
    while not got: got, wcs = cq.poll()
    print("보내기 결과:", "다 썼어요" if wcs[0].status == e.IBV_WC_SUCCESS else f"실패 {wcs[0].status}", f"{(time.perf_counter() - t) * 1000:.0f}ms", flush=True); time.sleep(1); s.sendall(b"!")
