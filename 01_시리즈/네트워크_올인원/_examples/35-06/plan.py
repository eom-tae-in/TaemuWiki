#!/usr/bin/env python3
"""설계도(JSON) 하나를 읽고 자주 하는 실수를 찾아요. 클라우드에 접속하지 않고, 파일만 읽어요.
쓰는 법: python3 plan.py 설계도.json [--숨김]    --숨김을 붙이면 몇 군데인지만 알려 줘요."""
import json
import sys


def zones(plan, kind): return {s["az"] for s in plan["subnets"].values() if s["kind"] == kind}


def exits(plan):
    """길"""
    for name, s in plan["subnets"].items():
        via = s.get("default", "")
        if s["kind"] == "public" and via != "igw": yield f"{name}: 이름은 공개인데 인터넷 게이트웨이로 가는 길이 없어요", "27-02"
        if s["kind"] == "data" and via: yield f"{name}: 데이터 서브넷에 바깥으로 가는 길({via})이 있어요", "27-02"
        if s["kind"] == "app" and via == "igw": yield f"{name}: 앱 서브넷이 인터넷에 바로 닿아요", "27-03"
        if via.startswith("nat"):
            home = plan["subnets"][plan["nats"][via]]
            if home["kind"] != "public": yield f"{via}: 공개 서브넷에 있지 않아서 스스로도 못 나가요", "27-04"
            if home["az"] != s["az"]: yield f"{name}: 다른 AZ의 {via}로 나가요. 그 AZ가 멈추면 같이 멈춰요", "27-16"


def doors(plan):
    """문"""
    for name, g in plan["groups"].items():
        for port, who in g["in"].items():
            if who == "0.0.0.0/0" and g["for"] != "lb": yield f"{name}: {port}번이 온 세상에 열려 있어요", "27-06"
            if g["for"] == "db" and "/" in who and who != "0.0.0.0/0": yield f"{name}: 앱의 그룹 대신 대역({who})을 적었어요. 아무나 닿아요", "27-06"
    for name, acl in plan.get("acls", {}).items():
        if acl["in"] and not any(lo <= 1024 and hi >= 65535 for lo, hi in acl["out"]): yield f"{name}: 답이 나갈 임시 포트(1024부터 65535)가 다 안 열렸어요", "27-06"


def spread(plan):
    """자리와 비용"""
    for kind in ("public", "app", "data"):
        if len(zones(plan, kind)) < 2: yield f"{kind} 서브넷이 AZ 하나에만 있어요", "27-16"
    if plan.get("s3_gb_per_day", 0) >= 10 and "s3" not in plan.get("endpoints", []):
        yield f"S3와 하루 {plan['s3_gb_per_day']}GB인데 엔드포인트가 없어요. NAT의 요금을 내요", "27-08"


def cluster(plan):
    """쿠버네티스와 이음새"""
    k = plan["k8s"]
    need, room = k["max_pods"] * k["pool"], plan["db"]["max_connections"] - plan["db"].get("reserved", 0)
    if need > room: yield f"Pod이 {k['max_pods']}개로 늘면 DB 연결이 {need}개 필요한데 {room}개뿐이에요", "26-12"
    if not k.get("readiness"): yield "readiness가 없어요. 준비 안 된 Pod에도 요청이 가요", "26-11"
    if k["pre_stop"] < 5: yield f"끄기 전에 {k['pre_stop']}초를 기다려요. 명단에서 빠지기 전에 꺼져요", "26-11"
    if k["app_idle"] <= plan["lb"]["idle"]: yield f"앱의 연결 유지({k['app_idle']}초)가 문({plan['lb']['idle']}초)보다 안 길어요. 가끔 502가 나요", "30-32"
    if plan["lb"]["kind"] == "nlb" and k.get("route_by_path"): yield "경로로 나누려는데 NLB예요. NLB는 HTTP를 못 읽어요", "20-11"


def main():
    if len(sys.argv) < 2: return print(__doc__)
    plan = json.load(open(sys.argv[1], encoding="utf-8"))
    found = [(c.__doc__, *x) for c in (exits, doors, spread, cluster) for x in c(plan)]
    print(f"{plan['name']}: 고칠 곳 {len(found)}군데")
    if "--숨김" in sys.argv: return
    last = ""
    for title, what, where in found:
        if title != last: print(f"\n[{title}]"); last = title
        print(f"  {what}  ({where})")


if __name__ == "__main__": main()
