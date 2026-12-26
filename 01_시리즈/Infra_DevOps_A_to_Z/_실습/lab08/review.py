from pathlib import Path
from copy import deepcopy
import hashlib, os, shutil, subprocess as sp, tempfile
import yaml

source = Path(__file__).resolve().parent / "deploy"

def inspect(items):
    def one(kind):
        rows = [r for r in items if r["kind"] == kind]
        if len(rows) != 1:
            raise ValueError("resource count")
        return rows[0]
    dep, svc, cm = one("Deployment"), one("Service"), one("ConfigMap")
    spec = dep["spec"]
    pod = spec["template"]
    c = pod["spec"]["containers"][0]
    labels = pod["metadata"]["labels"]
    if {r["metadata"].get("namespace") for r in items} != {"infra08-lab"}:
        raise ValueError("namespace")
    for selector in (svc["spec"]["selector"], spec["selector"]["matchLabels"]):
        if not selector or not selector.items() <= labels.items():
            raise ValueError("selector")
    target = svc["spec"]["ports"][0]["targetPort"]
    if not any(p["name"] == target and p["containerPort"] == 8080 for p in c["ports"]):
        raise ValueError("target port")
    if c["envFrom"][0]["configMapRef"]["name"] != cm["metadata"]["name"]:
        raise ValueError("config reference")
    if cm["data"]["MAP_ENABLED"] != "true":
        raise ValueError("map disabled")
    autoscalers = [r for r in items if r["kind"] == "HorizontalPodAutoscaler"]
    if autoscalers:
        h = one("HorizontalPodAutoscaler")["spec"]
        if "replicas" in spec or h["scaleTargetRef"]["name"] != dep["metadata"]["name"]:
            raise ValueError("replica ownership")
    return cm["metadata"]["name"]

def expect_rejection(items,reason):
    try:
        inspect(items)
    except ValueError as e:
        assert str(e) == reason
        print("blocked",reason)
        return
    raise AssertionError(reason)

with tempfile.TemporaryDirectory(prefix="git08-") as work:
    repo = Path(work)
    shutil.copytree(source,repo/"deploy")
    env = {k:v for k,v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_GLOBAL=os.devnull,GIT_CONFIG_NOSYSTEM="1")
    def cmd(*args):
        return sp.check_output(args,cwd=repo,env=env,text=True)
    def git(*args):
        return cmd("git","-c","user.name=InfraLab","-c","user.email=lab@example.invalid",
                   "-c","core.hooksPath="+os.devnull,*args)
    def build(name):
        text = cmd("kubectl","kustomize","deploy/overlays/"+name)
        return hashlib.sha256(text.encode()).hexdigest(),list(yaml.safe_load_all(text))
    git("init","-q","-b","main")
    git("add","deploy")
    git("commit","-qm","r1")
    first,ok = build("lab")
    normal = inspect(ok)
    inspect(build("scale")[1])
    print("lab and scale pass")
    wrong = deepcopy(ok)
    svc = next(x for x in wrong if x["kind"]=="Service")
    svc["spec"]["selector"]["app.kubernetes.io/name"]="other"
    expect_rejection(wrong,"selector")
    file = repo/"deploy/overlays/lab/kustomization.yaml"
    file.write_text(file.read_text().replace("RELEASE_ID=r1","RELEASE_ID=r2")
                   .replace("MAP_ENABLED=true","MAP_ENABLED=false"))
    git("commit","-qam","r2 bad setting")
    second,bad = build("lab")
    new_name = next(x for x in bad if x["kind"]=="ConfigMap")["metadata"]["name"]
    assert first != second and normal != new_name
    expect_rejection(bad,"map disabled")
    git("revert","--no-edit","HEAD")
    final,restored = build("lab")
    assert inspect(restored) == normal and final == first
    assert git("rev-list","--count","HEAD").strip() == "3"
    print("commits=3 render_restored=true")
