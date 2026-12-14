#!/usr/bin/env bash
# Запуск AVERON в dev-режиме (Linux/macOS). Нужны JDK 25 и Gradle 9.5.0.
cd "$(dirname "$0")" || exit 1
[ -x ./gradlew ] || gradle wrapper --gradle-version 9.5.0 || exit 1
./gradlew runClient
