from anim import Scene

S = Scene(
    "java -jar가 상자 속 상자에서 앱을 꺼내 실행하는 과정",
    "JVM은 매니페스트의 Main-Class인 JarLauncher를 먼저 실행한다. JarLauncher는 클래스 폴더와 중첩 JAR의 주소 목록을 만들고, 그 목록으로 LaunchedClassLoader를 만든다. "
    "마지막으로 Start-Class를 그 로더로 불러와 main을 부른다.",
    [(3.0, "① JVM이 매니페스트를 보고 JarLauncher를 깨워요"),
     (3.4, "② 상자 속 상자들에 nested: 주소표를 붙여요"),
     (3.2, "③ 그 주소로 LaunchedClassLoader라는 선반을 만들어요"),
     (3.8, "④ Start-Class를 선반에서 꺼내 main()을 불러요")],
    h=490, head="상자 속 상자를 여는 법")

S.box(24, 78, 170, 56, "java -jar", "cafe-app-1.0.0.jar", "ink", size=15, mono=True)
S.panel(24, 160, 330, 250, "cafe-app-1.0.0.jar (바깥 상자)")
S.box(40, 194, 142, 62, "MANIFEST.MF", "Main · Start-Class", "aux", size=13)
S.box(40, 194, 142, 62, "MANIFEST.MF", "→ JarLauncher", "ok", on=(1, 1), size=12)
S.box(40, 194, 142, 62, "MANIFEST.MF", "→ cafe.CafeApp", "ok", on=(4, 4), size=12)
S.box(196, 194, 142, 62, "org/…/loader", "풀려 있는 로더", "aux", size=13)
S.box(196, 194, 142, 62, "JarLauncher", "일어났어요!", "ok", on=(1, 4), size=14)
I = [("BOOT-INF/classes", "내 코드"), ("spring-boot.jar", "BOOT-INF/lib"), ("tomcat.jar", "BOOT-INF/lib"), ("jackson.jar", "BOOT-INF/lib")]
for k, (n, s) in enumerate(I):
    x, y = 40 + (k % 2) * 156, 272 + (k // 2) * 64
    S.box(x, y, 142, 52, n, s, "aux", size=12)
    S.box(x, y, 142, 52, n, "nested: 주소표 ✓", "warn", on=(2, 4), size=12)
S.panel(420, 160, 356, 160, "LaunchedClassLoader (선반)", "aux")
S.text(598, 246, "아직 없어요", 13, "aux", on=(1, 2))
for k, (n, s) in enumerate(I):
    S.box(436 + (k % 2) * 166, 194 + (k // 2) * 60, 156, 48, n, None, "flow", on=(3, 4), size=12)
S.box(420, 344, 356, 66, "cafe.CafeApp.main()", "아직", "aux", on=(1, 3), size=16, mono=True, dash=True)
S.box(420, 344, 356, 66, "cafe.CafeApp.main()", "Spring Boot 시작!", "ok", on=(4, 4), size=16, mono=True)
S.box(420, 78, 356, 56, "jar:nested:/…/cafe-app-1.0.0.jar", "/!BOOT-INF/lib/spring-boot.jar!/", "warn", on=(2, 3), size=13, mono=True)
S.dot([(109, 134), (109, 205)], 1, "flow", "누구를 부르죠?", start=0.02, end=0.4)
S.dot([(182, 225), (230, 225)], 1, "ok", "JarLauncher", start=0.5, end=0.9)
S.dot([(267, 256), (111, 290), (267, 298), (111, 362), (267, 362)], 2, "warn", "주소표", start=0.05, end=0.9)
for k in range(4):
    S.dot([(111 + (k % 2) * 156, 298 + (k // 2) * 64), (514 + (k % 2) * 166, 218 + (k // 2) * 60)], 3, "flow", None, start=0.05 + k * 0.16, end=0.4 + k * 0.16)
S.dot([(111, 256), (440, 370)], 4, "ok", "Start-Class", start=0.0, end=0.35)
S.dot([(514, 242), (560, 350)], 4, "flow", "CafeApp", start=0.42, end=0.8)
