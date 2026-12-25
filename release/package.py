"""Generate the NAS download page and version.json from the signed release build."""
import hashlib
import html
import json
import re
import shutil
from pathlib import Path

root = Path(__file__).resolve().parent.parent
src = root / "app/build/outputs/apk/release"
out = root / "build/site"
out.mkdir(parents=True, exist_ok=True)
artifact, = json.loads((src / "output-metadata.json").read_text())["elements"]
name = artifact["versionName"]
assert re.fullmatch(r"[0-9]+[.][0-9]+[.][0-9]+", name)
apk = out / f"InkGo-{name}.apk"
shutil.copyfile(src / artifact["outputFile"], apk)
release = {
    "versionCode": artifact["versionCode"],
    "versionName": name,
    "apk": apk.name,
    "bytes": apk.stat().st_size,
    "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
    "notes": (root / "release/notes.txt").read_text().strip(),
}
(out / "version.json").write_text(json.dumps(release, ensure_ascii=False, indent=2) + "\n")
template = (root / "release/index.html").read_text()
for key, value in release.items():
    template = template.replace("{{" + key + "}}", html.escape(str(value)))
(out / "index.html").write_text(template)
print(apk)
