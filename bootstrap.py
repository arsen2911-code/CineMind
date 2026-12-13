from pathlib import Path
from zipfile import ZipFile
import hashlib, os, urllib.request
base = Path(__file__).resolve().parent
jar = base / "gradle/wrapper/gradle-wrapper.jar"
expected = "497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7"
def sources():
    if jar.is_file():
        yield jar.read_bytes()
    home = Path(os.environ.get("GRADLE_USER_HOME", Path.home()/".gradle"))
    for path in (home / "wrapper/dists").glob("gradle-9.6.0-*/**/gradle-wrapper-main-9.6.0.jar"):
        with ZipFile(path) as z:
            yield z.read("gradle-wrapper.jar")
    with urllib.request.urlopen("https://raw.githubusercontent.com/gradle/gradle/v9.6.0/gradle/wrapper/gradle-wrapper.jar", timeout=60) as response:
        yield response.read()
for data in sources():
    if hashlib.sha256(data).hexdigest()==expected:
        jar.write_bytes(data)
        (base / "gradlew").chmod(0o755)
        print("Verified Gradle 9.6.0 wrapper", jar)
        break
else:
    raise SystemExit("Unexpected wrapper SHA-256")
