"""계약 문서와 예시, 그리고 진짜로 나온 답을 서로 맞춰 봐요."""
import copy, json, pathlib, sys
import yaml
from jsonschema import Draft7Validator, Draft202012Validator, FormatChecker
from openapi_spec_validator import validate as openapi_ok

HERE = pathlib.Path(__file__).parent; SEEN = HERE.parent / ".runtime/contracts"
def load(p): return json.loads(pathlib.Path(p).read_text()) if str(p).endswith("json") else yaml.safe_load(pathlib.Path(p).read_text())
def pad(s, n): return s + " " * max(0, n - sum(2 if ord(c) > 0x1100 and not 0x2010 <= ord(c) <= 0x2bff else 1 for c in s))
bad = 0
def show(what, ok, want=True, note=""):
    global bad; bad += ok != want
    print("  " + pad(what, 48) + ("통과" if ok else "거절") + ("" if ok == want else "  ← 예상과 달라요") + ("  " + note if note else ""))

#region judge
def errors(schema, value):
    return [e.message for e in
            Draft202012Validator(schema, format_checker=FormatChecker()).iter_errors(value)]
#endregion

print("[계약 문서가 문법에 맞나]")
api = load(HERE / "openapi.v1.yaml"); openapi_ok(copy.deepcopy(api)); show("openapi.v1.yaml (OpenAPI 3.1.1)", True)
doc = load(HERE / "asyncapi.v1.yaml"); grammar = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else None
if grammar and grammar.exists(): show("asyncapi.v1.yaml (AsyncAPI 3.0.0)", not list(Draft7Validator(load(grammar)).iter_errors(doc)))
else: print("  asyncapi.v1.yaml                                건너뜀(문법 파일을 못 받음)")

v1, v2 = load(HERE / "schemas/rental-returned.v1.json"), load(HERE / "schemas/rental-returned.v2.json")
ex = lambda n: load(HERE / f"examples/{n}.json")
print("\n[예시가 약속대로 갈리나]")
for name, what, schema, want in [("v1-ok", "v1 정상", v1, True), ("v1-no-time", "v1, 반납 시각이 빠짐", v1, False), ("v1-too-fine", "v1, 마이크로초까지 적음", v1, False),
                                 ("v1-no-source", "v1, 원천이 빠짐", v1, False), ("v2-ok", "v2 정상", v2, True), ("v2-unknown-station", "v2, 대여소를 확인 못 함(null)", v2, True), ("v2-forgot-station", "v2, 대여소 칸을 빠뜨림", v2, False)]:
    show(what, not errors(schema, ex(name)), want)

print("\n[진짜로 나온 답이 문서와 같나]")
root = {"components": api["components"]}
for f, path, how in [("view-riding", "", "get"), ("return-ok", "/returns", "post"), ("return-again", "/returns", "post"), ("return-conflict", "/returns", "post"), ("return-unknown", "/returns", "post"), ("return-invalid", "/returns", "post"), ("view-handed", "", "get")]:
    got = load(SEEN / f"{f}.json"); ref = api["paths"]["/tenants/{tenant}/rentals/{rentalId}" + path][how]["responses"].get(str(got["status"]))
    if not ref: show(f"{f} {got['status']}", False, note="문서에 없는 상태"); continue
    content = api["components"]["responses"][ref["$ref"].split("/")[-1]]["content"]; kind = got["contentType"].split(";")[0]
    show(f"{f} {got['status']} {kind}", kind in content and not errors({**root, **content[kind]["schema"]}, got["body"]))
show("event.json", not errors(v1, load(SEEN / "event.json")))

print("\n[구조만 보는 검사가 못 보는 것]")
free = lambda s: {**s, "properties": {k: v for k, v in s["properties"].items() if k != "type"}}   # 종류 이름은 빼고 내용만 봐요
show("새 메시지(v2)를 옛 약속(v1)으로", not errors(free(v1), ex("v2-ok")), True, "칸 하나가 더 있음")
show("옛 메시지(v1)를 새 약속(v2)으로", not errors(free(v2), ex("v1-ok")), False, "대여소가 없음")
show("시각의 뜻이 바뀐 메시지를 v1으로", not errors(v1, ex("v1-meaning")), True, "90초 늦은 시각인데 통과")
print("\n예상과 다른 것: %d건" % bad); sys.exit(bad > 0)
