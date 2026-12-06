# CLI

`evacqr help` печатает актуальную справку. Коды завершения: 0 успех, 1 ошибка данных или проверки, 2 неверное использование.

| Команда | Назначение |
|---|---|
| `project create -o FILE -name NAME` | создать проект |
| `project rename -p FILE -name NAME` | изменить название |
| `project validate -p FILE [-v]` | проверить весь проект |
| `floor add -p FILE -id N -label L [-grid 6\|7\|8] [-scale CM] [-orientation 0..7]` | добавить этаж |
| `floor validate -p FILE -floor N [-v]` | проверить этаж |
| `route approve -p FILE -floor N (-route ID \| -all) -by "ФИО" [-date YYYY-MM-DD]` | утвердить маршруты |
| `encode -p FILE -floor N (-qr ID -o OUT.bin \| -all -outdir DIR) [-compress] [-allow-unapproved] [-v]` | собрать бинарный пакет |
| `decode -i FILE.bin [-json \| -canon]` | разобрать пакет |
| `inspect -i FILE.bin [-hex]` | сводка |
| `verify -i FILE.bin` | проверка структуры и CRC |
| `qr generate -p FILE -floor N (-qr ID -o BASE \| -all -outdir DIR) [-format png\|svg\|both] [-domain D] [-path P] [-config F] [-ec L\|M\|Q\|H] [-module PX] [-caption T \| -no-caption] [-compress] [-allow-unapproved] [-max-version N] [-v]` | создать QR |
| `qr inspect -i FILE.png [-domain D -path P]` | прочитать QR и разобрать пакет |
| `qr capacity -i FILE.bin [...]` | минимальная версия QR по уровням |
| `link build -i FILE.bin [...]` / `link parse -url URL` | ссылка и обратно |

Конфигурация (`-config`): JSON с полями `domain`, `path`, `ec_level`, `module_px`, `max_version`; приоритет: значения по умолчанию, файл, флаги.

## Сборка

```
go build -mod=vendor -o evacqr ./cmd/evacqr     # сеть не нужна, зависимости в vendor/
go run -mod=vendor ./cmd/mkvectors              # пересоздать векторы и docs/TEST_VECTORS.md
```

Kotlin (проверка соответствия, не Android-приложение):
```
kotlinc kotlin/Evacqr.kt kotlin/Main.kt -include-runtime -d evacqr-kt.jar
java -jar evacqr-kt.jar examples/V06-all.bin
```
Проверено с kotlinc 1.3.31 и OpenJDK 21.
