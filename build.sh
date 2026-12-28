#!/usr/bin/env bash
# Compila l'APK senza Gradle. Prima: native/build.sh per ogni abi.
# Uso: ANDROID_HOME=... KOTLIN_HOME=... ./build.sh "arm64-v8a"
set -euo pipefail
cd "$(dirname "$0")"
ABIS=${1:-arm64-v8a}
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); JAR=$ANDROID_HOME/platforms/android-36/android.jar
S=app/src/main; O=build/manual; NAME=${VERSION_NAME:-0.11.0}
rm -rf $O; mkdir -p $O/{gen,cls,dex,assets,apk}
(cd assets-src && zip -qr ../$O/assets/mosaik.zip .)
"$BT/aapt2" compile --dir $S/res -o $O/res.zip
sed 's/<manifest /<manifest package="it.koghisoft.engine" /' $S/AndroidManifest.xml > $O/AndroidManifest.xml
"$BT/aapt2" link -o $O/u.apk -I "$JAR" --manifest $O/AndroidManifest.xml --java $O/gen -A $O/assets \
  --min-sdk-version 26 --target-sdk-version 36 --version-code "${VERSION_CODE:-18}" --version-name "$NAME" $O/res.zip
SDLJ=native/src/sdl/android-project/app/src/main/java
"$KOTLIN_HOME/bin/kotlinc" $S/kotlin $S/java $O/gen $SDLJ -cp "$JAR" -jvm-target 17 -no-reflect -d $O/cls
javac -nowarn -source 17 -target 17 -cp "$JAR:$O/cls" -d $O/cls $(find $O/gen $S/java $SDLJ -name '*.java') 2>&1 | grep -A2 'error:' || true
(cd $O/cls && jar cf ../app.jar .)
java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 26 --lib "$JAR" --pg-conf app/proguard-rules.pro --output $O/dex $O/app.jar "$KOTLIN_HOME/lib/kotlin-stdlib.jar"
for a in $ABIS; do mkdir -p $O/apk/lib/$a; cp native/out/$a/*.so $O/apk/lib/$a/; done
cp $O/dex/classes.dex $O/apk/; (cd $O/apk && zip -qr ../u.apk .)
"$BT/zipalign" -f 4 $O/u.apk $O/a.apk
# La firma non sta nel repository: KS e KS_PASS indicano la propria, altrimenti se ne crea una locale per le prove.
KS=${KS:-app/test.keystore}
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass "${KS_PASS:-android}" -keypass "${KS_PASS:-android}" -alias prova -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Prova" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:${KS_PASS:-android}" --out build/koghi-emulator-engine-$NAME-${ABIS// /+}.apk $O/a.apk
rm -f build/*.idsig; ls -l build/*.apk

# Pacchetto per il Play Store: BUNDLETOOL=.../bundletool-all.jar. Esce senza firma: la mette chi pubblica, con jarsigner.
if [ -n "${BUNDLETOOL:-}" ]; then
  B=$O/aab; mkdir -p $B/{m/manifest,m/dex}
  "$BT/aapt2" link --proto-format -o $B/p.apk -I "$JAR" --manifest $O/AndroidManifest.xml -A $O/assets \
    --min-sdk-version 26 --target-sdk-version 36 --version-code "${VERSION_CODE:-18}" --version-name "$NAME" $O/res.zip
  (cd $B/m && unzip -qo ../p.apk && mv AndroidManifest.xml manifest/)
  cp $O/dex/classes.dex $B/m/dex/
  [ -d $O/apk/lib ] && cp -r $O/apk/lib $B/m/
  (cd $B/m && rm -f ../base.zip && zip -qrD ../base.zip .)
  # Le librerie devono finire su disco: il motore le apre per percorso.
  echo '{"optimizations":{"uncompressNativeLibraries":{"enabled":false},"splitsConfig":{"splitDimension":[{"value":"LANGUAGE","negate":true}]}}}' > $B/config.json
  rm -f build/*.aab
  java -jar "$BUNDLETOOL" build-bundle --modules=$B/base.zip --config=$B/config.json --output=build/koghi-emulator-engine-$NAME.aab
  ls -l build/*.aab
fi
