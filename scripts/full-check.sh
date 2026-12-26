#!/usr/bin/env bash
# One full Gradle run: app tests, APK, lint, desktop tests and jar (plus any extra tasks given, e.g.
# :desktop:linuxImage :desktop:windowsZip). Always --continue, so an app failure can't hide a desktop failure
# (Next 8, 2026-12-25). Prints one summary; exit code 0 only if every test passed and lint is clean.
# Runs through ~/.local/bin/xps-heavy (the shared build lock) when it exists. Needs JAVA_HOME set to a JDK 17
# (falls back to ~/jdk-17).
set -u
cd "$(dirname "$0")/.."
: "${JAVA_HOME:=$HOME/jdk-17}"; export JAVA_HOME
heavy=(); [ -x "$HOME/.local/bin/xps-heavy" ] && heavy=("$HOME/.local/bin/xps-heavy" nice)
log=${GR_LOG:-/tmp/ss_build.log}
rm -f app/build/test-results/testDebugUnitTest/*.xml desktop/build/test-results/test/*.xml
"${heavy[@]}" ./gradlew testDebugUnitTest assembleDebug lintDebug :desktop:test :desktop:fatJar "$@" \
  --continue --no-daemon --console=plain -q > "$log" 2>&1
gradle=$?
python3 -I - "$gradle" <<'PY'
import glob, sys, xml.etree.ElementTree as T
def suite(pattern):
    t = f = 0; bad = []
    for p in glob.glob(pattern):
        r = T.parse(p).getroot()
        t += int(r.get('tests')); f += int(r.get('failures')) + int(r.get('errors'))
        for c in r.iter('testcase'):
            for x in c:
                if x.tag in ('failure', 'error'): bad.append(f"{r.get('name').split('.')[-1]}.{c.get('name')}: {(x.get('message') or '')[:160]}")
    return t, f, bad
at, af, ab = suite('app/build/test-results/testDebugUnitTest/*.xml')
dt, df, db = suite('desktop/build/test-results/test/*.xml')
try: lint = open('app/build/reports/lint-results-debug.xml').read().count('<issue ')
except OSError: lint = -1
print(f"app tests {at} failed {af} | desktop tests {dt} failed {df} | lint issues {lint} | gradle exit {sys.argv[1]}")
for b in ab + db: print("  FAIL", b)
ok = sys.argv[1] == '0' and af == 0 and df == 0 and lint == 0 and at > 0 and dt > 0
sys.exit(0 if ok else 1)
PY
