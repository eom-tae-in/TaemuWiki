from dataclasses import dataclass


@dataclass(frozen=True)
class Actor:
    name: str
    scopes: frozenset


members = {("u1","A"): "RIDER", ("u2","A"): "RIDER",
           ("m1","A"): "MANAGER", ("u3","B"): "RIDER"}
owners = {("A","R1"): "u1", ("A","R2"): "u2", ("B","R1"): "u3"}


def decide(actor, tenant, rental, action):
    if actor is None:
        return 401
    required = {"read": "rental.read", "request": "rental.return"}.get(action)
    if not required or required not in actor.scopes:
        return 403
    role = members.get((actor.name, tenant))
    owner = owners.get((tenant, rental))
    if owner is None or role is None:
        return 404
    if action == "read" and (role == "MANAGER" or (role == "RIDER" and actor.name == owner)):
        return 200
    if action == "request" and role == "RIDER" and actor.name == owner:
        return 204
    return 404


reader = Actor("u1", frozenset(["rental.read"]))
both = Actor("u1", frozenset(["rental.read","rental.return"]))
manager = Actor("m1", both.scopes)
cases = [
    ("not signed in", None, "A", "R1", "read", 401),
    ("own rental", reader, "A", "R1", "read", 200),
    ("no write scope", reader, "A", "R1", "request", 403),
    ("same region, other rider", both, "A", "R2", "read", 404),
    ("other region, same id", both, "B", "R1", "read", 404),
    ("local manager reads", manager, "A", "R2", "read", 200),
    ("manager requests return", manager, "A", "R2", "request", 404),
    ("owner requests return", both, "A", "R1", "request", 204),
]
for label, actor, tenant, rental, action, expected in cases:
    result = decide(actor, tenant, rental, action)
    if result != expected:
        raise AssertionError(label)
    print(label, result)
del members[("u1","A")]
after = decide(both, "A", "R1", "read")
if after != 404:
    raise AssertionError("membership removal")
print("membership removed", after)
