"""JSON Schema 2020-12의 일부만 검사해요.

지원: type, enum, required, properties, additionalProperties(false), minimum, maximum.
실제 서비스에서는 검증된 라이브러리(예: Python jsonschema)를 쓰세요.
"""

_TYPES = {"object": dict, "array": list, "string": str, "boolean": bool, "null": type(None)}


def _is(value, name):
    if name == "integer":  # Python에서 True는 int이기도 해서 따로 걸러요
        return type(value) is int
    if name == "number":
        return type(value) in (int, float)
    return isinstance(value, _TYPES[name])


def problems(value, schema, path="$"):
    """어긋난 점을 문자열 목록으로 돌려줘요. 비어 있으면 통과예요."""
    out = []
    kinds = schema.get("type")
    if kinds:
        kinds = [kinds] if isinstance(kinds, str) else kinds
        if not any(_is(value, k) for k in kinds):
            return [f"{path}: {'/'.join(kinds)} 타입이어야 해요"]
    if "enum" in schema and value not in schema["enum"]:
        out.append(f"{path}: 허용된 값이 아니에요")
    if type(value) in (int, float):
        if "minimum" in schema and value < schema["minimum"]:
            out.append(f"{path}: {schema['minimum']} 이상이어야 해요")
        if "maximum" in schema and value > schema["maximum"]:
            out.append(f"{path}: {schema['maximum']} 이하여야 해요")
    if isinstance(value, dict):
        props = schema.get("properties", {})
        for name in schema.get("required", []):
            if name not in value:
                out.append(f"{path}.{name}: 필수 값이 없어요")
        for name, item in value.items():
            if name in props:
                out += problems(item, props[name], f"{path}.{name}")
            elif schema.get("additionalProperties") is False:
                out.append(f"{path}.{name}: 정의되지 않은 값이에요")
    return out
