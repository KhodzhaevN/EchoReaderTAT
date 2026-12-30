#!/usr/bin/env bash
# Правила («Читать», перевод и субтитры, каталог) и сборка для телефона (GitHub Actions). Если правило нарушено, сборки не будет.
# Если не получилась именно быстрая сборка (phone), собирается обычная (debug): обновление всё равно выйдет,
# а причина останется в журнале.
set -uo pipefail

build() { ./gradlew "test$1UnitTest" --tests 'com.brahmadeo.supertonic.tts.read.*' --tests 'com.brahmadeo.supertonic.tts.bi.*' --tests 'com.brahmadeo.supertonic.tts.catalog.*' "assemble$1" --stacktrace; }

kind=phone
if ! build Phone; then
  echo "::warning::Быстрая сборка не получилась, собираю обычную"
  kind=debug
  build Debug || exit 1
fi
mkdir -p out
cp "app/build/outputs/apk/$kind/app-arm64-v8a-$kind.apk" out/EchoReaderTAT-arm64-v8a.apk || exit 1
cp "app/build/outputs/apk/$kind/app-x86_64-$kind.apk" out/EchoReaderTAT-x86_64.apk || true      # только для эмулятора
ls -la out
echo "Собрано: $kind"
