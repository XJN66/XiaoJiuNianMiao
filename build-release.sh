#!/bin/bash
set -e
export JAVA_HOME=/home/user/android-build/tools/jdk-17.0.13+11
export ANDROID_HOME=/home/user/android-build/tools/sdk
export PATH=$JAVA_HOME/bin:$PATH
BT=$ANDROID_HOME/build-tools/34.0.0
AJAR=$ANDROID_HOME/platforms/android-34/android.jar
ROOT=/home/user/android-build-v28
APP=$ROOT/app
OUT=$ROOT/out
rm -rf $OUT && mkdir -p $OUT/res $OUT/classes $OUT/dex $OUT/gen
echo "== 1. aapt2 compile =="
find $APP/src/main/res -type f | while read f; do $BT/aapt2 compile "$f" -o $OUT/res; done
echo "== 2. link =="
$BT/aapt2 link -o $OUT/base.apk -I "$AJAR" --manifest $APP/src/main/AndroidManifest.xml \
  -A $APP/src/main/assets --java $OUT/gen --min-sdk-version 29 --target-sdk-version 34 \
  --version-code 33 --version-name 5.0 $OUT/res/*.flat
echo "== 3. javac =="
find $APP/src/main/java $OUT/gen -name '*.java' > $OUT/srcs.txt
$JAVA_HOME/bin/javac -encoding UTF-8 -nowarn -source 11 -target 11 -classpath "$AJAR" -d $OUT/classes @$OUT/srcs.txt
echo "== 4. d8 =="
find $OUT/classes -name '*.class' > $OUT/classes.txt
$BT/d8 --min-api 29 --lib "$AJAR" --release --output $OUT/dex @$OUT/classes.txt
cd $OUT/dex && zip -q -j $OUT/base.apk classes.dex && cd $OUT
echo "== 5. zipalign =="
$BT/zipalign -f -p 4 $OUT/base.apk $OUT/aligned.apk
echo "== 6. sign =="
$BT/apksigner sign --ks $ROOT/zj3d.keystore --ks-pass pass:zj3d2026 --key-pass pass:zj3d2026 \
  --v1-signing-enabled true --v2-signing-enabled true --out $OUT/XiaoJiuNianMiao-5.0.apk $OUT/aligned.apk
echo "== 7. verify =="
$BT/apksigner verify --print-certs $OUT/XiaoJiuNianMiao-5.0.apk | head -3
$BT/aapt2 dump badging $OUT/XiaoJiuNianMiao-5.0.apk | head -4
