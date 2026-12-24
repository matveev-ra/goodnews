# Good News

Самостоятельное Android-приложение для работы с участками и ведения истории посещений.
Написано на Kotlin с Jetpack Compose и Material 3. Идентификатор приложения — `com.ramzez.goodnews`.

- Многоэтажные зоны и частный сектор с отдельными участками по полю «Мой номер».
- Единый шаг зоны, добавление очередных квартир и домов и сводка последних результатов.
- Быстрые отметки, первые и повторные посещения, имя, заметки и редактирование истории.
- Локальное хранилище с ключом Android Keystore. Резервное копирование данных приложения отключено.

[Спецификация участков](docs/territories.md) и [макеты Figma](https://www.figma.com/design/G8kto9B77rAP1EozVwi0sR?node-id=32-2392).

## Сборка

Открой папку в Android Studio с Android SDK 35 и JDK 17 или 21. Для запуска нужен Android 7.0 или новее.
Сборка в Windows:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

APK появляется в `app/build/outputs/apk/debug/app-debug.apk`. Системные параметры Android SDK указываются
в локальном `local.properties` или через окружение.
