# Drakebond 2.0.8
Локальная сборка для Minecraft Java 1.20.1, Forge 47.4.20 и Java 17. Установите только один JAR Drakebond, в отдельном игровом профиле. Устанавливать Dragon Mounts: Legacy не требуется. Не устанавливайте Drakebond вместе с Dragon Mounts: Legacy и его патчами. Для проверки используйте новый мир или отдельную резервную копию.

Все восемь пород используют [общую модель и отдельные текстуры](tools/dragon_art/SHARED-MODEL.md). В [Чёрном венце](docs/black-crown-r6.md) вас ждёт Мать драконов.

## Что изменилось
В бою с Матерью звучит «Пепельная корона». Громкость темы меняется ползунком «Музыка», рёв относится к звукам враждебных существ. [Партитура и сборка аудио](tools/crown_music/README.md).

Дракон с сохранённым идентификатором `drakebond:end_drake` работает на встроенной адаптации движка Dragon Mounts: Legacy 1.20.1-1.2.3-beta (526bb79), а не на анимациях Alpha 1. Встроены модели и анимации, восемь пород, три визуальных слоя для каждой породы (тело, свечение и седло), управление, камера, цели ИИ, гнездование и породные особенности. Используются исходные веса и высоты двух звуков дыхания через ресурсы самой игры. Для шагов и смерти применены другие ванильные события; звук не полностью идентичен. Мод не содержит звуковых файлов Mojang.

## В игре
* Разведение и инкубация новой кладки используют систему пород. Начать можно с ванильного драконьего яйца или с яйца нужной породы из творческого инвентаря.
* Приручите дракона подходящим кормом, установите седло взрослому или подростку и сядьте верхом. Пробел — подъём; Z — снижение; F6 — переключение полёта по направлению взгляда. Клавиши переназначаются в настройках.
* G открывает меню Drakebond. Навыки, таланты, приказы, хранилище и переход через врата оставлены из Alpha 1, а не заменены функциями оригинала.
* Для старой сущности предусмотрено чтение Alpha 1 Harness / Clutches / GrowthDuration с сохранением UUID и данных самого Drakebond. Используйте копию мира, прежде чем применять миграцию к ценным сохранениям. Старая кладка astral_egg сохранена для ранее поставленных яиц. Это не обновление мира из ветки 1.x.
* Команда для отдельного тестового мира: `/summon drakebond:end_drake ~ ~ ~ {Breed:"drakebond:end"}`.

## Сборка

Номер версии задаётся в `mod_version` в [gradle.properties](gradle.properties). Gradle подставляет его в имя JAR и метаданные Forge.

Сборка: `./gradlew clean build` или `gradlew.bat clean build` с JDK 17. Проверка структуры: `python3 src/test/verify-package.py build/libs/drakebond-2.0.8.jar`. Источники и уведомления: [INTEGRATION.md](INTEGRATION.md), [THIRD-PARTY-NOTICES.txt](src/main/resources/THIRD-PARTY-NOTICES.txt), [LICENSE](LICENSE). Документы Alpha 1 оставлены в docs как архив.

### Original Breed Atlas edition
This private visual edition adds eight original breed atlases and an original shared dissolution map. It uses exactly the accepted Alpha 2 model, UVs and Ghost wing fix; dragon logic, mechanics, sounds, hatchling scaling and animations are unchanged. Authoring and verification are documented in tools/dragon_art/README.md.
