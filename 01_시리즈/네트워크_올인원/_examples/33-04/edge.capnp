# workerd에게 주는 설정. 어떤 코드를 어느 문에 걸고, 코드가 무엇을 부를 수 있는지 적어요
using Workerd = import "/workerd/workerd.capnp";
const config :Workerd.Config = (
  services = [
    (name = "edge", worker = (
      modules = [(name = "worker.js", esModule = embed "worker.js")],
      compatibilityDate = "2026-12-01",
      bindings = [                                           # 코드의 env에 들어가는 것
        (name = "ORIGIN", service = "origin"),
        (name = "PUBLIC_KEY", fromEnvironment = "PUBLIC_KEY"),
        (name = "TTL", fromEnvironment = "TTL"),
      ])),
    (name = "origin", external = (address = "198.51.100.20:80", http = ())),
  ],
  sockets = [(name = "http", address = "0.0.0.0:80", http = (), service = "edge")],
);
