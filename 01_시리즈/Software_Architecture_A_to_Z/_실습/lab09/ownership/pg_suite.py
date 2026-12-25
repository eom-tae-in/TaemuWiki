from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET


def verify(work, port, env):
    home = Path(__file__).resolve().parents[1]
    shutil.copytree(home / "src", work / "src")
    pom = (home / "pom.xml").read_text(encoding="utf-8")
    plugin = """
  <build><plugins><plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration><additionalClasspathElements>
      <additionalClasspathElement>${env.LAB09_DRIVER}</additionalClasspathElement>
    </additionalClasspathElements></configuration>
  </plugin></plugins></build>
"""
    (work / "pom.xml").write_text(pom.replace("</project>", plugin + "</project>"),
                                   encoding="utf-8")
    packages = work / "src/main/java/ride"
    for module, stem, user, key in [
        ("rental", "Rental", "rent_app", "LAB09_RENT"),
        ("rewards", "Reward", "points_app", "LAB09_POINTS")
    ]:
        path = packages / module / "adapter" / (stem + "Config.java")
        s = path.read_text(encoding="utf-8")
        start = s.index('    @Bean(destroyMethod = "shutdown")')
        end = s.index("    @Bean", start + 8)
        name = stem.lower()
        method = f'''    @Bean
    DataSource {name}Db() {{
        var db = new org.springframework.jdbc.datasource.DriverManagerDataSource(
            "jdbc:postgresql://127.0.0.1:{port}/lab_{name}?connectTimeout=5",
            "{user}", System.getenv("{key}"));
        new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
            new org.springframework.core.io.ClassPathResource("{module}.sql")).execute(db);
        var probe = new org.springframework.jdbc.core.JdbcTemplate(db);
        if (!"lab_{name}".equals(probe.queryForObject("SELECT current_database()", String.class)))
            throw new IllegalStateException("wrong PostgreSQL database");
        return db;
    }}

'''
        path.write_text(s[:start] + method + s[end:], encoding="utf-8")
    subprocess.run(["mvn", "-B", "-ntp", "clean", "verify"], env=env,
                   cwd=work, check=True, timeout=300)
    reports = work / "target/surefire-reports"
    cases = [case for f in reports.glob("TEST-*.xml") for case in ET.parse(f).iter("testcase")]
    if len(cases) != 15 or any(c.find(tag) is not None for c in cases
                               for tag in ("failure", "error", "skipped")):
        raise RuntimeError("expected all 15 tests on PostgreSQL")
    print("PostgreSQL suite: 15 passed")
