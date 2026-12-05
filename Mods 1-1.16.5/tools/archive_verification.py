"""Archive one successful real-server/client run, keeping each Java version separate."""
from pathlib import Path
import json
import re
import shutil
import sys
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
label = sys.argv[1]
expected = label.removeprefix("java")
report = ET.parse(root / "build/gametest-results.xml").getroot()
assert len(report.findall(".//testcase")) == 18 and not report.findall(".//failure")
server = (root / "build/gametest/logs/latest.log").read_text(encoding="utf-8", errors="replace")
client = (root / "build/visualtest/logs/latest.log").read_text(encoding="utf-8", errors="replace")
assert "MIMIC COMMAND TESTS PASSED" in client and "MIMIC VISUAL TEST PASSED" in client
assert re.search(r"- java " + expected + r"\s", server)
assert re.search(r"- java " + expected + r"\s", client)
dest = root / "build/verification" / label
dest.mkdir(parents=True, exist_ok=True)
for source, name in [
    (root / "build/gametest-results.xml", "gametest-results.xml"),
    (root / "build/integration-results.json", "integration-results.json"),
    (root / "build/gametest/logs/latest.log", "server.log"),
    (root / "build/visualtest/logs/latest.log", "client.log"),
]:
    shutil.copy2(source, dest / name)
captures = root / "build/visualtest/captures"
assert (captures / "before.png").exists() and (captures / "after.png").exists()
assert list(captures.glob("frame-*.png"))
capture_start = (captures / "before.png").stat().st_mtime - 1
for capture in captures.glob("*.png"):
    if capture.stat().st_mtime >= capture_start:
        shutil.copy2(capture, dest / capture.name)
summary = {"java": report.attrib["java"], "server_tests": 18, "failures": 0, "client": "passed", "commands": "passed"}
(dest / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
print(label, "VERIFIED:", json.dumps(summary))
