"""Runs the dev screenshot tour on a real client, hidden and muted, and leaves the frames in <module>/run/screenshots (ARCTRANSLOCATORS_MODULE picks the module).

The client runs through the studio's isolated launcher (its own hidden Windows desktop) and quits by itself when the tour ends.
"""
import os
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / os.environ.get("ARCTRANSLOCATORS_MODULE", "neoforge-26.3")
TOOLS = Path.home() / ".claude" / "tools"
ISOLATED = str(TOOLS / "launch-isolated.ps1")
DESKTOP = "ArcTranslocatorsTest"
OPTIONS = FOLDER / "run" / "options.txt"
OPTIONS.parent.mkdir(parents=True, exist_ok=True)
wanted = {"tutorialStep": "none", "onboardAccessibility": "false", "skipMultiplayerWarning": "true", "joinedFirstServer": "true"}
lines = OPTIONS.read_text().splitlines() if OPTIONS.exists() else []
lines = [l for l in lines if l.split(":")[0] not in wanted] + [f"{k}:{v}" for k, v in wanted.items()]
OPTIONS.write_text("\n".join(lines) + "\n")
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
GRADLE = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{(TOOLS / "gradle-slot.sh").as_posix()}" ./gradlew'


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", ISOLATED, "-Desktop", DESKTOP, "-WorkDir", str(ROOT), *args],
                   stdout=subprocess.DEVNULL, check=False)


# set ARCTRANSLOCATORS_BEI_JAR to run the tour with BEI installed
bei = os.environ.get("ARCTRANSLOCATORS_BEI_JAR", "")
mods = f' "-PbeiJar={bei}"' if bei else ""
# "python scripts/client_tour.py jei" (or rei) runs it with that viewer installed
if len(sys.argv) > 1:
    mods = f" -PdevMods={sys.argv[1]}"
    if sys.argv[1] == "smwti":
        jars = sorted((ROOT.parent / "SMWTI/versions/mc26.3/neoforge/build/libs").glob("smwti-neoforge-26.3-*.jar"),
                      key=lambda p: p.stat().st_mtime)
        jar = [j for j in jars if "-api" not in j.name][-1].as_posix()
        mods = f' "-PsmwtiJar={jar}"'
command = f'cd /d "{FOLDER}" && set "ARCTRANSLOCATORS_TOUR=shots"&& {GRADLE} runClient -PdevTools{mods} --no-daemon'
if LOG.exists():
    LOG.unlink()
launcher("-Run", "-RunDir", str(FOLDER / "run"), "-Command", command)
result = 1
try:
    deadline = time.time() + 1500
    while time.time() < deadline:
        time.sleep(3)
        text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
        if "TRANSLOCATORS-TOUR done" in text:
            result = 0
            time.sleep(10)
            break
        if "BUILD FAILED" in text or "BUILD SUCCESSFUL" in text:
            break
finally:
    launcher("-Kill")
text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
for line in text.splitlines():
    if any(key in line for key in ("TRANSLOCATORS-TOUR", "Unable to load", "Missing model", "FAILED", "error:")) or "arctranslocators" in line.lower() and "WARN" in line:
        print(line[:220])
print("frames:", len(list((FOLDER / "run" / "screenshots").glob("translocators_*.png"))), "exit", result)
sys.exit(result)
