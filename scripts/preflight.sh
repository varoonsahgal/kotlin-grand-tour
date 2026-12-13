#!/usr/bin/env bash
# Pre-race check: does this machine have what the Kotlin Grand Tour needs?
# Usage: scripts/preflight.sh   (from the top folder of the repository)
ok=0
pass() { printf '  ✅ %s\n' "$1"; }
miss() { printf '  ❌ %s\n     → %s\n' "$1" "$2"; ok=1; }
soft() { printf '  🟡 %s\n     → %s\n' "$1" "$2"; }

echo "🚴 Kotlin Grand Tour · pre-race check"
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then java="$JAVA_HOME/bin/java"; else java=$(command -v java); fi
if [ -n "$java" ]; then
  v=$("$java" -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java.specification.version/ {print $2}')
  if [ "${v%%.*}" -ge 25 ] 2>/dev/null; then pass "java $v"
  else soft "java $v found; Gradle will download JDK 25 for the builds" "to use it in your IDE too, install JDK 25 (Temurin): https://adoptium.net"; fi
else miss "no java found (Gradle needs one to start)" "install JDK 25 (Temurin): https://adoptium.net"; fi
command -v git >/dev/null && pass "git" || miss "git not found" "https://git-scm.com/downloads"
if [ -x starter/gradlew ]; then
  if out=$(cd starter && ./gradlew -q --version 2>&1 | awk '/^Gradle /{print $2}'); [ -n "$out" ]; then pass "Gradle $out (wrapper)"
  else miss "the Gradle wrapper didn't start" "check your network or proxy, then run: cd starter && ./gradlew --version"; fi
else miss "starter/gradlew not found" "run this script from the top folder of the repository"; fi
if [ -d "/Applications/IntelliJ IDEA.app" ] || [ -d "/Applications/IntelliJ IDEA CE.app" ] || command -v idea >/dev/null; then pass "IntelliJ IDEA"
elif command -v code >/dev/null; then
  if code --list-extensions 2>/dev/null | grep -qi '^jetbrains.kotlin-server$'; then pass "VS Code + Kotlin by JetBrains"
  else soft "VS Code found, without the Kotlin extension" "code --install-extension JetBrains.kotlin-server"; fi
else soft "no IntelliJ IDEA or VS Code 'code' command found" "install one: see the Setup page"; fi
echo
[ $ok -eq 0 ] && echo "🟢 Ready to roll." || echo "🔴 Fix the ❌ items before Stage 1."
exit $ok
