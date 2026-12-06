# EVACQR Android

Приложение для автономной эвакуационной навигации: открывается по HTTPS Deep Link из QR-кода, проверяет пакет EVACQR v1.0 и рисует план этажа с готовыми маршрутами. Без сети и без сервера.

```
spec/            спецификация и контрольные векторы (из переданного архива, не изменены)
core/            чистая JVM: транспорт, парсер, CRC, валидация, модель, use case
app/             Android: Compose UI, Verified App Links
tools/           автономный прогон соответствия (без Gradle)
docs/            архитектура, настройка домена, статус
```

## Проверка ядра без Android и Gradle

```
KOTLINC=/путь/к/kotlinc tools/run_conformance.sh
```

Нужны JDK 17+ и kotlinc. Тот же набор проверок есть в `core/src/test` для `./gradlew :core:test`.

## Сборка приложения

Нужны Android SDK 35, Gradle 8.x (обёртка не включена: `gradle wrapper`), доступ к Maven/Google. Версии зависимостей в `gradle/libs.versions.toml` не проверялись сборкой. Домен: `-Pevac.host=...` (см. `docs/DOMAIN_SETUP.md`).

Статус и что проверено: `docs/STATUS.md`.
