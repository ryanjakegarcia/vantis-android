#!/usr/bin/env bash
# One command for the class demo. No Android Studio needed, only the Android SDK.
#
#   ./demo.sh         start an emulator, build + install Vantis, open it on the login screen
#   ./demo.sh db      print the live Room table (the "show me the database" answer)
#   ./demo.sh reset   put the app back on a clean login screen (after a practice run)
#   ./demo.sh storage where data lives: the code, the live Room table, the live DataStore file
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ADB="$SDK/platform-tools/adb"
EMU="$SDK/emulator/emulator"
PKG=com.cpsc411a.vantis
[ -x "$ADB" ] || { echo "No Android SDK found at $SDK"; exit 1; }

emulator_serial() { "$ADB" devices | awk '/^emulator-[0-9]+\tdevice$/ {print $1; exit}'; }
launch() { "$ADB" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }

if [ -n "$(emulator_serial)" ]; then export ANDROID_SERIAL="$(emulator_serial)"; fi

case "${1:-}" in
  db)
    if ! "$ADB" shell run-as "$PKG" ls databases/vantis.db >/dev/null 2>&1; then
      echo "No database yet: tap \"Try demo mode\" in the app first, then run ./demo.sh db again."; exit 1
    fi
    exec "$ADB" shell "run-as $PKG sqlite3 -header -column databases/vantis.db \
      'SELECT name, status, running, vramMb FROM services ORDER BY running DESC, name'" ;;
  storage)
    B=app/src/main/java/com/cpsc411a/vantis
    show() { echo; echo "── $1  (lines $2-$3)"; awk -v a="$2" -v b="$3" 'NR>=a && NR<=b {printf "%4d  %s\n", NR, $0}' "$1"; }
    bar() { echo; echo "════════ $1 ════════"; }
    bar "1. IN THE CODE"
    show "$B/AppContainer.kt" 16 20
    show "$B/data/local/ServiceEntity.kt" 17 21
    show "$B/data/local/ServiceEntity.kt" 46 49
    show "$B/data/local/ServiceEntity.kt" 70 73
    show "$B/data/SettingsRepository.kt" 32 32
    show "$B/data/SettingsRepository.kt" 37 44
    show "$B/data/FleetRepository.kt" 90 104
    echo "   ^ login(): the password is only sent to the server; saveSession() keeps the returned cookie."
    bar "2. ON THE PHONE: the app's private files"
    "$ADB" shell "run-as $PKG ls -l databases files/datastore" 2>&1
    bar "3. ROOM DATABASE: databases/vantis.db, table services"
    if "$ADB" shell run-as "$PKG" ls databases/vantis.db >/dev/null 2>&1; then
      "$ADB" shell "run-as $PKG sqlite3 -header -column databases/vantis.db \
        'SELECT name, status, running, vramMb FROM services ORDER BY running DESC, name'"
    else echo "(empty: tap \"Try demo mode\" first)"; fi
    bar "4. DATASTORE: files/datastore/vantis_settings.preferences_pb (every key in it)"
    "$ADB" exec-out run-as "$PKG" cat files/datastore/vantis_settings.preferences_pb 2>/dev/null | python3 -c '
import sys
b=sys.stdin.buffer.read()
def var(b,i):
    r=s=0
    while True:
        c=b[i]; i+=1; r|=(c&127)<<s; s+=7
        if c<128: return r,i
def fields(b):
    i=0
    while i<len(b):
        k,i=var(b,i); f,w=k>>3,k&7
        if w==0: v,i=var(b,i)
        elif w==2: n,i=var(b,i); v=b[i:i+n]; i+=n
        elif w==5: v=b[i:i+4]; i+=4
        elif w==1: v=b[i:i+8]; i+=8
        else: return
        yield f,w,v
if not b: print("(no settings saved yet)"); sys.exit()
for f,w,e in fields(b):
    key=val=None
    for g,_,x in fields(e):
        if g==1: key=x.decode()
        if g==2:
            for t,_,y in fields(x):
                val={1:lambda y:str(bool(y)),3:str,4:str,5:lambda y:repr(y.decode())}.get(t,lambda y:"?")(y)
    if key=="session" and val not in (None,"\x27\x27"): val="<session cookie, hidden>"
    print(f"   {key:22} = {val}")
print("   (no password key: the password is never stored on the phone)")
'
    exit 0 ;;
  reset)
    "$ADB" shell am force-stop "$PKG"
    "$ADB" shell pm clear "$PKG" >/dev/null
    launch; echo "Reset: Vantis is on the login screen."; exit 0 ;;
esac

# Java for Gradle (17+): Android Studio's bundled JBR, a ~/.jdks JDK, or system java.
if [ -z "${JAVA_HOME:-}" ]; then
  for j in /opt/android-studio/jbr /snap/android-studio/current/jbr /snap/android-studio/current/android-studio/jbr \
           "$HOME"/android-studio/jbr "$HOME"/.local/share/JetBrains/Toolbox/apps/*/jbr "$HOME"/.jdks/*; do
    if [ -x "$j/bin/java" ]; then export JAVA_HOME="$j"; break; fi
  done
fi
if [ -z "${JAVA_HOME:-}" ] && ! command -v java >/dev/null; then
  echo "Java is missing. Run:  sudo apt install openjdk-21-jdk   then run ./demo.sh again."; exit 1
fi

# Emulator: reuse a running one, else start the first AVD (create one if there is none).
if [ -z "$(emulator_serial)" ]; then
  AVD="$("$EMU" -list-avds 2>/dev/null | head -1)"
  if [ -z "$AVD" ]; then
    IMG="$(cd "$SDK" && ls -d system-images/*/*/x86_64 2>/dev/null | sort -V | tail -1)"
    AVDM="$SDK/cmdline-tools/latest/bin/avdmanager"
    [ -n "$IMG" ] && [ -x "$AVDM" ] || { echo "No emulator and no system image to make one. Use a USB phone with USB debugging on, then rerun."; exit 1; }
    echo "Creating emulator 'vantis' from $IMG ..."
    echo no | "$AVDM" create avd -n vantis -k "${IMG//\//;}" -d pixel_6 >/dev/null
    AVD=vantis
  fi
  echo "Starting emulator $AVD (first boot can take a minute or two) ..."
  nohup "$EMU" -avd "$AVD" -no-snapshot-save ${EMU_FLAGS:-} >/tmp/vantis-emulator.log 2>&1 &
  for _ in $(seq 1 60); do [ -n "$(emulator_serial)" ] && break; sleep 2; done
  export ANDROID_SERIAL="$(emulator_serial)"
  [ -n "$ANDROID_SERIAL" ] || { echo "Emulator did not start; see /tmp/vantis-emulator.log"; exit 1; }
  until [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
fi

echo "Building and installing Vantis on $ANDROID_SERIAL ..."
./gradlew -q installDebug
"$ADB" shell pm clear "$PKG" >/dev/null   # clean start: login screen, empty cache
launch
cat <<'EOF'

Ready: Vantis is open on the login screen.
  Demo:      tap "No tunnel? Try demo mode", then follow the script.
  Database:  ./demo.sh db      (qwen shows running = 1 after Start anyway)
  Reset:     ./demo.sh reset   (after practicing)
Never sign in to the real server in class.
EOF
