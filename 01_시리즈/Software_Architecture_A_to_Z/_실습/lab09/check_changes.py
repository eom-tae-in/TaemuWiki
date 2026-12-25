"""Run in a disposable copy. Source files in the original directory are never edited."""
from pathlib import Path
from tempfile import TemporaryDirectory
import shutil
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
MVN = shutil.which("mvn")
if not MVN:
    raise SystemExit("mvn is not on PATH")


def build(folder, label, expected):
    result = subprocess.run([MVN, "-B", "-ntp", "clean", "verify"], cwd=folder,
                            capture_output=True, text=True, timeout=300)
    reports = folder / "target" / "surefire-reports"
    cases = [c for xml in reports.glob("TEST-*.xml")
             for c in ET.parse(xml).iter("testcase")]
    failed = {c.get("name") for c in cases
              if c.find("failure") is not None or c.find("error") is not None}
    if (len(cases) != 15 or any(c.find("skipped") is not None for c in cases)
            or failed != expected or (result.returncode != 0) != bool(expected)):
        print((result.stdout + result.stderr)[-2500:])
        raise RuntimeError((label, len(cases), failed, expected))
    print(label, ", ".join(sorted(failed)) if failed else "15 passed", flush=True)


def change(file, old, new, n):
    s = file.read_text(encoding="utf-8")
    if s.count(old) != n:
        raise RuntimeError(f"unexpected source in {file.name}")
    file.write_text(s.replace(old, new), encoding="utf-8")


with TemporaryDirectory(prefix="boundaries-") as tmp:
    base = Path(tmp)
    shutil.copy(ROOT / "pom.xml", base)
    shutil.copytree(ROOT / "src", base / "src")
    src = base / "src/main/java/ride"
    build(base, "baseline", set())

    leak = src / "rewards/Leak.java"
    leak.write_text("package ride.rewards; class Leak { ride.rental.domain.Rental other; }\n",
                    encoding="utf-8")
    build(base, "internal type", {"modulesUseOnlyPublicContracts"})
    leak.unlink()

    leak = src / "rental/domain/Leak.java"
    leak.write_text("package ride.rental.domain; class Leak { "
                    "org.springframework.jdbc.core.JdbcTemplate db; }\n", encoding="utf-8")
    build(base, "JDBC in domain", {"domainUsesSelectedJdkPackages"})
    leak.unlink()

    change(src / "rewards/domain/ReturnPolicy.java",
           'new Quote("v2", 300)', 'new Quote("v2", 350)', 1)
    build(base, "new quote vs old tests",
          {"exactCutoffUsesNewPolicy", "sameLocalIdsStaySeparate"})
    change(base / "src/test/java/proof/FlowTest.java",
           "assertEquals(1300, balance(", "assertEquals(1350, balance(", 2)
    build(base, "approved hypothetical policy", set())
