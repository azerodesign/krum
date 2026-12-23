#!/bin/bash
# Build manual Krum APK tanpa Gradle daemon.
# Kenapa: di VM ini Java loopback diblokir sandbox (daemon Gradle
# tidak bisa connect ke client-nya), jadi assembleDebug mustahil
# dari cell agent. Jalur ini meniru AGP secukupnya:
#   deps (build-manual/deps, dari Maven/Google via curl, deps.tsv)
#   -> aapt2 compile/link (res app + library, R app + library)
#   -> kotlinc 2.0.21 embeddable + compose compiler plugin
#   -> d8 -> zipalign -> apksigner (keystore stabil, env password)
# Pemakaian:
#   KRUM_KEYSTORE_PASSWORD=... ./build-manual.sh [output.apk]
# Versi dibaca dari app/build.gradle.kts.
set -euo pipefail
export JAVA_HOME=${JAVA_HOME:-$HOME/workspace/tools/android/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/tools/android/sdk
BT=$SDK/build-tools/34.0.0
AJAR=$SDK/platforms/android-34/android.jar
cd "$(dirname "$0")"
BM=build-manual
DEPS=$BM/deps
[ -f "$DEPS/deps.tsv" ] || { echo "deps belum ada: jalankan resolver dulu ($DEPS/deps.tsv)"; exit 1; }
[ -n "${KRUM_KEYSTORE_PASSWORD:-}" ] || { echo "KRUM_KEYSTORE_PASSWORD wajib (dari keystore.properties lokal)"; exit 1; }
KS=${KRUM_KEYSTORE_PATH:-$PWD/krum-stable.keystore}
VERSION_CODE=$(grep -oP 'versionCode = \K[0-9]+' app/build.gradle.kts)
VERSION_NAME=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
OUT=${1:-$PWD/krum-v$VERSION_NAME.apk}
echo "== Krum manual build v$VERSION_NAME ($VERSION_CODE) -> $OUT"

rm -rf $BM/gen $BM/res $BM/classes $BM/dex $BM/extracted $BM/rclasses
mkdir -p $BM/gen $BM/res $BM/classes $BM/dex $BM/extracted $BM/rclasses

# --- 1. Ekstrak AAR: classes.jar, res, manifest, jni, assets ---
python3 - <<'PYEOF'
import zipfile, pathlib, re, shutil
bm = pathlib.Path("build-manual"); deps = bm/"deps"
rows = [l.split("\t") for l in (deps/"deps.tsv").read_text().strip().splitlines()]
pkgs = []
for g, a, v, ext, fname in rows:
    if ext != "aar": continue
    z = zipfile.ZipFile(deps/fname)
    names = z.namelist()
    man = z.read("AndroidManifest.xml").decode("utf8", "replace") if "AndroidManifest.xml" in names else ""
    m = re.search(r'package="([^"]+)"', man)
    pkg = m.group(1) if m else a
    dest = bm/"extracted"/f"{a}-{v}"
    dest.mkdir(parents=True, exist_ok=True)
    (dest/"AndroidManifest.xml").write_text(man)
    (dest/"package.txt").write_text(pkg)
    if "classes.jar" in names:
        (dest/"classes.jar").write_bytes(z.read("classes.jar"))
        pkgs.append(pkg)
    for n in names:
        if n.startswith("libs/") and n.endswith(".jar"):
            (dest/pathlib.Path(n).name).write_bytes(z.read(n))
        elif n.startswith("jni/") and n.endswith(".so"):
            abi = n.split("/")[1]
            d = bm/"lib"/abi; d.mkdir(parents=True, exist_ok=True)
            (d/pathlib.Path(n).name).write_bytes(z.read(n))
        elif n.startswith("assets/") and not n.endswith("/"):
            d = bm/"assets"/pathlib.Path(n).parent.relative_to("assets")
            d.mkdir(parents=True, exist_ok=True)
            (d/pathlib.Path(n).name).write_bytes(z.read(n))
    if any(n.startswith("res/") for n in names):
        z.extractall(dest, [n for n in names if n.startswith("res/")])
(bm/"library-packages.txt").write_text(":".join(sorted(set(pkgs))))
print("library packages:", len(set(pkgs)))
PYEOF

# --- 2. Merge manifest: app + komponen library ---
python3 - <<'PYEOF'
import pathlib, re
import xml.etree.ElementTree as ET
ANDROID = "http://schemas.android.com/apk/res/android"
TOOLS = "http://schemas.android.com/tools"
ET.register_namespace("android", ANDROID)
def q(tag): return f"{{{ANDROID}}}{tag}"
app = ET.parse("app/src/main/AndroidManifest.xml")
root = app.getroot()
root.set("package", "com.azerostudio.krum")
application = root.find("application")
def existing_names(parent):
    return {(c.tag, c.get(q("name"))) for c in parent}
seen_root = existing_names(root)
seen_app = existing_names(application)
for man_path in sorted(pathlib.Path("build-manual/extracted").glob("*/AndroidManifest.xml")):
    try: lib = ET.parse(man_path).getroot()
    except Exception: continue
    for child in list(lib):
        if child.tag in ("uses-permission", "uses-feature", "queries", "permission"):
            key = (child.tag, child.get(q("name")))
            if key not in seen_root:
                root.insert(0, child); seen_root.add(key)
        elif child.tag == "application":
            # appComponentFactory library (CoreComponentFactory) bila
            # app tidak menetapkannya sendiri. extractNativeLibs
            # SENGAJA tidak disalin: .so di zip manual terkompresi.
            acf = child.get(q("appComponentFactory"))
            if acf and not application.get(q("appComponentFactory")):
                application.set(q("appComponentFactory"), acf)
            for comp in list(child):
                if comp.tag not in ("activity", "activity-alias", "service", "receiver", "provider", "meta-data"):
                    continue
                key = (comp.tag, comp.get(q("name")))
                if key in seen_app:
                    # Provider sama dari banyak library (mis.
                    # androidx.startup.InitializationProvider): gabung
                    # meta-data anaknya, jangan buang. Tanpa ini
                    # ProcessLifecycleInitializer/ProfileInstaller
                    # hilang dari manifest (bug build manual v1.8.0).
                    existing = next(c for c in application
                                    if (c.tag, c.get(q("name"))) == key)
                    have = {(m.tag, m.get(q("name"))) for m in existing}
                    for m in list(comp):
                        if (m.tag, m.get(q("name"))) not in have:
                            existing.append(m)
                    continue
                application.append(comp); seen_app.add(key)
# Bersihkan atribut tools: dan placeholder applicationId
xml = ET.tostring(root, encoding="unicode")
xml = xml.replace("${applicationId}", "com.azerostudio.krum")
xml = xml.replace(f'xmlns:ns1="{TOOLS}"', f'xmlns:tools="{TOOLS}"').replace("ns1:", "tools:")
if "tools:" in xml and "xmlns:tools" not in xml:
    xml = xml.replace("<manifest ", f'<manifest xmlns:tools="{TOOLS}" ', 1)
pathlib.Path("build-manual/AndroidManifest.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n' + xml)
print("manifest merged")
PYEOF

# --- 3. aapt2 compile + link resources ---
$BT/aapt2 compile --dir app/src/main/res -o $BM/res/app.zip
RES_ZIPS="$BM/res/app.zip"
for d in $BM/extracted/*/res; do
  [ -d "$d" ] || continue
  name=$(basename "$(dirname "$d")")
  if $BT/aapt2 compile --dir "$d" -o "$BM/res/$name.zip" 2>$BM/res/$name.err; then
    RES_ZIPS="$RES_ZIPS $BM/res/$name.zip"
  else
    echo "WARN aapt2 compile gagal: $name"; cat $BM/res/$name.err
  fi
done
EXTRA_PKGS=$(cat $BM/library-packages.txt)
$BT/aapt2 link -o $BM/base.apk -I $AJAR \
  --manifest $BM/AndroidManifest.xml \
  --java $BM/gen --extra-packages "$EXTRA_PKGS" \
  --auto-add-overlay \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  $RES_ZIPS
echo "aapt2 link OK"

# --- 4. Classpath ---
CP="$AJAR"
for row in $(cat $DEPS/deps.tsv); do :; done
while IFS=$'\t' read -r g a v ext fname; do
  # collection-ktx: class-nya sudah pindah ke collection-jvm (duplikat)
  [ "$a" = "collection-ktx" ] && continue
  if [ "$ext" = "jar" ]; then
    CP="$CP:$DEPS/$fname"
  elif [ -f "$BM/extracted/$a-$v/classes.jar" ]; then
    CP="$CP:$BM/extracted/$a-$v/classes.jar"
    for extra in $BM/extracted/$a-$v/*.jar; do
      [ "$extra" = "$BM/extracted/$a-$v/classes.jar" ] || CP="$CP:$extra"
    done
  fi
done < $DEPS/deps.tsv

# R.java (app + library) -> class
find $BM/gen -name '*.java' > $BM/r-sources.txt
javac -cp $AJAR -d $BM/rclasses @$BM/r-sources.txt
echo "R classes: $(find $BM/rclasses -name '*.class' | wc -l)"

# --- 5. Kotlin + Compose compiler ---
KEMB=$DEPS/kotlin-compiler-embeddable-2.0.21.jar
COMPOSE_PLUGIN=$DEPS/kotlin-compose-compiler-plugin-embeddable-2.0.21.jar
find app/src/main/java -name '*.kt' > $BM/kotlin-sources.txt
java -Xmx1536m -cp "$KEMB:$DEPS/kotlin-stdlib-2.0.21.jar:$DEPS/trove4j-1.0.20200330.jar:$DEPS/annotations-23.0.0.jar:$DEPS/kotlinx-coroutines-core-jvm-1.7.3.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 \
  -Xplugin="$COMPOSE_PLUGIN" \
  -cp "$CP:$BM/rclasses" \
  -d $BM/classes @$BM/kotlin-sources.txt
echo "kotlinc OK: $(find $BM/classes -name '*.class' | wc -l) app classes"

# --- 6. d8 dex (app + R + semua library) ---
DEX_INPUTS=""
while IFS=$'\t' read -r g a v ext fname; do
  [ "$a" = "collection-ktx" ] && continue
  if [ "$ext" = "jar" ]; then
    DEX_INPUTS="$DEX_INPUTS $DEPS/$fname"
  elif [ -f "$BM/extracted/$a-$v/classes.jar" ]; then
    DEX_INPUTS="$DEX_INPUTS $BM/extracted/$a-$v/classes.jar"
    for extra in $BM/extracted/$a-$v/*.jar; do
      [ "$extra" = "$BM/extracted/$a-$v/classes.jar" ] || DEX_INPUTS="$DEX_INPUTS $extra"
    done
  fi
done < $DEPS/deps.tsv
# shellcheck disable=SC2086
$BT/d8 --lib $AJAR --min-api 26 --output $BM/dex \
  $(find $BM/classes $BM/rclasses -name '*.class') $DEX_INPUTS
echo "d8 OK: $(ls $BM/dex)"

# --- 7. Paket + align + sign stabil ---
# Resource non-class dari jar deps yang Gradle ikutkan tapi d8 tidak:
# META-INF/services/* (coroutines MainDispatcherFactory +
# CoroutineExceptionHandler), kotlin/*.kotlin_builtins, DebugProbesKt.bin.
# Build manual v1.8.0 kehilangan semuanya.
python3 - <<'PYEOF'
import zipfile, pathlib, shutil
bm = pathlib.Path("build-manual"); deps = bm/"deps"; pack = bm/"pack"
if pack.exists(): shutil.rmtree(pack)
pack.mkdir(parents=True)
rows = [l.split("\t") for l in (deps/"deps.tsv").read_text().strip().splitlines()]
jars = []
for g, a, v, ext, fname in rows:
    if ext == "jar": jars.append(deps/fname)
    elif (bm/"extracted"/f"{a}-{v}"/"classes.jar").exists():
        jars.append(bm/"extracted"/f"{a}-{v}"/"classes.jar")
seen = {}
for jar in jars:
    try: z = zipfile.ZipFile(jar)
    except Exception: continue
    for n in z.namelist():
        if n.endswith("/"): continue
        if n.startswith("META-INF/services/") or n.endswith(".kotlin_builtins") or n == "DebugProbesKt.bin":
            data = z.read(n)
            if n in seen and seen[n] != data:
                # gabung baris service dari banyak jar, tanpa duplikat
                lines = seen[n].decode("utf8", "replace").splitlines()
                for line in data.decode("utf8", "replace").splitlines():
                    if line.strip() and line not in lines: lines.append(line)
                data = ("\n".join(lines) + "\n").encode()
            seen[n] = data
for n, data in seen.items():
    dest = pack/n; dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(data)
print("packaged resources:", sorted(seen))
PYEOF
cp $BM/base.apk $BM/unsigned.apk
(cd $BM && zip -q -j unsigned.apk dex/*.dex)
if [ -d $BM/pack ] && [ -n "$(find $BM/pack -type f)" ]; then (cd $BM/pack && zip -q -r ../unsigned.apk .); fi
if [ -d $BM/lib ]; then (cd $BM && zip -q -r unsigned.apk lib); fi
if [ -d $BM/assets ] && [ -n "$(find $BM/assets -type f)" ]; then (cd $BM && zip -q -r unsigned.apk assets); fi
$BT/zipalign -f 4 $BM/unsigned.apk $BM/aligned.apk
$BT/apksigner sign --ks "$KS" --ks-key-alias krum \
  --ks-pass env:KRUM_KEYSTORE_PASSWORD --key-pass env:KRUM_KEYSTORE_PASSWORD \
  --out "$OUT" $BM/aligned.apk
$BT/apksigner verify --verbose --print-certs "$OUT" | head -n 12
$BT/aapt dump badging "$OUT" | head -n 4
ls -la "$OUT"
