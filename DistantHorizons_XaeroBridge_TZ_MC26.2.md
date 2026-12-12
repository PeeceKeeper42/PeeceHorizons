# ТЗ: Мост Distant Horizons ↔ Xaero's Minimap (Minecraft 26.2)

## 1. Общие сведения

| Параметр | Значение |
|----------|----------|
| Игра | Minecraft Java Edition 26.2 |
| Загрузчик | Fabric (рекомендуется для прототипа; NeoForge — альтернатива) |
| Java | 21 |
| Целевые моды | Distant Horizons 3.3.3 (26.2) + Xaero's Minimap 26.2 |
| Сторона | Только клиент (серверный мод не требуется на этапе 1) |
| Лицензия нового мода | MIT (как у референса MapHorizons) |
| Архитектурный референс | [VolcanicMG/MapHorizons](https://github.com/VolcanicMG/MapHorizons) |

### Версии и артефакты

| Мод | Версия | MC | Загрузчик | Файл | Ссылка |
|-----|--------|----|-----------|------|--------|
| Distant Horizons | 3.3.3 | 26.2 | Fabric + NeoForge (joint jar) | `DistantHorizons-3.3.3-26.2-fabric-neoforge.jar` | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/distant-horizons/files/9004780) / [Modrinth](https://modrinth.com/mod/distanthorizons/version/aAow4a9f) |
| Xaero's Minimap | ~26.6.x | 26.2 | Fabric | `xaerominimap-fabric-26.2-26.6.3.jar` | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/xaeros-minimap/files/9323148) |
| Xaero's Minimap | ~26.6.x | 26.2 | NeoForge | `xaerominimap-neoforge-26.2-26.6.3.jar` | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/xaeros-minimap/files/9323145) |
| Xaero's Minimap (Stranica) | — | 26.2 | — | — | [Modrinth](https://modrinth.com/mod/xaeros-minimap) |

> **Важно:** Готового мода-моста под MC 26.2 не существует. Существующие аналоги (MapHorizons, Xaero's Minimap Distant Horizons Compat) поддерживают только Minecraft 1.21.1. Придётся писать мост под 26.2 самостоятельно, используя MapHorizons как архитектурный образец.

---

## 2. Цель

Клиентский мод, который читает кэш поверхностей/чанков из клиентской базы **Distant Horizons** и рисует этот рельеф на **Xaero's Minimap** в тех чанках, где игрок ещё не был.

Там, где игрок реально исследовал территорию, приоритет у настоящей карты Xaero — LOD не перекрывает её.

На первом этапе **без сетевого обмена с сервером** — только то, что DH уже загрузил локально на клиенте.

---

## 3. Функциональные требования (FR)

### FR-1. Чтение данных из Distant Horizons
Мод должен получать из клиентской БД DH данные о поверхности для чанков:
- блок поверхности (или его цвет/текстурный représentants),
- высоту поверхности (для затенения склонов),
- биом (опционально, для подкраски под биом).

Данные берутся **только из локального кэша DH** на клиенте. Серверные пакеты exploration не реализуются в этом этапе.

### FR-2. Фоновое чтение
Все обращения к внутренним классам DH должны выполняться **не в потоке рендеринга**, а в отдельном фоновом потоке (Executor / CompletableFuture), чтобы не вызывать лаги при отрисовке карты.

### FR-3. Отрисовка на карте Xaero
Мод должен накладывать цвет LOD/поверхности DH на чанки миникарты Xaero там, где карта пустая (чёрная/неисследованная).

### FR-4. Приоритет реальной поверхности
Если Xaero уже нарисовал чанк своими данными (игрок там был), LOD-цвет DH **не должен перекрывать** его. Реальная поверхность игрока всегда имеет приоритет.

### FR-5. Конфигурация
Минимальный конфиг на стороне клиента:
- `enabled` — вкл/выкл мод (по умолчанию `true`)
- `colorMode` — `XAERO` (цвета в стиле Xaero) или `DH` (собственные цвета DH)
- `shadeStrength` — сила затенения склонов (0.0 … 1.0, по умолчанию ~1.0)
- `paintOnlyUnexplored` — рисовать только неисследованные чанки (по умолчанию `true`)

### FR-6. Безопасность при обновлениях
Внутренности DH должны быть изолированы в отдельном классе (как `DhSource` в MapHorizons). Если обновление DH сломает внутренние классы, рисование должно отключаться gracefully, не краша игру.

---

## 4. Нефункциональные требования (NFR)

- **Стабильность:** мод не должен вызывать вылеты при отсутствии DH, при отсутствии Xaero, или при несовместимых версиях.
- **Производительность:** фоновая подгрузка и отрисовка не должны снижать FPS более чем на 5–10 % в типичной ситуации.
- **Совместимость:** работает с Xaero's Minimap (full и fair-play издания), с Xaero's World Map (если установлен — опционально).
- **Отладка:** возможность включить debug-логирование (`debugLogging = true`), выводящее в `latest.log` информацию о окрашенных регионах.

---

## 5. Архитектура

```
+----------------------+      +----------------------+      +-------------------------+
|   Minecraft Client   |      |   Distant Horizons   |      |   Xaero's Minimap       |
|  (ваш мод, Fabric)   |<---->|   (клиентская БД)    |<---->|  (рендерер чанков карты)|
+----------------------+      +----------------------+      +-------------------------+
         |                              |                              |
         | read surface (bg thread)     |                              |
         v                              v                              v
+----------------------+      +----------------------+      +-------------------------+
|   Mod Entry Point    |      |   DhSource (изоляция)|      |   XaeroMapPainter       |
|  (ModInitializer)    |      |  (reads DH cache)    |      |  (paints map chunks)    |
+----------------------+      +----------------------+      +-------------------------+
         |                              |                              |
         +------------------------------+------------------------------+
                                           |
                                           v
                                    +--------------+
                                    |   Config     |
                                    +--------------+
```

### Компоненты
1. **Mod Entry Point** — точка входа Fabric, регистрация хаков, загрузка конфига.
2. **DhSource** — изолированный класс для чтения клиентской БД DH (поверхность, биомы, высоты). Весь доступ к приватным классам DH konzentрирован здесь.
3. **XaeroMapPainter** — отвечает за окраску чанков на карте Xaero. Вызывает API подсветки чанков Xaero или использует миксины.
4. **Mixins** — миксины на классы рендерера карты Xaero (регистрация своей подсветки первой в очереди, передача текущего тайла карты, защита от перекрытия реальной поверхности).
5. **Config** — TOML/Properties конфиг на клиенте.

---

## 6. Детальное описание компонентов

### 6.1. Точка входа (Fabric ModInitializer)
- Регистрация мода при запуске клиента.
- Проверкаpresence: загружены ли DH и Xaero's Minimap. Если нет — мод пассивно waits, не крашит.
- Загрузка конфига.
- Подписка на события рендеринга карты (или регистрация через API Xaero).
- Инициализация фонового пула потоков для чтения DH.

### 6.2. DhSource (чтение БД DH)
**Что искать в jar DH 3.3.3-26.2:**
- Классы, отвечающие за клиентский кэш чанков/секторов поверхности (обычно в пакетах `distanthorizons.client`, `distanthorizons.leveldata`, `distanthorizons.world`).
- Методы для получения блока на высоте, цвета поверхности, биома по координатам чанка.

**Реализация:**
- Класс `DhSource` с методом `CompletableFuture<ChunkSurfaceData> readSurface(int chunkX, int chunkZ)`.
- `ChunkSurfaceData` — DTO с массивом цветов/высот для чанка (16×16 или по секторам DH).
- Все reflexions/прямые вызовы к DH вынесены сюда.
- Если класс не найден или метод изменился — лог `WARN`, возвращается `null`, рисование отключается для этого чанка.

### 6.3. XaeroMapPainter (отрисовка)
**Что искать в jar Xaero's Minimap 26.6.x:**
- Класс рендерера чанка на миникарте (обычно `xaero.common.map.minimap.MinimapRenderer`, `xaero.common.map.MapColor`, `xaero.common.map.MapChunk` и подобные).
- Публичное API для наложения подсветки на чанки карты (в MapHorizons используется API подсветки чанков Xaero, как у Open Parties and Claims).
- Если публичного API нет — план на миксины.

**Реализация:**
- Метод `paintChunk(int mapTileX, int mapTileZ, int chunkX, int chunkZ)`.
- Перед окраской проверяется: исследован ли чанк игроком в Xaero? Если да — пропускаем (FR-4).
- Цвет берётся из `DhSource.readSurface()`.
- Применяется `colorMode` и `shadeStrength` из конфига.

### 6.4. Миксины (требует декомпиляции Xaero)
Нужно декомпилировать `xaerominimap-fabric-26.2-26.6.3.jar` и найти:
1. Класс, управляющий списком подсветок чанков карты — вставить свою подсветку **первой** в список (как в MapHorizons).
2. Класс рендерера тайл/карты — передать текущий тайл, чтобы не перекрывать реальную поверхность игрока.

Миксины пишутся через **SpongePowered Mixin** (стандарт для Fabric). Поскольку Xaero закрыт (ARR), миксины могут ломаться с обновлениями мода — это известный риск.

### 6.5. Конфиг
Формат: Toml (через Fabric API или простой парсер).
Файл: `config/dhxaerobridge-client.toml` (или `.properties`).

```toml
enabled = true
colorMode = "XAERO"   # XAERO | DH
shadeStrength = 1.0
paintOnlyUnexplored = true
debugLogging = false
```

---

## 7. Интеграция с Distant Horizons (что именно читать)

1. Декомпилировать `DistantHorizons-3.3.3-26.2-fabric-neoforge.jar`.
2. Найти клиентский кэш блоков поверхности / чанков LOD.
3. Определить API для чтения:
   - по координатам чанка (chunk X, chunk Z),
   - возвращающий цвет и/или блок поверхности.
4. Вынести все вызовы в `DhSource`. Никогда не обращаться к классам DH напрямую из других классов мода.

> Примечание: в changelog DH 3.4.1 указано, что для MC 26.x убрана прямая отрисовка через OpenGL в.prepare к Vulkan. Под 26.2 конвейер может отличаться от 1.21.1. Если чтение поверхности через внутренние классы невозможно, альтернатива — перехват событий рендеринга DH (если такие есть) и сохранение цветов в собственном кэше мода.

---

## 8. Интеграция с Xaero's Minimap (как рисовать)

1. Декомпилировать `xaerominimap-fabric-26.2-26.6.3.jar`.
2. Проверить наличие публичного API для подсветки чанков карты (аналог `xaero.common.map.MapChunkHighlighter`).
3. Если API есть — реализовать `XaeroMapPainter` через него.
4. Если API нет — подготовить миксины на:
   - класс рендерера чанка карты,
   - класс managing список highlighters.
5. Миксины должны быть аккуратными: не изменять байт-код Xaero критично, только добавлять свою логику окраски.

> Важно: Xaero's Minimap — закрытый мод (All Rights Reserved). Мод пишется как клиентская зависимость, не распространяя код Xaero. Исходники Xaero не открыты, поэтому все имена классов методов извлекаются декомпиляцией и могут измениться с версией 26.6.x → 26.7.x.

---

## 9. Этапы разработки (マイルстоуны)

| Этап | Задача | Критерий завершения |
|------|--------|---------------------|
| 1 | Среда разработки: Fabric Loom, MC 26.2, Java 21 | Проект собирается, пустой мод запускается |
| 2 | Подключение зависимостей DH 3.3.3-26.2 и Xaero 26.2 | Оба мода видны в среде разработки |
| 3 | Декомпиляция и реверс-инжиниринг DH: найти класс чтения поверхности | Есть рабочий `DhSource.readSurface()`, возвращающий тестовые данные |
| 4 | Декомпиляция Xaero: найти класс рендерера чанка карты и API highlighter | Понятно, куда вставлять окраску |
| 5 | Реализация `XaeroMapPainter` + приоритет реальной поверхности | LOD красит только чёрные (неисследованные) чанки |
| 6 | Миксины/регистрация подсветки в Xaero | Отрисовка работает в игре без вылетов |
| 7 | Конфиг + фоновое чтение + обработка ошибок DH | Конфиг читается, ошибки DH не крашат клиент |
| 8 | Тестирование на игровом клиенте MC 26.2 | LOD visible на миникарте там, где игрок не был |

---

## 10. Критерии приёмки (Definition of Done)

- [ ] Мод устанавливается на Fabric MC 26.2 рядом с DH 3.3.3-26.2 и Xaero's Minimap 26.2.
- [ ] При отсутствии DH или Xaero мод не вызывает краш при запуске.
- [ ] На миникарте Xaero видны окрашенные чанки там, где DH загрузил поверхность, а игрок не был.
- [ ] Реально исследованные игроком чанки отображаются обычными цветами Xaero (не перекрываются LOD).
- [ ] Фоновое чтение DH не вызывает заметных микро-фризов при открытии миникарты.
- [ ] Есть конфиг с отключением мода и сменой цветового режима.
- [ ] Код выложен в репозиторий с лицензией MIT.
- [ ] В репозитории есть `README` с инструкцией по сборке и списком известных ограничений.

---

## 11. Риски и ограничения

1. **Закрытый код Xaero.** Нет исходников, миксины могут сломаться при обновлении Xaero. Нужна декомпиляция каждого релиза.
2. **Внутренности DH.** Формат кэша и классы клиента могут измениться между 3.3.3 и 3.4.x. `DhSource` придётся поддерживать.
3. **Версия MC 26.2.** В DH 3.4.1 упомянут отказ от OpenGL в пользу Vulkan для 26.4. Под 26.2 рендеринг тоже может отличаться от 1.21.1 — возможны сложности с получением цветов поверхности.
4. **Нет серверной части.** Лод, который загрузил только сервер, но не клиент, не отобразится. Это осознанное ограничение первого этапа.
5. **Fair-play edition Xaero.** На некоторых серверах запрещены моды, рисующие на миникарте данные, которых игрок не видел. LOD с карты может считаться читерством — пользователь должен сам оценить риски для своего сервера.

---

## 12. Заготовка кода (структура проекта)

### Файловая структура
```
src/main/java/com/example/dhxaerobridge/
├── DhXaeroBridge.java          # ModInitializer (точка входа)
├── config/
│   └── ModConfig.java          # Загрузка TOML/Properties
├── dh/
│   ├── DhSource.java           # Чтение БД DH (фоновый поток)
│   └── ChunkSurfaceData.java   # DTO с цветом/высотой чанка
├── xaero/
│   └── XaeroMapPainter.java    # Окраска чанков карты
└── mixin/
    └── (миксины на классы Xaero)
src/main/resources/
├── fabric.mod.json
└── config/dhxaerobridge-client.toml (пример)
```

### Пример `build.gradle` (Fabric Loom)
```groovy
plugins {
    id 'fabric-loom' version '1.6-SNAPSHOT'
    id 'maven-publish'
}

version = '1.0.0'
group = 'com.example.dhxaerobridge'

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories {
    maven { url 'https://maven.fabricmc.net/' }
    maven { url 'https://curse.maven/' }
}

dependencies {
    minecraft 'com.mojang:minecraft:26.2'
    mappings 'net.fabricmc:yarn:26.2:v2'
    modImplementation 'net.fabricmc:fabric-loader:0.16.9'
    modImplementation 'net.fabricmc.fabric-api:fabric-api:0.95.0+26.2'

    // Distant Horizons 3.3.3 для 26.2 (joint jar Fabric+NeoForge)
    modImplementation 'curse.maven:distant-horizons-508933:9004780'

    // Xaero's Minimap 26.2 (Fabric)
    modImplementation 'curse.maven:xaeros-minimap-263420:9323148'
}

processResources {
    filesMatching('fabric.mod.json') {
        expand 'version': version
    }
}
```

### Пример `fabric.mod.json`
```json
{
  "schemaVersion": 1,
  "id": "dhxaerobridge",
  "version": "${version}",
  "name": "DH <-> Xaero Bridge",
  "description": "Paints Distant Horizons LOD onto Xaero's Minimap for unexplored chunks",
  "authors": ["You"],
  "license": "MIT",
  "environment": "client",
  "entrypoints": {
    "client": ["com.example.dhxaerobridge.DhXaeroBridge"]
  },
  "depends": {
    "fabricloader": ">=0.16.9",
    "minecraft": "26.2",
    "java": ">=21",
    "fabric-api": "*"
  },
  "breaks": {},
  "conflicts": {},
  "suggests": {
    "distant-horizons": "3.3.3",
    "xaeros-minimap": "26.2"
  }
}
```

### Пример `DhSource.java` (концепт)
```java
package com.example.dhxaerobridge.dh;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DhSource {
    private static final ExecutorService BG = Executors.newSingleThreadExecutor();

    public CompletableFuture<ChunkSurfaceData> readSurface(int chunkX, int chunkZ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // TODO: прямая работа с классами DH (через рефлексию или прямую зависимость)
                // Вернуть ChunkSurfaceData или null, если данных нет
                return null;
            } catch (Throwable t) {
                DhXaeroBridge.LOGGER.warn("Failed to read DH surface for chunk {},{}", chunkX, chunkZ, t);
                return null;
            }
        }, BG);
    }

    public record ChunkSurfaceData(int[][] colors, int[][] heights) {}
}
```

---

## 13. Что передать агенту на старт

1. ЭТО ТЗ (файл `DistantHorizons_XaeroBridge_TZ_MC26.2.md`).
2. Ссылки на репозитории/файлы:
   - [VolcanicMG/MapHorizons](https://github.com/VolcanicMG/MapHorizons) — референс по архитектуре.
   - CurseForge/Modrinth страницы DH 3.3.3-26.2 и Xaero's Minimap 26.2 (см. раздел "Версии и артефакты").
3. Доступ к декомпилятору (JD-GUI / FernFlower / IntelliJ with FernFlower) для анализа jar-файлов DH и Xaero.

Если нужно — могу также составить промпт для запуска этого ТЗ в отдельной сессии, или написать первые два-три класса под Fabric.