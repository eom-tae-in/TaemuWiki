---
tags: [java, spring, security]
---
# 기준 코드 19개 ^base-top

[[AS_학습_로드맵|학습 로드맵]] · 돌리는 법: [[AS_실습_안내|실습 안내]] · 돌린 결과: [[AS_검증_기록과_참고자료#^vf-lab10|검증 기록]]

**이 책이 처음부터 끝까지 기대는 작은 앱이에요. 보안 문은 셋(인가 서버, 대여 API, 포털), 표는 셋, 시험은 서른이에요.**

![[as-a9_시험_넷이_지나는_곳.svg]]

- 파일은 `_실습/lab10/`에 **지시서에 적힌 그대로** 있어요. 이 노트의 코드도 그 파일을 그대로 실은 거예요.
- 배우려고 셋을 **한 앱에** 넣었어요. 진짜로 나눈 것은 통합 프로젝트([[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-68|68장]])예요.
- 처음 읽는다면 아래의 **읽는 차례**대로 여섯 개만 보세요.

## 읽는 차례 ^base-order

| 차례 | 파일 | 볼 것 |
|---:|---|---|
| 1 | `quick.py` | 규칙만 있는 아홉 줄. 토큰도 HTTP도 없어요 |
| 2 | `Rentals.java` | 같은 규칙이 SQL **한 문장**에 들어간 모습. 범위는 위의 `@PreAuthorize`에 있어요 |
| 3 | `WebConfig.java` | 대여 API의 문과 포털의 문이 어떻게 다른가. 한쪽은 CSRF를 끄고 한쪽은 켜 둬요 |
| 4 | `Signing.java` | 토큰을 받을 때 무엇을 확인하나. 종류, 발급자, 대상, 앱 |
| 5 | `IssuerConfig.java` | 앱을 등록할 때 정하는 것. 비밀값 없음, PKCE, 돌아올 주소 |
| 6 | `CodeFlowTest.java` | 위의 것이 모두 이어지는 다섯 가지 |

> [!warning] 그대로 운영에 가져가지 마세요
> - 서명 키가 켤 때마다 새로 생겨요. 다시 켜면 모두 로그아웃돼요([[AS-10부_토큰_형식과_검증_정책#^as-38|38장]]).
> - 등록한 앱과 로그인이 메모리에 있어요([[AS-11부_Spring_인가_서버와_자원_서버#^as-40|40장]]).
> - 받는 쪽이 공개키를 네트워크로 받지 않고 같은 메모리에서 꺼내요. 키를 바꾸는 시험은 여기서 못 해요.
> - 비밀번호를 여러 번 틀려도 막지 않아요([[AS-4부_비밀번호_다중_인증_계정_복구#^as-13|13장]]).

## 열아홉 개의 할 일 ^base-files

**파이썬 모형.** 설치할 것이 없고, 규칙 하나만 떼어 봐요.

| 파일 | 하는 일 |
|---|---|
| `quick.py` | 누가 무엇을 해도 되나, 아홉 경우([[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-00\|00장]]) |
| `identity.py` | 외부 계정을 회원에 잇는 네 규칙([[AS-9부_OIDC_본인확인_계정_연결#^as-33\|33장]]) |
| `rotation.py` | 갱신 토큰을 한 번만 쓰게 하기. 답이 사라질 때, 둘이 겹칠 때([[AS-12부_갱신_회수_로그아웃#^as-45\|45장]]) |
| `channel.py` | 구독, 기한, 기기 끊기([[AS-13부_브라우저_모바일_실시간_연결#^as-50\|50장]]) |
| `audit.py` | 판단 기록에 적을 네 칸([[AS-16부_보안_운영과_장애_대응#^as-60\|60장]]) |

**앱.** 시험만 켜는 앱이라 모두 `src/test/java/study/`에 있어요.

| 파일 | 하는 일 |
|---|---|
| `pom.xml` | 버전과 라이브러리([[AS-11부_Spring_인가_서버와_자원_서버#^as-40\|40장]], [[AS-16부_보안_운영과_장애_대응#^as-63\|63장]]) |
| `LabApp.java` | 시작점과 네 주소의 이름 |
| `LabStore.java` | 켤 때마다 새로 만드는 메모리 DB |
| `lab.sql` | 역할의 이름, 소속, 대여. 대여의 이름은 `지역 + 번호`예요([[AS-7부_사용자_지역_자원별_인가_모델#^as-26\|26장]]) |
| `IssuerConfig.java` | 첫째 문. 인가 서버와 앱 등록([[AS-11부_Spring_인가_서버와_자원_서버#^as-41\|41장]]) |
| `WebConfig.java` | 둘째 문 대여 API, 셋째 문 포털([[AS-5부_세션과_브라우저_보안#^as-17\|17장]], [[AS-5부_세션과_브라우저_보안#^as-18\|18장]], [[AS-6부_Spring_Security_내부_동작#^as-20\|20장]]) |
| `Signing.java` | 토큰을 만들고 확인하기([[AS-10부_토큰_형식과_검증_정책#^as-37\|37장]], [[AS-11부_Spring_인가_서버와_자원_서버#^as-42\|42장]]) |
| `Endpoints.java` | HTTP 주소와 업무를 잇기. 못 찾으면 404([[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-02\|02장]]) |
| `Rentals.java` | 읽기와 반납 요청. 소속과 소유를 한 문장에서([[AS-6부_Spring_Security_내부_동작#^as-22\|22장]], [[AS-7부_사용자_지역_자원별_인가_모델#^as-27\|27장]]) |

**시험**

| 파일 | 하는 일 |
|---|---|
| `SecurityFixture.java` | 시험마다 같은 자료를 넣고, 칸을 골라 토큰을 서명해요([[AS-11부_Spring_인가_서버와_자원_서버#^as-43\|43장]]) |
| `RentalTest.java` | 업무 시험 아홉([[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-00\|00장]], [[AS-17부_검증과_설계_검토#^as-65\|65장]]) |
| `TokenTest.java` | 토큰을 비틀어 보는 아홉([[AS-10부_토큰_형식과_검증_정책#^as-37\|37장]]) |
| `PortalTest.java` | 세션, CSRF, CORS 일곱([[AS-5부_세션과_브라우저_보안#^as-16\|16장]], [[AS-5부_세션과_브라우저_보안#^as-17\|17장]], [[AS-5부_세션과_브라우저_보안#^as-18\|18장]]) |
| `CodeFlowTest.java` | 코드와 PKCE의 처음부터 끝까지 다섯([[AS-8부_OAuth_권한_위임#^as-29\|29장]], [[AS-8부_OAuth_권한_위임#^as-30\|30장]], [[AS-9부_OIDC_본인확인_계정_연결#^as-32\|32장]]) |

## 전체 소스 ^base-source

제목을 누르면 펼쳐져요.


### 파이썬 모형의 소스 ^base-python

> [!note]- `quick.py`
> ```python src=lab10/quick.py whole
> from dataclasses import dataclass
> 
> 
> @dataclass(frozen=True)
> class Actor:
>     name: str
>     scopes: frozenset
> 
> 
> members = {("u1","A"): "RIDER", ("u2","A"): "RIDER",
>            ("m1","A"): "MANAGER", ("u3","B"): "RIDER"}
> owners = {("A","R1"): "u1", ("A","R2"): "u2", ("B","R1"): "u3"}
> 
> 
> def decide(actor, tenant, rental, action):
>     if actor is None:
>         return 401
>     required = {"read": "rental.read", "request": "rental.return"}.get(action)
>     if not required or required not in actor.scopes:
>         return 403
>     role = members.get((actor.name, tenant))
>     owner = owners.get((tenant, rental))
>     if owner is None or role is None:
>         return 404
>     if action == "read" and (role == "MANAGER" or (role == "RIDER" and actor.name == owner)):
>         return 200
>     if action == "request" and role == "RIDER" and actor.name == owner:
>         return 204
>     return 404
> 
> 
> reader = Actor("u1", frozenset(["rental.read"]))
> both = Actor("u1", frozenset(["rental.read","rental.return"]))
> manager = Actor("m1", both.scopes)
> cases = [
>     ("not signed in", None, "A", "R1", "read", 401),
>     ("own rental", reader, "A", "R1", "read", 200),
>     ("no write scope", reader, "A", "R1", "request", 403),
>     ("same region, other rider", both, "A", "R2", "read", 404),
>     ("other region, same id", both, "B", "R1", "read", 404),
>     ("local manager reads", manager, "A", "R2", "read", 200),
>     ("manager requests return", manager, "A", "R2", "request", 404),
>     ("owner requests return", both, "A", "R1", "request", 204),
> ]
> for label, actor, tenant, rental, action, expected in cases:
>     result = decide(actor, tenant, rental, action)
>     if result != expected:
>         raise AssertionError(label)
>     print(label, result)
> del members[("u1","A")]
> after = decide(both, "A", "R1", "read")
> if after != 404:
>     raise AssertionError("membership removal")
> print("membership removed", after)
> ```

> [!note]- `identity.py`
> ```python src=lab10/identity.py whole
> """Pure account-linking model. Inputs represent identities already verified by an RP."""
> import sqlite3
> 
> db = sqlite3.connect(":memory:")
> db.executescript("""
>     CREATE TABLE account (uid TEXT PRIMARY KEY);
>     CREATE TABLE external_id (
>         issuer TEXT NOT NULL, subject TEXT NOT NULL, uid TEXT NOT NULL,
>         PRIMARY KEY(issuer,subject), FOREIGN KEY(uid) REFERENCES account(uid)
>     );
>     INSERT INTO account VALUES('u1'),('u2');
> """)
> db.execute("PRAGMA foreign_keys=ON")
> 
> 
> def link(signed_in_uid, recent_reauth, confirmed, issuer, subject):
>     if not signed_in_uid or not recent_reauth or not confirmed:
>         return "NEED_CONFIRMATION"
>     with db:
>         db.execute("""
>             INSERT INTO external_id VALUES(?,?,?)
>             ON CONFLICT(issuer,subject) DO NOTHING
>         """, (issuer,subject,signed_in_uid))
>         owner = db.execute("SELECT uid FROM external_id WHERE issuer=? AND subject=?",
>                            (issuer,subject)).fetchone()[0]
>         return "LINKED" if owner == signed_in_uid else "CONFLICT"
> 
> 
> def check(label, outcome, expected):
>     if outcome != expected:
>         raise AssertionError(label)
>     print(label, outcome)
> 
> 
> p = "https://one.example.test"
> q = "https://two.example.test"
> check("fresh confirmation missing", link("u1",False,True,p,"17"), "NEED_CONFIRMATION")
> check("first link", link("u1",True,True,p,"17"), "LINKED")
> check("repeat link", link("u1",True,True,p,"17"), "LINKED")
> check("other issuer same sub", link("u2",True,True,q,"17"), "LINKED")
> check("different account", link("u2",True,True,p,"17"), "CONFLICT")
> rows = db.execute("SELECT issuer,subject,uid FROM external_id ORDER BY issuer").fetchall()
> if rows != [(p,"17","u1"), (q,"17","u2")]:
>     raise AssertionError("unexpected link")
> db.close()
> print("links",len(rows))
> ```

> [!note]- `rotation.py`
> ```python src=lab10/rotation.py whole
> """State transitions only. Labels are row identifiers, not credentials."""
> import sqlite3
> from concurrent.futures import ThreadPoolExecutor
> from pathlib import Path
> from tempfile import TemporaryDirectory
> from threading import Barrier
> 
> 
> def require(value):
>     if not value:
>         raise AssertionError("refresh invariant")
> 
> 
> def start(file):
>     db = sqlite3.connect(file)
>     db.executescript("""
>         CREATE TABLE family (id TEXT PRIMARY KEY, closed INT NOT NULL);
>         CREATE TABLE marker (label TEXT PRIMARY KEY, fid TEXT NOT NULL, used INT NOT NULL);
>         CREATE UNIQUE INDEX one_live ON marker(fid) WHERE used=0;
>         INSERT INTO family VALUES('phone',0),('tablet',0);
>         INSERT INTO marker VALUES('P0','phone',0),('T0','tablet',0);
>     """)
>     db.close()
> 
> 
> def rotate(file, old, candidate, gate=None):
>     db = sqlite3.connect(file, timeout=5, isolation_level=None)
>     try:
>         if gate:
>             gate.wait(timeout=5)
>         db.execute("BEGIN IMMEDIATE")
>         row = db.execute("""
>             SELECT fid,used,closed FROM marker JOIN family ON fid=id WHERE label=?
>         """, (old,)).fetchone()
>         if not row or row[2]:
>             result = "DENIED"
>         elif row[1]:
>             db.execute("UPDATE family SET closed=1 WHERE id=?", (row[0],))
>             result = "REUSE_CLOSED"
>         else:
>             db.execute("UPDATE marker SET used=1 WHERE label=?", (old,))
>             db.execute("INSERT INTO marker VALUES(?,?,0)", (candidate,row[0]))
>             result = "ROTATED"
>         db.commit()
>         return result
>     except Exception:
>         db.rollback()
>         raise
>     finally:
>         db.close()
> 
> 
> def live(file, family):
>     db = sqlite3.connect(file)
>     try:
>         return db.execute("""
>             SELECT count(*) FROM marker JOIN family ON fid=id
>             WHERE fid=? AND used=0 AND closed=0
>         """, (family,)).fetchone()[0]
>     finally:
>         db.close()
> 
> 
> with TemporaryDirectory() as folder:
>     file = Path(folder) / "lost.db"
>     start(file)
>     require(rotate(file,"P0","P1") == "ROTATED")
>     require(live(file,"phone") == 1)
>     require(rotate(file,"P0","P2") == "REUSE_CLOSED")
>     require(rotate(file,"P1","P3") == "DENIED")
>     require(rotate(file,"T0","T1") == "ROTATED")
>     print("lost response: phone=closed tablet=active")
> 
>     file = Path(folder) / "race.db"
>     start(file)
>     gate = Barrier(2)
>     with ThreadPoolExecutor(max_workers=2) as pool:
>         jobs = [pool.submit(rotate,file,"P0",label,gate) for label in ("P1","P2")]
>         results = sorted(job.result(timeout=10) for job in jobs)
>     require(results == ["REUSE_CLOSED", "ROTATED"])
>     require(live(file,"phone") == 0 and live(file,"tablet") == 1)
>     print("race: rotated=1 reuse=1 usable_phone_successors=0")
> 
>     file = Path(folder) / "rollback.db"
>     start(file)
>     try:
>         rotate(file,"P0","T0")
>     except sqlite3.IntegrityError:
>         require(rotate(file,"P0","P1") == "ROTATED")
>         print("failed insert: initial marker usable after rollback")
>     else:
>         raise AssertionError("expected duplicate label")
> ```

> [!note]- `channel.py`
> ```python src=lab10/channel.py whole
> """Logical time in seconds. All grants in this model have been authenticated upstream."""
> from dataclasses import dataclass
> 
> 
> @dataclass(frozen=True)
> class Grant:
>     device: str
>     uid: str
>     expires: int
> 
> 
> class Channel:
>     def __init__(self, grant, now):
>         if not allowed(grant, now):
>             raise PermissionError("no active session")
>         self.grant = grant
>         self.topics = set()
>         self.closed = False
> 
>     def check(self, now):
>         if self.closed or not allowed(self.grant, now):
>             self.topics.clear()
>             self.closed = True
>             return False
>         return True
> 
>     def subscribe(self, now, region):
>         if not self.check(now) or (self.grant.uid, region) not in regions:
>             return False
>         self.topics.add(region)
>         return True
> 
>     def send(self, now, region):
>         if not self.check(now):
>             return "CLOSED"
>         if (self.grant.uid, region) not in regions:
>             self.topics.discard(region)
>         return "DELIVER" if region in self.topics else "DENY"
> 
> 
> def allowed(grant, now):
>     return now < grant.expires and (grant.uid, grant.device) in sessions
> 
> 
> def check(result, expected):
>     if result != expected:
>         raise AssertionError("unexpected authorization decision")
> 
> 
> sessions = {("u1","phone"),("u1","tablet")}
> regions = {("u1","A")}
> phone = Channel(Grant("phone","u1",60),0)
> tablet = Channel(Grant("tablet","u1",90),0)
> check(phone.subscribe(1,"A"), True)
> check(phone.subscribe(1,"B"), False)
> check(phone.send(2,"A"), "DELIVER")
> check(phone.send(2,"B"), "DENY")
> regions.clear()
> check(phone.send(3,"A"), "DENY")
> regions.add(("u1","A"))
> check(phone.send(4,"A"), "DENY")
> check(phone.subscribe(5,"A"), True)
> check(phone.send(59,"A"), "DELIVER")
> check(phone.send(60,"A"), "CLOSED")
> check(phone.send(61,"A"), "CLOSED")
> print("subscription: A allowed B denied, removal drops A")
> print("expiration: t59 deliver t60 closed")
> 
> again = Channel(Grant("phone","u1",120),62)
> check(again.subscribe(63,"A"), True)
> check(tablet.subscribe(63,"A"), True)
> sessions.remove(("u1","phone"))
> check(again.send(64,"A"), "CLOSED")
> check(tablet.send(64,"A"), "DELIVER")
> sessions.clear()
> check(tablet.send(65,"A"), "CLOSED")
> print("logout: phone only, then all devices closed")
> ```

> [!note]- `audit.py`
> ```python src=lab10/audit.py whole
> """A narrow operational decision log. No raw HTTP or user-supplied identifiers."""
> import json
> from uuid import uuid4
> 
> ACTIONS = {"RENTAL_READ","RETURN_REQUEST"}
> STATUS = {"ALLOWED": {200,204}, "UNAUTHENTICATED": {401},
>           "INSUFFICIENT_SCOPE": {403}, "NOT_VISIBLE": {404}}
> 
> 
> def decision(action, result, status):
>     if action not in ACTIONS or status not in STATUS.get(result, set()):
>         raise ValueError("unapproved event")
>     if result == "ALLOWED" and status != (200 if action == "RENTAL_READ" else 204):
>         raise ValueError("action mismatch")
>     return json.dumps({"trace": uuid4().hex, "action": action,
>                        "result": result, "status": status}, sort_keys=True)
> 
> 
> def require(value):
>     if not value:
>         raise AssertionError("invalid audit record")
> 
> 
> incoming = {"Authorization":"CANARY_A","Cookie":"CANARY_B",
>             "identity":"CANARY_C","location":"CANARY_D"}
> for action, result, status in [
>     ("RENTAL_READ","ALLOWED",200),
>     ("RETURN_REQUEST","ALLOWED",204),
>     ("RENTAL_READ","UNAUTHENTICATED",401),
>     ("RETURN_REQUEST","INSUFFICIENT_SCOPE",403),
>     ("RENTAL_READ","NOT_VISIBLE",404)
> ]:
>     record = decision(action,result,status)
>     require(set(json.loads(record)) == {"trace","action","result","status"})
>     require(all(value not in record for value in incoming.values()))
> rejected = 0
> for args in [("CANARY_A","ALLOWED",200), ("RENTAL_READ","CANARY_B",404),
>              ("RENTAL_READ","ALLOWED",204), ("RETURN_REQUEST","NOT_VISIBLE",200)]:
>     try:
>         decision(*args)
>     except ValueError:
>         rejected += 1
> require(rejected == 4)
> print("decision events=5 fields=4 invalid combinations rejected=4")
> ```


### 앱의 소스 ^base-app

> [!note]- `pom.xml`
> ```xml src=lab10/pom.xml whole
> <project xmlns="http://maven.apache.org/POM/4.0.0"
>     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
>     xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
>   <modelVersion>4.0.0</modelVersion>
>   <parent>
>     <groupId>org.springframework.boot</groupId>
>     <artifactId>spring-boot-starter-parent</artifactId>
>     <version>4.1.3</version>
>     <relativePath/>
>   </parent>
>   <groupId>study</groupId>
>   <artifactId>access-lab</artifactId>
>   <version>1.0.0</version>
>   <properties>
>     <java.version>21</java.version>
>   </properties>
>   <dependencies>
>     <dependency>
>       <groupId>commons-logging</groupId>
>       <artifactId>commons-logging</artifactId>
>       <version>1.3.6</version>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.boot</groupId>
>       <artifactId>spring-boot-starter-webmvc</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.boot</groupId>
>       <artifactId>spring-boot-starter-security</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.security</groupId>
>       <artifactId>spring-security-oauth2-authorization-server</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.security</groupId>
>       <artifactId>spring-security-oauth2-resource-server</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework</groupId>
>       <artifactId>spring-jdbc</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>com.h2database</groupId>
>       <artifactId>h2</artifactId>
>       <scope>test</scope>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.boot</groupId>
>       <artifactId>spring-boot-starter-test</artifactId>
>       <scope>test</scope>
>       <exclusions>
>         <exclusion>
>           <groupId>org.mockito</groupId>
>           <artifactId>mockito-core</artifactId>
>         </exclusion>
>         <exclusion>
>           <groupId>org.mockito</groupId>
>           <artifactId>mockito-junit-jupiter</artifactId>
>         </exclusion>
>       </exclusions>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.security</groupId>
>       <artifactId>spring-security-test</artifactId>
>       <scope>test</scope>
>     </dependency>
>   </dependencies>
> </project>
> ```

> [!note]- `LabApp.java`
> ```java src=lab10/src/test/java/study/LabApp.java whole
> package study;
> 
> import org.springframework.boot.autoconfigure.SpringBootApplication;
> import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
> import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
> 
> @SpringBootApplication
> @EnableWebSecurity
> @EnableMethodSecurity
> class LabApp {
>     static final String ISSUER = "https://auth.example.test";
>     static final String API = "https://rental.example.test";
>     static final String CLIENT = "ride-mobile";
>     static final String CALLBACK = "https://client.example.test/callback";
>     static final String WEB = "https://web.example.test";
> }
> ```

> [!note]- `LabStore.java`
> ```java src=lab10/src/test/java/study/LabStore.java whole
> package study;
> 
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.jdbc.datasource.embedded.*;
> 
> @Configuration(proxyBeanMethods = false)
> class LabStore {
>     @Bean(destroyMethod = "shutdown")
>     EmbeddedDatabase localDb() {
>         return new EmbeddedDatabaseBuilder().generateUniqueName(true)
>                 .setType(EmbeddedDatabaseType.H2).addScript("lab.sql").build();
>     }
> 
>     @Bean
>     JdbcTemplate db(EmbeddedDatabase dataSource) {
>         return new JdbcTemplate(dataSource);
>     }
> }
> ```

> [!note]- `lab.sql`
> ```sql src=lab10/src/test/resources/lab.sql whole
> CREATE TABLE role_registry (role_code VARCHAR(16) PRIMARY KEY);
> INSERT INTO role_registry VALUES ('RIDER'),('MANAGER');
> CREATE TABLE membership (
>     issuer VARCHAR(128) NOT NULL, subject_id VARCHAR(40) NOT NULL,
>     tenant VARCHAR(32) NOT NULL, app_role VARCHAR(16) NOT NULL,
>     active BOOLEAN NOT NULL,
>     PRIMARY KEY(issuer,subject_id,tenant),
>     FOREIGN KEY (app_role) REFERENCES role_registry(role_code)
> );
> CREATE TABLE rental (
>     tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
>     owner_issuer VARCHAR(128) NOT NULL, owner_id VARCHAR(40) NOT NULL,
>     bike VARCHAR(32) NOT NULL, requested BOOLEAN NOT NULL DEFAULT FALSE,
>     PRIMARY KEY(tenant,rental_id)
> );
> ```

> [!note]- `IssuerConfig.java`
> ```java src=lab10/src/test/java/study/IssuerConfig.java whole
> package study;
> 
> import java.time.Duration;
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.core.annotation.Order;
> import org.springframework.http.MediaType;
> import org.springframework.security.config.Customizer;
> import org.springframework.security.config.annotation.web.builders.HttpSecurity;
> import org.springframework.security.oauth2.core.*;
> import org.springframework.security.oauth2.core.oidc.OidcScopes;
> import org.springframework.security.oauth2.server.authorization.client.*;
> import org.springframework.security.oauth2.server.authorization.settings.*;
> import org.springframework.security.web.SecurityFilterChain;
> import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
> import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
> import static study.LabApp.*;
> 
> @Configuration(proxyBeanMethods = false)
> class IssuerConfig {
>     @Bean @Order(1)
>     SecurityFilterChain issuer(HttpSecurity http) throws Exception {
>         return http.oauth2AuthorizationServer(as -> {
>                     http.securityMatcher(as.getEndpointsMatcher());
>                     as.oidc(Customizer.withDefaults());
>                 })
>                 .authorizeHttpRequests(a -> a.anyRequest().authenticated())
>                 .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
>                     new LoginUrlAuthenticationEntryPoint("/login"),
>                     new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
>                 .build();
>     }
> 
>     @Bean
>     AuthorizationServerSettings settings() {
>         return AuthorizationServerSettings.builder().issuer(ISSUER).build();
>     }
> 
>     @Bean
>     RegisteredClientRepository clients() {
>         var mobile = RegisteredClient.withId("local-mobile")
>                 .clientId(CLIENT)
>                 .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
>                 .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
>                 .redirectUri(CALLBACK)
>                 .scope(OidcScopes.OPENID).scope("rental.read").scope("rental.return")
>                 .clientSettings(ClientSettings.builder().requireProofKey(true)
>                         .requireAuthorizationConsent(false).build())
>                 .tokenSettings(TokenSettings.builder()
>                         .accessTokenTimeToLive(Duration.ofMinutes(5)).build())
>                 .build();
>         return new InMemoryRegisteredClientRepository(mobile);
>     }
> }
> ```

> [!note]- `WebConfig.java`
> ```java src=lab10/src/test/java/study/WebConfig.java whole
> package study;
> 
> import java.util.List;
> import java.util.UUID;
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.core.annotation.Order;
> import org.springframework.http.HttpMethod;
> import org.springframework.security.config.Customizer;
> import org.springframework.security.config.annotation.web.builders.HttpSecurity;
> import org.springframework.security.config.http.SessionCreationPolicy;
> import org.springframework.security.core.userdetails.*;
> import org.springframework.security.crypto.factory.PasswordEncoderFactories;
> import org.springframework.security.crypto.password.PasswordEncoder;
> import org.springframework.security.provisioning.InMemoryUserDetailsManager;
> import org.springframework.security.web.SecurityFilterChain;
> import org.springframework.web.cors.*;
> import static study.LabApp.*;
> 
> @Configuration(proxyBeanMethods = false)
> class WebConfig {
>     static final String LAB_PASSWORD = UUID.randomUUID().toString();
> 
>     @Bean
>     PasswordEncoder passwords() {
>         return PasswordEncoderFactories.createDelegatingPasswordEncoder();
>     }
> 
>     @Bean
>     UserDetailsService people(PasswordEncoder passwords) {
>         var user = User.withUsername("u1").password(passwords.encode(LAB_PASSWORD))
>                 .roles("USER").build();
>         return new InMemoryUserDetailsManager(user);
>     }
> 
>     @Bean @Order(2)
>     SecurityFilterChain rentalApi(HttpSecurity http) throws Exception {
>         var policy = new CorsConfiguration();
>         policy.setAllowedOrigins(List.of(WEB));
>         policy.setAllowedMethods(List.of("GET", "POST"));
>         policy.setAllowedHeaders(List.of("Authorization", "Content-Type"));
>         policy.setAllowCredentials(false);
>         var origins = new UrlBasedCorsConfigurationSource();
>         origins.registerCorsConfiguration("/api/**", policy);
>         return http.securityMatcher("/api/**")
>                 .cors(cors -> cors.configurationSource(origins))
>                 .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
>                 .requestCache(c -> c.disable())
>                 // This chain accepts only explicit bearer headers, never session cookies.
>                 .csrf(c -> c.disable())
>                 .authorizeHttpRequests(a -> a
>                     .requestMatchers(HttpMethod.GET, "/api/tenants/*/rentals/*")
>                         .hasAuthority("SCOPE_rental.read")
>                     .requestMatchers(HttpMethod.POST, "/api/tenants/*/rentals/*/return-requests")
>                         .hasAuthority("SCOPE_rental.return")
>                     .anyRequest().denyAll())
>                 .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
>                 .build();
>     }
> 
>     @Bean @Order(3)
>     SecurityFilterChain browser(HttpSecurity http) throws Exception {
>         return http.authorizeHttpRequests(a -> a
>                     .requestMatchers(HttpMethod.GET, "/portal/csrf").permitAll()
>                     .requestMatchers("/portal", "/portal/notice").authenticated()
>                     .anyRequest().denyAll())
>                 .formLogin(f -> f.defaultSuccessUrl("/portal").permitAll())
>                 .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
>                 .build();
>     }
> }
> ```

> [!note]- `Signing.java`
> ```java src=lab10/src/test/java/study/Signing.java whole
> package study;
> 
> import com.nimbusds.jose.jwk.JWKSet;
> import com.nimbusds.jose.jwk.RSAKey;
> import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
> import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
> import com.nimbusds.jose.jwk.source.JWKSource;
> import com.nimbusds.jose.proc.SecurityContext;
> import java.util.List;
> import java.util.UUID;
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
> import org.springframework.security.oauth2.jwt.*;
> import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
> import org.springframework.security.oauth2.server.authorization.token.*;
> import static study.LabApp.*;
> 
> @Configuration(proxyBeanMethods = false)
> class Signing {
>     @Bean
>     RSAKey labSigningKey() throws Exception {
>         return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
>     }
> 
>     @Bean
>     JWKSource<SecurityContext> jwks(RSAKey key) {
>         return new ImmutableJWKSet<>(new JWKSet(key));
>     }
> 
>     @Bean
>     JwtEncoder encoder(JWKSource<SecurityContext> source) {
>         return new NimbusJwtEncoder(source);
>     }
> 
>     @Bean
>     OAuth2TokenCustomizer<JwtEncodingContext> tokenClaims() {
>         return ctx -> {
>             if (OAuth2TokenType.ACCESS_TOKEN.equals(ctx.getTokenType())) {
>                 ctx.getJwsHeader().type("at+jwt");
>                 ctx.getClaims().audience(List.of(API))
>                         .claim("client_id", ctx.getRegisteredClient().getClientId());
>             }
>         };
>     }
> 
>     @Bean
>     JwtDecoder accessDecoder(RSAKey key) throws Exception {
>         var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
>                 .signatureAlgorithm(SignatureAlgorithm.RS256)
>                 .validateType(false).build();
>         // Delegate token type checking to the RFC 9068 validator below.
>         decoder.setJwtValidator(JwtValidators.createAtJwtValidator()
>                 .issuer(ISSUER).audience(API).clientId(CLIENT).build());
>         return decoder;
>     }
> }
> ```

> [!note]- `Endpoints.java`
> ```java src=lab10/src/test/java/study/Endpoints.java whole
> package study;
> 
> import org.springframework.http.ResponseEntity;
> import org.springframework.security.web.csrf.CsrfToken;
> import org.springframework.web.bind.annotation.*;
> 
> @RestController
> class Endpoints {
>     private final Rentals rentals;
>     Endpoints(Rentals rentals) { this.rentals = rentals; }
> 
>     @GetMapping("/api/tenants/{tenant}/rentals/{id}")
>     ResponseEntity<Rentals.View> read(@PathVariable String tenant, @PathVariable String id) {
>         return ResponseEntity.of(rentals.read(tenant, id));
>     }
> 
>     @PostMapping("/api/tenants/{tenant}/rentals/{id}/return-requests")
>     ResponseEntity<Void> request(@PathVariable String tenant, @PathVariable String id) {
>         return rentals.requestReturn(tenant, id) ? ResponseEntity.noContent().build()
>                                                  : ResponseEntity.notFound().build();
>     }
> 
>     @GetMapping("/portal/csrf")
>     String csrf(CsrfToken token) { return token.getToken(); }
> 
>     @GetMapping("/portal")
>     String portal() { return "signed-in"; }
> 
>     @PostMapping("/portal/notice")
>     String notice() { return "accepted"; }
> }
> ```

> [!note]- `Rentals.java`
> ```java src=lab10/src/test/java/study/Rentals.java whole
> package study;
> 
> import java.util.Optional;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.security.access.AccessDeniedException;
> import org.springframework.security.access.prepost.PreAuthorize;
> import org.springframework.security.core.context.SecurityContextHolder;
> import org.springframework.security.oauth2.jwt.Jwt;
> import org.springframework.stereotype.Service;
> 
> @Service
> class Rentals {
>     record View(String tenant, String rentalId, String bike, boolean requested) { }
> 
>     private final JdbcTemplate db;
>     Rentals(JdbcTemplate db) { this.db = db; }
> 
>     private Jwt actor() {
>         var auth = SecurityContextHolder.getContext().getAuthentication();
>         if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Jwt jwt))
>             throw new AccessDeniedException("validated access token required");
>         return jwt;
>     }
> 
>     @PreAuthorize("hasAuthority('SCOPE_rental.read')")
>     public Optional<View> read(String tenant, String rental) {
>         var who = actor();
>         return db.query("""
>                 SELECT r.tenant,r.rental_id,r.bike,r.requested
>                 FROM rental r JOIN membership m ON m.tenant=r.tenant
>                 WHERE r.tenant=? AND r.rental_id=?
>                   AND m.issuer=? AND m.subject_id=? AND m.active=TRUE
>                   AND (m.app_role='MANAGER'
>                     OR (m.app_role='RIDER' AND r.owner_issuer=m.issuer AND r.owner_id=m.subject_id))
>                 """, (rs,n) -> new View(rs.getString("tenant"), rs.getString("rental_id"),
>                 rs.getString("bike"), rs.getBoolean("requested")), tenant, rental,
>                 who.getClaimAsString("iss"), who.getSubject()).stream().findFirst();
>     }
> 
>     @PreAuthorize("hasAuthority('SCOPE_rental.return')")
>     public boolean requestReturn(String tenant, String rental) {
>         var who = actor();
>         String issuer = who.getClaimAsString("iss");
>         return db.update("""
>                 UPDATE rental SET requested=TRUE
>                 WHERE tenant=? AND rental_id=? AND owner_issuer=? AND owner_id=?
>                   AND EXISTS (SELECT 1 FROM membership m
>                               WHERE m.tenant=rental.tenant AND m.active=TRUE
>                                 AND m.issuer=rental.owner_issuer
>                                 AND m.subject_id=rental.owner_id AND m.app_role='RIDER')
>                 """, tenant, rental, issuer, who.getSubject()) == 1;
>     }
> }
> ```


### 시험의 소스 ^base-tests

> [!note]- `SecurityFixture.java`
> ```java src=lab10/src/test/java/study/SecurityFixture.java whole
> package study;
> 
> import java.time.Instant;
> import java.util.*;
> import org.junit.jupiter.api.BeforeEach;
> import org.springframework.beans.factory.annotation.Autowired;
> import org.springframework.boot.test.context.SpringBootTest;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.mock.web.MockHttpSession;
> import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
> import org.springframework.security.oauth2.jwt.*;
> import org.springframework.test.web.servlet.MockMvc;
> import org.springframework.test.web.servlet.setup.MockMvcBuilders;
> import org.springframework.web.context.WebApplicationContext;
> import static org.junit.jupiter.api.Assertions.*;
> import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
> import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
> import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
> import static study.LabApp.*;
> 
> @SpringBootTest(classes=LabApp.class, webEnvironment=SpringBootTest.WebEnvironment.MOCK)
> abstract class SecurityFixture {
>     static final String A1 = "/api/tenants/A/rentals/R1";
>     static final String A2 = "/api/tenants/A/rentals/R2";
>     static final String B1 = "/api/tenants/B/rentals/R1";
>     static final String READ = "rental.read";
>     static final String WRITE = "rental.return";
>     static final String REQUEST = "/return-requests";
>     @Autowired WebApplicationContext context;
>     @Autowired JdbcTemplate db;
>     @Autowired JwtEncoder signer;
>     MockMvc mvc;
> 
>     @BeforeEach
>     void setUp() {
>         mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
>         db.update("DELETE FROM rental");
>         db.update("DELETE FROM membership");
>         db.update("""
>             INSERT INTO membership VALUES
>             (?,'u1','A','RIDER',TRUE), (?,'u2','A','RIDER',TRUE),
>             (?,'m1','A','MANAGER',TRUE), (?,'u3','B','RIDER',TRUE)
>             """, ISSUER, ISSUER, ISSUER, ISSUER);
>         db.update("""
>             INSERT INTO rental(tenant,rental_id,owner_issuer,owner_id,bike) VALUES
>             ('A','R1',?,'u1','B17'), ('A','R2',?,'u2','B28'), ('B','R1',?,'u3','B93')
>             """, ISSUER, ISSUER, ISSUER);
>     }
> 
>     String signed(String sub, String scope, String issuer, String audience, String type,
>                   long expiresIn, long validIn, String client) {
>         return signedBy(signer,sub,scope,issuer,audience,type,expiresIn,validIn,client);
>     }
> 
>     String signedBy(JwtEncoder source, String sub, String scope, String issuer, String audience,
>                     String type, long expiresIn, long validIn, String client) {
>         var now = Instant.now();
>         var claims = JwtClaimsSet.builder().issuer(issuer).subject(sub)
>                 .audience(List.of(audience)).id(UUID.randomUUID().toString())
>                 .issuedAt(now.minusSeconds(1800)).notBefore(now.plusSeconds(validIn))
>                 .expiresAt(now.plusSeconds(expiresIn))
>                 .claim("client_id", client).claim("scope", scope).build();
>         var header = JwsHeader.with(SignatureAlgorithm.RS256).type(type).build();
>         return source.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
>     }
> 
>     String access(String sub, String scope) {
>         return signed(sub, scope, ISSUER, API, "at+jwt", 600, -30, CLIENT);
>     }
> 
>     String csrfValue(MockHttpSession session) throws Exception {
>         return mvc.perform(get("/portal/csrf").session(session)).andExpect(status().isOk())
>                 .andReturn().getResponse().getContentAsString();
>     }
> 
>     MockHttpSession login() throws Exception {
>         var initial = new MockHttpSession();
>         String token = csrfValue(initial);
>         String old = initial.getId();
>         var result = mvc.perform(post("/login").session(initial)
>                     .with(request -> {
>                         request.setRequestedSessionId(old);
>                         request.setRequestedSessionIdValid(true);
>                         return request;
>                     })
>                     .param("username","u1").param("password",WebConfig.LAB_PASSWORD)
>                     .param("_csrf",token))
>                 .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/portal")).andReturn();
>         var session = (MockHttpSession) result.getRequest().getSession(false);
>         assertNotNull(session);
>         assertFalse(old.equals(session.getId()), "session id must change");
>         return session;
>     }
> }
> ```

> [!note]- `RentalTest.java`
> ```java src=lab10/src/test/java/study/RentalTest.java whole
> package study;
> 
> import org.junit.jupiter.api.Test;
> import org.springframework.beans.factory.annotation.Autowired;
> import org.springframework.security.access.AccessDeniedException;
> import org.springframework.security.test.context.support.WithMockUser;
> import static org.junit.jupiter.api.Assertions.*;
> import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
> import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
> import static study.LabApp.ISSUER;
> 
> class RentalTest extends SecurityFixture {
>     @Autowired Rentals service;
> 
>     String bearer(String sub, String scope) {
>         return "Bearer " + access(sub,scope);
>     }
> 
>     int changed() {
>         return db.queryForObject("SELECT count(*) FROM rental WHERE requested=TRUE", Integer.class);
>     }
> 
>     @Test
>     void ownerReadsOnlyPublicFields() throws Exception {
>         mvc.perform(get(A1).header("Authorization",bearer("u1", READ)))
>                 .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"))
>                 .andExpect(jsonPath("$.tenant").value("A"))
>                 .andExpect(jsonPath("$.rentalId").value("R1"))
>                 .andExpect(jsonPath("$.owner_id").doesNotExist())
>                 .andExpect(jsonPath("$.ownerId").doesNotExist());
>     }
> 
>     @Test
>     void outsideViewHasSameStatusAsAbsent() throws Exception {
>         for (String path : new String[]{A2,B1,"/api/tenants/A/rentals/R9"}) {
>             mvc.perform(get(path).header("Authorization",bearer("u1",READ)))
>                     .andExpect(status().isNotFound()).andExpect(content().string(""));
>         }
>     }
> 
>     @Test
>     void sameLocalIdResolvesInsideTenant() throws Exception {
>         mvc.perform(get(B1).header("Authorization",bearer("u3", READ)))
>                 .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B93"));
>     }
> 
>     @Test
>     void localManagerCanReadButCannotReturn() throws Exception {
>         var h = bearer("m1", READ + " " + WRITE);
>         mvc.perform(get(A2).header("Authorization",h)).andExpect(status().isOk());
>         mvc.perform(get(B1).header("Authorization",h)).andExpect(status().isNotFound());
>         mvc.perform(post(A1 + REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
>         assertEquals(0,changed());
>     }
> 
>     @Test
>     void sameTokenAfterMembershipEnds() throws Exception {
>         String h = bearer("u1",READ + " " + WRITE);
>         mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isOk());
>         assertEquals(1, db.update("""
>                 UPDATE membership SET active=FALSE WHERE issuer=? AND subject_id='u1' AND tenant='A'
>                 """, ISSUER));
>         mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isNotFound());
>         mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
>         assertEquals(0,changed());
>     }
> 
>     @Test
>     void readScopeAloneCannotRequestReturn() throws Exception {
>         mvc.perform(post(A1+REQUEST).header("Authorization",bearer("u1",READ)))
>                 .andExpect(status().isForbidden());
>         assertEquals(0,changed());
>     }
> 
>     @Test
>     void onlyOwnerCanRequestAndOnlyOneRowChanges() throws Exception {
>         String h = bearer("u1",WRITE);
>         for (String path : new String[]{A2,B1}) {
>             mvc.perform(post(path+REQUEST).header("Authorization",h))
>                     .andExpect(status().isNotFound());
>         }
>         assertEquals(0,changed());
>         mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNoContent());
>         assertEquals(1, changed());
>         assertEquals(Boolean.TRUE,db.queryForObject("""
>                 SELECT requested FROM rental WHERE tenant='A' AND rental_id='R1'
>                 """, Boolean.class));
>     }
> 
>     @Test
>     @WithMockUser(authorities="SCOPE_rental.read")
>     void directMethodWithoutWriteScopeIsDenied() {
>         assertThrows(AccessDeniedException.class, () -> service.requestReturn("A","R1"));
>         assertEquals(0,changed());
>     }
> 
>     @Test
>     @WithMockUser(authorities="SCOPE_rental.read")
>     void mockPrincipalIsNotAValidatedJwt() {
>         assertThrows(AccessDeniedException.class, () -> service.read("A","R1"));
>     }
> }
> ```

> [!note]- `TokenTest.java`
> ```java src=lab10/src/test/java/study/TokenTest.java whole
> package study;
> 
> import org.junit.jupiter.api.Test;
> import static org.junit.jupiter.api.Assertions.*;
> import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
> import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
> import static study.LabApp.*;
> 
> class TokenTest extends SecurityFixture {
>     void reject(String header) throws Exception {
>         var req = get(A1);
>         if (header != null) req.header("Authorization","Bearer " + header);
>         var response = mvc.perform(req).andExpect(status().isUnauthorized())
>                 .andReturn().getResponse();
>         assertTrue(response.getHeader("WWW-Authenticate").startsWith("Bearer"));
>     }
> 
>     @Test
>     void noCredential() throws Exception {
>         reject(null);
>     }
> 
>     @Test
>     void independentTestKeyIsNotTrusted() throws Exception {
>         var other = new Signing();
>         var otherSigner = other.encoder(other.jwks(other.labSigningKey()));
>         reject(signedBy(otherSigner,"u1",READ,ISSUER,API,"at+jwt",600,-30,CLIENT));
>     }
> 
>     @Test
>     void unexpectedIssuer() throws Exception {
>         reject(signed("u1", READ, "https://second.example.test", API,
>                       "at+jwt", 600, -30, CLIENT));
>     }
> 
>     @Test
>     void differentAudience() throws Exception {
>         reject(signed("u1", READ, ISSUER, "https://stats.example.test",
>                       "at+jwt", 600, -30, CLIENT));
>     }
> 
>     @Test
>     void differentTokenType() throws Exception {
>         reject(signed("u1", READ, ISSUER, API, "JWT", 600, -30, CLIENT));
>     }
> 
>     @Test
>     void expired() throws Exception {
>         reject(signed("u1", READ, ISSUER, API, "at+jwt", -600, -900, CLIENT));
>     }
> 
>     @Test
>     void notYetValid() throws Exception {
>         reject(signed("u1", READ, ISSUER, API, "at+jwt", 1800, 600, CLIENT));
>     }
> 
>     @Test
>     void differentClient() throws Exception {
>         reject(signed("u1", READ, ISSUER, API, "at+jwt", 600, -30, "stats-client"));
>     }
> 
>     @Test
>     void validButMissingReadScope() throws Exception {
>         mvc.perform(get(A1).header("Authorization", "Bearer " + access("u1", WRITE)))
>                 .andExpect(status().isForbidden());
>     }
> }
> ```

> [!note]- `PortalTest.java`
> ```java src=lab10/src/test/java/study/PortalTest.java whole
> package study;
> 
> import org.junit.jupiter.api.Test;
> import static org.junit.jupiter.api.Assertions.*;
> import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
> import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
> import static study.LabApp.*;
> 
> class PortalTest extends SecurityFixture {
>     @Test
>     void loginRotatesSessionAndOpensPortal() throws Exception {
>         mvc.perform(get("/portal").session(login())).andExpect(status().isOk())
>                 .andExpect(content().string("signed-in"));
>     }
> 
>     @Test
>     void sessionIsNotAnApiAccessToken() throws Exception {
>         mvc.perform(get(A1).session(login())).andExpect(status().isUnauthorized());
>     }
> 
>     @Test
>     void sessionPostNeedsCsrf() throws Exception {
>         var s = login();
>         mvc.perform(post("/portal/notice").session(s)).andExpect(status().isForbidden());
>         mvc.perform(post("/portal/notice").session(s).param("_csrf",csrfValue(s)))
>                 .andExpect(status().isOk());
>     }
> 
>     @Test
>     void logoutPostWithoutCsrfKeepsSession() throws Exception {
>         var s = login();
>         mvc.perform(post("/logout").session(s)).andExpect(status().isForbidden());
>         mvc.perform(get("/portal").session(s)).andExpect(status().isOk());
>     }
> 
>     @Test
>     void logoutInvalidatesSession() throws Exception {
>         var s = login();
>         mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
>                 .andExpect(status().is3xxRedirection());
>         assertTrue(s.isInvalid());
>     }
> 
>     @Test
>     void allowedPreflightIsNotAuthorization() throws Exception {
>         mvc.perform(options(A1).header("Origin", WEB)
>                 .header("Access-Control-Request-Method","GET")
>                 .header("Access-Control-Request-Headers","authorization"))
>                 .andExpect(status().isOk())
>                 .andExpect(header().string("Access-Control-Allow-Origin", WEB));
>         mvc.perform(get(A1).header("Origin",WEB)).andExpect(status().isUnauthorized());
>     }
> 
>     @Test
>     void otherOriginIsNotInCorsPolicy() throws Exception {
>         mvc.perform(options(A1).header("Origin","https://other.example.test")
>                 .header("Access-Control-Request-Method","GET"))
>                 .andExpect(status().isForbidden())
>                 .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
>     }
> }
> ```

> [!note]- `CodeFlowTest.java`
> ```java src=lab10/src/test/java/study/CodeFlowTest.java whole
> package study;
> 
> import com.nimbusds.jose.jwk.RSAKey;
> import com.nimbusds.jose.util.JSONObjectUtils;
> import java.net.URLDecoder;
> import java.nio.charset.StandardCharsets;
> import java.security.MessageDigest;
> import java.security.SecureRandom;
> import java.util.*;
> import org.junit.jupiter.api.Test;
> import org.springframework.beans.factory.annotation.Autowired;
> import org.springframework.http.MediaType;
> import org.springframework.mock.web.MockHttpSession;
> import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
> import org.springframework.security.oauth2.jwt.*;
> import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
> import org.springframework.web.util.UriComponentsBuilder;
> import static org.junit.jupiter.api.Assertions.*;
> import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
> import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
> import static study.LabApp.*;
> 
> class CodeFlowTest extends SecurityFixture {
>     @Autowired RSAKey key;
> 
>     static class Grant {
>         String access;
>         String id;
>         String nonce;
>     }
> 
>     String randomValue() {
>         byte[] b = new byte[32];
>         new SecureRandom().nextBytes(b);
>         return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
>     }
> 
>     MockHttpServletRequestBuilder authorize(MockHttpSession s, String state, String nonce) {
>         return get(ISSUER + "/oauth2/authorize").secure(true).session(s)
>                 .queryParam("response_type","code").queryParam("client_id",CLIENT)
>                 .queryParam("redirect_uri",CALLBACK).queryParam("scope","openid rental.read")
>                 .queryParam("state",state).queryParam("nonce",nonce);
>     }
> 
>     Grant issue(MockHttpSession s) throws Exception {
>         var state = randomValue();
>         var nonce = randomValue();
>         var verifier = randomValue();
>         var hash = MessageDigest.getInstance("SHA-256")
>                 .digest(verifier.getBytes(StandardCharsets.US_ASCII));
>         String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
>         var response = mvc.perform(authorize(s,state,nonce)
>                 .queryParam("code_challenge_method","S256").queryParam("code_challenge",challenge))
>                 .andExpect(status().is3xxRedirection()).andReturn().getResponse();
>         var location = response.getRedirectedUrl();
>         assertTrue(location != null && location.startsWith(CALLBACK + "?"));
>         var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
>         assertTrue(state.equals(query.getFirst("state")), "state mismatch");
>         assertTrue(query.getFirst("code") != null, "no code issued");
>         var code = URLDecoder.decode(query.getFirst("code"), StandardCharsets.UTF_8);
>         String body = mvc.perform(post(ISSUER + "/oauth2/token").secure(true)
>                 .contentType(MediaType.APPLICATION_FORM_URLENCODED)
>                 .param("grant_type","authorization_code").param("code",code)
>                 .param("client_id",CLIENT).param("redirect_uri",CALLBACK)
>                 .param("code_verifier",verifier))
>                 .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
>         var map = JSONObjectUtils.parse(body);
>         var grant = new Grant();
>         grant.access = (String) map.get("access_token");
>         grant.id = (String) map.get("id_token");
>         grant.nonce = nonce;
>         assertNotNull(grant.access);
>         assertNotNull(grant.id);
>         return grant;
>     }
> 
>     @Test
>     void issuerMetadataMatchesConfiguration() throws Exception {
>         mvc.perform(get(ISSUER + "/.well-known/openid-configuration").secure(true))
>                 .andExpect(status().isOk())
>                 .andExpect(jsonPath("$.issuer").value(ISSUER))
>                 .andExpect(jsonPath("$.authorization_endpoint").value(ISSUER + "/oauth2/authorize"))
>                 .andExpect(jsonPath("$.token_endpoint").value(ISSUER + "/oauth2/token"));
>     }
> 
>     @Test
>     void pkceFlowAndOidcIdentity() throws Exception {
>         var grant = issue(login());
>         var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
>                 .signatureAlgorithm(SignatureAlgorithm.RS256).build();
>         decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
>         Jwt identity = decoder.decode(grant.id);
>         assertEquals(List.of(CLIENT), identity.getAudience());
>         assertTrue(grant.nonce.equals(identity.getClaimAsString("nonce")));
>         assertEquals("u1", identity.getSubject());
>         assertNotNull(identity.getExpiresAt());
>         assertNotNull(identity.getIssuedAt());
>         mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
>                 .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"));
>         mvc.perform(post(A1+REQUEST).header("Authorization","Bearer " + grant.access))
>                 .andExpect(status().isForbidden());
>     }
> 
>     @Test
>     void idTokenIsNotAcceptedAsApiCredential() throws Exception {
>         var grant = issue(login());
>         mvc.perform(get(A1).header("Authorization","Bearer " + grant.id))
>                 .andExpect(status().isUnauthorized());
>     }
> 
>     @Test
>     void endingSessionDoesNotEraseIssuedAccessToken() throws Exception {
>         var s = login();
>         var grant = issue(s);
>         mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
>                 .andExpect(status().is3xxRedirection());
>         assertTrue(s.isInvalid());
>         mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
>                 .andExpect(status().isOk());
>     }
> 
>     @Test
>     void publicClientRequiresPkce() throws Exception {
>         String state = randomValue();
>         var result = mvc.perform(authorize(login(),state,randomValue()))
>                 .andExpect(status().is3xxRedirection()).andReturn().getResponse();
>         String location = result.getRedirectedUrl();
>         assertTrue(location != null && location.startsWith(CALLBACK + "?"));
>         var q = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
>         assertFalse(q.containsKey("code"));
>         assertTrue(state.equals(q.getFirst("state")));
>         assertEquals("invalid_request",q.getFirst("error"));
>     }
> }
> ```
