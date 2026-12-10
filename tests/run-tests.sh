#!/usr/bin/env bash
# 순수 로직 JVM 테스트 하네스.
#
# 안드로이드에 의존하지 않는 파일만 Kotlin 컴파일러(2.0.20, Gradle 캐시)로 컴파일해 실행한다.
#   app/src/main/java/com/linkdeck/app/data/MiniJson.kt
#   app/src/main/java/com/linkdeck/app/data/YouTubeParsing.kt
#   app/src/main/java/com/linkdeck/app/data/PlaylistRss.kt
#   app/src/main/java/com/linkdeck/app/data/UrlUtils.kt
#   app/src/main/java/com/linkdeck/app/data/Link.kt
#   app/src/main/java/com/linkdeck/app/data/LinkMarks.kt
#   app/src/main/java/com/linkdeck/app/data/SearchQuery.kt
#   app/src/main/java/com/linkdeck/app/data/MetadataHeuristics.kt
#   app/src/main/java/com/linkdeck/app/data/TxtParser.kt
#   app/src/main/java/com/linkdeck/app/data/BackupJson.kt
#   app/src/main/java/com/linkdeck/app/data/BackupFormat.kt
#   app/src/main/java/com/linkdeck/app/data/UrlMigration.kt
#   app/src/main/java/com/linkdeck/app/data/SchemaUpgrade.kt
#   app/src/main/java/com/linkdeck/app/data/PlaylistLibrary.kt
#   app/src/main/java/com/linkdeck/app/data/UrlCanonical.kt
#   app/src/main/java/com/linkdeck/app/data/FullReview.kt
#   app/src/main/java/com/linkdeck/app/data/ErrorReport.kt
#   app/src/main/java/com/linkdeck/app/data/PasteLinks.kt
#   app/src/main/java/com/linkdeck/app/data/ThumbnailKey.kt
#   tests/Harness.kt
#
# 사용법: ./tests/run-tests.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLCHAIN="${TOOLCHAIN:-/workspace/.toolchain}"
JAVA="$TOOLCHAIN/jdk-17.0.21.1+2/bin/java"
GRADLE_HOME="${GRADLE_USER_HOME:-/workspace/.gradle-home}"
CACHE="$GRADLE_HOME/caches/modules-2/files-2.1/org.jetbrains.kotlin"

KOTLINC_JAR="$(find "$CACHE/kotlin-compiler-embeddable" -name 'kotlin-compiler-embeddable-*.jar' | sort | head -1)"
STDLIB_JAR="$(find "$CACHE/kotlin-stdlib" -name 'kotlin-stdlib-2*.jar' | sort | head -1)"
COROUTINES_JAR="$(find "$GRADLE_HOME/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm" -name 'kotlinx-coroutines-core-jvm-1.8.1.jar' | head -1)"
ANNOTATIONS_JAR="$(find "$GRADLE_HOME/caches/modules-2/files-2.1/org.jetbrains/annotations" -name 'annotations-13.0.jar' | head -1)"
TROVE_JAR="$(find "$GRADLE_HOME/caches/modules-2/files-2.1/org.jetbrains.intellij.deps/trove4j" -name 'trove4j-*.jar' | head -1)"
SCRIPT_JAR="$(find "$CACHE/kotlin-script-runtime" -name 'kotlin-script-runtime-2*.jar' | head -1)"

if [ -z "$KOTLINC_JAR" ] || [ -z "$STDLIB_JAR" ]; then
  echo "Kotlin compiler/stdlib jar 를 찾지 못했어요. GRADLE_USER_HOME 을 확인하세요." >&2
  exit 1
fi

OUT="$ROOT/tests/build"
rm -rf "$OUT"
mkdir -p "$OUT"

"$JAVA" -cp "$KOTLINC_JAR:$STDLIB_JAR:$COROUTINES_JAR:$ANNOTATIONS_JAR:$TROVE_JAR:$SCRIPT_JAR" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect \
  -classpath "$STDLIB_JAR" \
  -d "$OUT" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/MiniJson.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/YouTubeParsing.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/UrlUtils.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/Link.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/LinkMarks.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/SearchQuery.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/MetadataHeuristics.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/TxtParser.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/BackupJson.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/BackupFormat.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/UrlMigration.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/SchemaUpgrade.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/PlaylistLibrary.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/UrlCanonical.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/FullReview.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/PlaylistRss.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/ErrorReport.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/PasteLinks.kt" \
  "$ROOT/app/src/main/java/com/linkdeck/app/data/ThumbnailKey.kt" \
  "$ROOT/tests/Harness.kt"

"$JAVA" -cp "$OUT:$STDLIB_JAR" com.linkdeck.app.data.HarnessKt
