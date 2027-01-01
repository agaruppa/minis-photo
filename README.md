# Minis Photo

Галерея-инструмент для Android: офлайн-просмотр фото и видео, пакетный редактор, EXIF-инспектор, работа с альбомами и корзиной.

- Пакет: `io.github.agaruppa.minisphoto`
- Приложение: «Minis Photo»
- Версия: 1.0.0 (versionCode 1)
- Исходники: https://github.com/agaruppa/minis-photo (ветка `minis`)
- Обратная связь и баги: https://github.com/agaruppa/minis-photo/issues
- Свой F-Droid-репозиторий: https://agaruppa.github.io/fdroid/repo
- Лицензия: Apache-2.0, см. [LICENSE](LICENSE) и [NOTICE](NOTICE)

## Откуда форк

Minis Photo — форк проекта [iris-gallery](https://github.com/MohamadOday/iris-gallery) (© MohamadOday, Apache-2.0).
Уведомление об авторских правах исходного проекта сохранено в [NOTICE](NOTICE) — этого требует лицензия Apache-2.0.

## Что внутри

- 100% офлайн: в манифесте нет разрешения `INTERNET`
- Встроенный редактор: кадрирование, поворот, отражение, коррекции, кисти, экспорт
- Просмотрщик высокого разрешения с EXIF/GPS-инспектором
- Видеоплеер на Media3 ExoPlayer
- Сетка с пинч-масштабом, альбомы, корзина, поиск дубликатов
- Material You, AMOLED-тема, переключение языка в приложении (14 локалей)

## Сборка

Только на Mac mini (JDK 21 + Android SDK), в песочнице не собирать.

```sh
cd ~/dev/minis/minis-photo
JAVA_HOME=$HOME/tools/jdk-21/Contents/Home \
ANDROID_HOME=$HOME/tools/android-sdk \
ANDROID_SDK_ROOT=$HOME/tools/android-sdk \
./gradlew --no-daemon :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.
Проверка метаданных: `$ANDROID_HOME/build-tools/<ver>/aapt2 dump badging <apk>`.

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
