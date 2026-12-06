# Настройка домена и Verified App Links

**Зависимости, которых нет в репозитории:** боевой домен с HTTPS-сертификатом, подписывающий ключ приложения (SHA-256 отпечаток), физическое Android-устройство. В gradle.properties домена нет; по умолчанию в сборке `evacqr.byethost6.com`. Заглушка `evac.example.com` непригодна: App Links на нём не проверятся.

## 1. Домен приложения

Собирайте с боевым доменом (он попадает в `intent-filter` и в проверку ссылок):

```
./gradlew :app:assembleRelease -Pevac.host=evac.вашдомен.ru
```

Тот же домен нужно передавать генератору (`-domain`), иначе ссылки не совпадут с приложением.

## 2. `/.well-known/assetlinks.json`

Файл отдаётся по `https://<домен>/.well-known/assetlinks.json`, статус 200, без редиректов, `Content-Type: application/json`. Он только связывает приложение с доменом и **не содержит данных планов**.

```json
[{
  "relation": ["delegate_permission/common.handle_all_urls"],
  "target": {
    "namespace": "android_app",
    "package_name": "com.evacqr.android",
    "sha256_cert_fingerprints": ["AA:BB:...:ЗАМЕНИТЬ_НА_ОТПЕЧАТОК_РЕЛИЗНОГО_КЛЮЧА"]
  }
}]
```

Отпечаток: `keytool -list -v -keystore release.jks` (SHA256). Если используется Play App Signing, нужен отпечаток **ключа загрузки Google**, а не вашего.

## 3. Первичная проверка требует интернета

Android проверяет домен при установке приложения (и периодически позже), поэтому телефон должен быть в сети **хотя бы один раз после установки**. Дальше открытие ссылок и работа приложения не требуют сети. Если проверка не прошла, ссылка откроется в браузере или в окне выбора приложения.

## 4. Проверка на устройстве

```
adb shell pm get-app-links com.evacqr.android          # состояние: verified / none
adb shell pm verify-app-links --re-verify com.evacqr.android
adb shell am start -a android.intent.action.VIEW -d "https://<домен>/q?d=..." com.evacqr.android
```

Последняя команда с явным пакетом открывает приложение и без проверки домена: так можно испытать разбор данных. Она **не доказывает** сценарий со стандартной камерой.

Различия производителей (диалог «Открыть в…», поведение камеры, ручная настройка «Открывать по умолчанию») нужно проверять на реальных устройствах; в этом репозитории такие испытания не проводились.

## 5. Подпись release-сборки

1. Скопируйте `keystore.properties.example` в `keystore.properties` и заполните пути и пароли (файл не попадает в репозиторий).
2. Сборка: `./gradlew :app:assembleRelease` (домен по умолчанию `evacqr.byethost6.com`, переопределяется `-Pevac.host=...`).
3. Результат: `app/build/outputs/apk/release/app-release.apk`. Без `keystore.properties` APK получится неподписанным.
4. Отпечаток ключа `evacqr` (SHA-256) уже внесён в `docs/server/.well-known/assetlinks.json`. Для отладочной сборки добавьте в массив ещё отпечаток debug-ключа.
