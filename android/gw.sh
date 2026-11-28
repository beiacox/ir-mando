#!/bin/bash
# Ejecuta Gradle para Mando IR.
#   ./gw.sh assembleRelease        → APK firmado en dist/
#   ./gw.sh instalar               → compila e instala en el teléfono conectado por ADB
# Usa JAVA_HOME / GRADLE_USER_HOME si están definidos; si no, el JDK 21 y la caché de Gradle que ya
# hay en apps/ffmpeg-android/.tools (así no hace falta descargar nada).
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
FF="$ROOT/../../ffmpeg-android/.tools"
export JAVA_HOME="${JAVA_HOME:-$(ls -d "$FF"/jdk-21* 2>/dev/null | head -1)}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$FF/gradle-home}"
[ -f "$ROOT/local.properties" ] || echo "sdk.dir=${ANDROID_HOME:-$HOME/Android/Sdk}" > "$ROOT/local.properties"
T="${TMPDIR:-/tmp}"
OPTS=(-Pkotlin.compiler.execution.strategy=in-process "-Dorg.gradle.jvmargs=-Xmx3g -Djava.io.tmpdir=$T" "-Djava.io.tmpdir=$T")
if [ -n "$HTTPS_PROXY" ]; then   # proxy del sandbox de Claude (si existe)
  P="${HTTPS_PROXY#http://}"; CRED="${P%@*}"; HP="${P#*@}"; PP="${HP##*:}"; PP="${PP%/}"
  for s in http https; do OPTS+=("-D$s.proxyHost=${HP%%:*}" "-D$s.proxyPort=$PP" "-D$s.proxyUser=${CRED%%:*}" "-D$s.proxyPassword=${CRED#*:}"); done
  OPTS+=("-Djdk.http.auth.tunneling.disabledSchemes=" "-Dhttp.nonProxyHosts=localhost|127.0.0.1")
fi
if [ "$1" = "instalar" ]; then
  shift
  "$ROOT/gradlew" -p "$ROOT" "${OPTS[@]}" --offline assembleRelease "$@"
  adb install -r "$ROOT"/dist/mando-ir-*.apk
  exit 0
fi
exec "$ROOT/gradlew" -p "$ROOT" "${OPTS[@]}" "$@"
