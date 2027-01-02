# Minis Photo

Галерея-инструмент для Android: офлайн-просмотр фото и видео, встроенный редактор, EXIF-инспектор, защищённое хранилище (Vault), альбомы и корзина.

- Пакет: `io.github.agaruppa.minisphoto`
- Приложение: «Minis Photo»
- Версия: 1.0.3 (versionCode 4)
- Исходники: https://github.com/agaruppa/minis-photo (ветка `minis`)
- Обратная связь и баги: https://github.com/agaruppa/minis-photo/issues
- Свой F-Droid-репозиторий: https://agaruppa.github.io/fdroid/repo
- Лицензия: Apache-2.0, см. [LICENSE](LICENSE) и [NOTICE](NOTICE)

## Откуда форк

Minis Photo — форк проекта [iris-gallery](https://github.com/MohamadOday/iris-gallery) (© MohamadOday, Apache-2.0).
Уведомление об авторских правах исходного проекта сохранено в [NOTICE](NOTICE) — этого требует лицензия Apache-2.0.

## Что внутри

- 100% офлайн: в манифесте нет разрешения `INTERNET`
- Встроенный редактор: кадрирование, поворот, отражение, перспектива, фильтры, коррекции, кисти, фигуры, текст, экспорт
- Просмотрщик высокого разрешения (RAW/DNG, AVIF, SVG, Motion Photo, Depth Photo, Ultra HDR) с EXIF/GPS-инспектором
- Видеоплеер на Media3 ExoPlayer
- Сетка с пинч-масштабом, альбомы, корзина, защищённое хранилище (Vault), поиск дубликатов
- Синхронизация палитры с Minis Launcher, светлая/тёмная/AMOLED-темы, переключение языка в приложении (14 локалей)

## Сборка и тесты

Только на Mac mini (JDK 21 + Android SDK), в песочнице не собирать.

```sh
cd ~/dev/minis/minis-photo
sh tools/test.sh
JAVA_HOME="$HOME/tools/jdk-21.0.13.1+2/Contents/Home" \
ANDROID_HOME="$HOME/tools/android-sdk" \
./gradlew --no-daemon :app:assembleRelease
```

Проверка подписи: `$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk`.

Требования: JDK 21, Android SDK 35, AGP 9.2.1, Gradle 9.4.1, minSdk 26.

## Ветки

| Ветка | Что |
|---|---|
| `minis` | наша разработка (по умолчанию для правок) |
| `main` | зеркало апстрима, только для истории форка |

## Приватность

Приложение не содержит аналитики, крэш-репортеров и телеметрии. Разрешение на сеть отсутствует в `AndroidManifest.xml`.

## Лицензия

Apache License 2.0 — полный текст в [LICENSE](LICENSE).
Права на исходный код принадлежат MohamadOday; изменения и форк — agaruppa (см. [NOTICE](NOTICE)).
