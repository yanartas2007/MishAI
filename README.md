<div align="center">
  <img src="docs/assets/mishai-banner.svg" alt="MishAI — Personal AI Assistant" width="100%">

  **Один ассистент. Два интерфейса. Общая память.**

  ![Java](https://img.shields.io/badge/Java-21-8B5CF6?style=flat-square) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.5-22D3EE?style=flat-square) ![Gradle](https://img.shields.io/badge/Gradle-9.8.0-8B5CF6?style=flat-square) ![Docker](https://img.shields.io/badge/Docker-Compose-22D3EE?style=flat-square)
</div>

# MishAI — МИИША

Персональный ИИ-ассистент, разработанный командой на Java в рамках первого модуля курса. Мы реализовали собственный цикл агента с нативным tool calling, подключили языковые модели через LiteLLM и объединили консольный интерфейс и Telegram-бота в единую систему с общей очередью задач и памятью.

[Выполнение ТЗ](#выполнение-тз) · [Запуск](#запуск) · [Настройки](#переменные-окружения) · [Команды](#использование) · [Тестирование](#тестирование)

## Выполнение ТЗ

### 1. Ядро агента (30 баллов по ТЗ)

| Критерий | Что мы реализовали |
| --- | --- |
| Файловая система, AGENTS.md и SKILL.md | Чтение, создание и редактирование файлов в `workspace/`; иерархическое отображение каталога через `list_directory`; загрузка инструкций `AGENTS.md` и описаний навыков из `skills/*/SKILL.md`, получение полной инструкции через `load_skill`. |
| Подключение к LLM-шлюзу | `LiteLlmGatewayClient` отправляет запросы через LiteLLM Proxy. Основная модель — DeepSeek через AIHive. |
| MCP-серверы | Подключение по Streamable HTTP, регистрация инструментов из allowlist в общем `ToolRegistry`. В репозитории есть демонстрационный MCP-сервер. |
| Shell и работа с ОС | `run_shell` выполняет команды в Docker: PowerShell 7.4 для Windows, Bash для Linux/macOS. Для macOS предусмотрена ветка Bash; реальный запуск на macOS отдельно не подтверждён. |
| Пользовательский интерфейс | CLI с цветным оформлением и анимацией ожидания, Telegram с меню, кнопками, форматированием ответов и индикатором печати. |
| Context window и compaction | Подсчёт токенов через jtokkit, автоматическое сжатие истории через LLM-шлюз с сохранением последних сообщений и пар tool call / tool result. |

Цикл `AgentLoop` и реестр инструментов написаны самостоятельно, без готового агентного фреймворка. Сторонние библиотеки используются для инфраструктуры: HTTP, MCP, векторного поиска, токенизации и Telegram.

### 2. Архитектура / harness (20 баллов по ТЗ)

| Компонент | Реализация | Статус |
| --- | --- | --- |
| LLM-шлюз | LiteLLM Proxy, псевдонимы моделей, единый маршрут chat и embeddings, учёт токенов и логирование. | Частично: отдельные бюджеты не настроены. |
| Память | Контекст текущей сессии, извлечение фактов, сохранение и поиск в локальном индексе JVector. | Реализовано; долговременная память включается отдельно. |
| Интерфейсы | CLI и Telegram используют общий `AgentTaskQueue`, контекст и память. Telegram доступен одному владельцу в личном чате. | Реализовано. |
| Песочница | Shell запускается в Docker-контейнере без сети, с ограничениями CPU, RAM, процессов и времени; корневая ФС read-only, подключается `workspace/`. | Реализовано; shell выключен по умолчанию. |
| Наблюдаемость | JSON-логи Logback, `TokenUsageTracker`, команда `/stats`, опциональный OpenTelemetry Java Agent и Jaeger. | Частично: денежный дашборд не реализован. |

По умолчанию контекст ограничен 8000 оценочных токенов, compaction запускается на пороге 70%, очередь вмещает 32 задачи. `/stats` показывает usage для chat/completions с момента запуска; embeddings и денежная стоимость не учитываются. Подсчёт размера контекста является оценочным.

### 3. Функциональность ассистента (10 баллов по ТЗ)

| Навык | Возможности |
| --- | --- |
| Интернет-поиск | `web_search` через SearXNG: заголовки, ссылки и описания результатов. |
| Напоминания | Создание, просмотр, отмена и хранение разовых напоминаний; уведомления в CLI и Telegram. |
| Личный календарь | `calendar_upcoming` читает локальный ICS-файл и показывает ближайшие события. |
| Внешний календарь | `schedule_upcoming` читает ICS-расписание по настроенному HTTP(S)-URL. |
| GitHub | Просмотр Issues, создание Issue и проверка статуса Pull Request при наличии токена. |

**Дополнительно:** реализован `marketplace_search` — поиск товаров на Wildberries, Ozon и Яндекс Маркете через SearXNG. Можно выбрать одну площадку или все три; результаты содержат заголовки, описания и ссылки. Это поиск по индексу, а не прямое подключение к API магазинов: актуальность цен и наличия необходимо проверять на сайте. Интеграция с умным домом не реализована.

Календари работают на чтение; создание, редактирование, удаление и разворачивание повторяющихся событий не предусмотрены. Напоминания разовые, доставка при сбоях не гарантируется exactly-once. Статусы выше описывают реализацию в коде, а не гарантируют баллы или успешную работу всех внешних сервисов без настройки.

## Архитектура

```mermaid
flowchart TD
    CLI[CLI] --> Q[AgentTaskQueue]
    TG[Telegram] --> Q
    Q --> A[AgentLoop]
    Q --> MS[MemorySession]
    MS --> C[ContextManager]
    A <--> C
    MS <--> M[JVectorMemory]
    A --> G[LiteLLM Proxy]
    M --> G
    G --> L[DeepSeek / OpenAI]
    A --> T[ToolRegistry]
    T --> F[Файловые инструменты]
    T --> S[Docker Sandbox]
    T --> MCP[MCP-серверы]
    T --> I[Поиск / календарь / GitHub / напоминания]
```

Основной код находится в `src/main/java/com/mishai/assistant/`: `core` — цикл и контекст, `llm` — шлюз, `memory` — память, `interfaces` — CLI, Telegram и очередь, `tools` и `skills` — инструменты и инструкции, `sandbox` — изоляция, `observability` — статистика. В `examples/mcp/` расположен демонстрационный сервер, в `src/test/` — Java-тесты.

## Запуск

### Требования

- JDK 21, Docker Desktop с Linux containers (либо Docker Engine и Compose на Linux).
- Python 3 — для демонстрационного MCP-сервера и его тестов.
- Интернет при первой сборке для загрузки Gradle и зависимостей. Отдельно устанавливать Gradle не нужно: Wrapper уже в репозитории.

Все команды выполняются из корня проекта. На Windows используем PowerShell; на Linux/macOS вместо `./gradlew.bat` (или `.\gradlew.bat`) используем `./gradlew`.

### 1. Демонстрационный режим без API

```powershell
.\gradlew.bat --console=plain bootRun --args="--spring.profiles.active=dev-fake"
```

В этом режиме `FakeLlmGateway` имитирует ответы модели и вызов `echo`. Для обычного сценария не нужны Docker и API-ключи; долговременная память отключена. Для работы с настоящей нейросетью необходимо запустить приложение без профиля `dev-fake`.

### 2. Запуск с DeepSeek

Создайте `.env` на основе `.env.example`, если файла ещё нет:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Укажите ключ провайдера:

```dotenv
AIHIVE_API_KEY=<ваш ключ AIHive>
```

При использовании GPT или векторной памяти дополнительно задайте в `.env` рабочий `OPENAI_API_KEY` для соответствующих моделей.

```powershell
docker compose up -d
docker compose ps
.\gradlew.bat --console=plain bootRun
```

Docker Compose поднимает LiteLLM (`localhost:4000`), SearXNG (`localhost:8888`) и Jaeger (`localhost:16686`). Можно также использовать `docker compose up` в отдельном терминале для просмотра логов. Для остановки приложения введите `exit`, для остановки инфраструктуры — `docker compose down`.

В локальной конфигурации ключ LiteLLM по умолчанию — `sk-1234`. Если изменён `LITELLM_MASTER_KEY` в `.env`, перед запуском Java задайте такой же `LITELLM_API_KEY` в окружении. Для доступа извне стандартный ключ и текущая локальная конфигурация не подходят.

### 3. Telegram

Получите токен у `@BotFather` и числовой Telegram ID владельца. В том же терминале, из которого запускается Java, выполните:

```powershell
$env:TELEGRAM_ENABLED = 'true'
$env:TELEGRAM_BOT_TOKEN = Read-Host 'Bot token'
$env:TELEGRAM_OWNER_ID = Read-Host 'Telegram ID'
.\gradlew.bat --console=plain bootRun
```

Отправьте боту `/start`. В меню доступны новый диалог, статистика, напоминания, календарь, помощь и инструменты. Не запускайте одновременно два процесса polling с одним токеном.

### 4. Дополнительные интеграции

**MCP.** В отдельном терминале запустите `python examples/mcp/demo_server.py`. В терминале приложения задайте:

```powershell
$env:MCP_ENABLED = 'true'
$env:MCP_DEMO_BASE_URL = 'http://127.0.0.1:8765'
.\gradlew.bat --console=plain bootRun --args="--spring.profiles.active=dev-fake"
```

В CLI команда `/demo-mcp` вызывает `mcp_demo_add` и должна вернуть `MCP result: 5`. Для настоящей модели уберите `dev-fake`. Другие MCP-серверы задаются в `application.yml` через `base-url`, `endpoint` и `allowed-tools`. Подключайте только доверенные серверы: они выполняются вне песочницы агента.

**Shell и долговременная память.** Для Windows предварительно скачайте образ `docker pull mcr.microsoft.com/powershell:7.4-ubuntu-22.04`, для Linux/macOS — `docker pull bash:5.2`. Для памяти требуется embedding API (`text-embedding-3-small` в текущей конфигурации). Включить обе возможности можно одним запуском:

```powershell
.\gradlew.bat --console=plain bootRun --args="--mishai.sandbox.enabled=true --mishai.memory.enabled=true"
```

При необходимости включите только одну из них. Файловые инструменты работают внутри `workspace/` независимо от shell. Память хранится в `.mishai/memory/` и не шифруется. Не помещайте секреты и важные данные в рабочую папку агента.

**Календари и GitHub.** Личный календарь читается из `calendar.ics` либо файла, указанного через `CALENDAR_FILE`. Внешний календарь подключается через `EXTERNAL_CALENDAR_URL`, GitHub — через `GITHUB_TOKEN` (PAT с доступом к нужному репозиторию, Issues: Read/Write для создания, Pull requests: Read для просмотра PR). Без токена GitHub и URL внешнего календаря соответствующие инструменты не регистрируются.

**Трассировка.** Скачайте OpenTelemetry Java Agent, укажите путь к JAR и запустите Java при работающем Jaeger:

```powershell
$env:OTEL_JAVAAGENT_PATH = 'C:\tools\opentelemetry-javaagent.jar'
$env:OTEL_EXPORTER_OTLP_ENDPOINT = 'http://localhost:4318'
.\gradlew.bat --console=plain bootRun
```

Трассы сервиса `mishai` можно просматривать в [Jaeger UI](http://localhost:16686). Без Java Agent трассировка не включается автоматически.

## Переменные окружения

Docker Compose автоматически читает `.env`; Spring Boot не загружает его самостоятельно. Переменные для Java задавайте перед запуском через `$env:ИМЯ = 'значение'` в PowerShell или `export ИМЯ='значение'` в Bash. Не публикуйте реальные ключи и токены.

| Переменная | Назначение | По умолчанию |
| --- | --- | --- |
| `AIHIVE_API_KEY` | Ключ DeepSeek-провайдера для Docker Compose | Не задан |
| `OPENAI_API_KEY` | Ключ GPT и embeddings для Docker Compose | Не задан |
| `LITELLM_MASTER_KEY` | Ключ сервера LiteLLM | `sk-1234` (локально) |
| `LITELLM_API_KEY` | Ключ Java-клиента LiteLLM | `LITELLM_MASTER_KEY` или `sk-1234` |
| `SEARXNG_SECRET` | Секрет SearXNG | `change-me` в Compose |
| `WEB_SEARCH_URL` | Адрес SearXNG для Java | `http://localhost:8888` |
| `TELEGRAM_ENABLED` | Включить Telegram | `false` |
| `TELEGRAM_BOT_TOKEN` | Токен бота | Не задан |
| `TELEGRAM_OWNER_ID` | Числовой ID владельца | `0` |
| `MCP_ENABLED` | Включить MCP | `false` |
| `MCP_DEMO_BASE_URL` | Адрес демонстрационного MCP-сервера | `http://127.0.0.1:8765` |
| `GITHUB_TOKEN` | Токен GitHub API | Не задан |
| `CALENDAR_FILE` | Путь к личному ICS-календарю | `calendar.ics` |
| `EXTERNAL_CALENDAR_URL` | URL внешнего ICS-календаря | Не задан |
| `REMINDERS_FILE` | Файл хранения напоминаний | `.mishai/reminders.json` |
| `MISHAI_COLOR` | Режим цветов: `always`, `never`, `auto` | `auto` |
| `MISHAI_ANIMATION` | Анимация ожидания | `true` |
| `OTEL_JAVAAGENT_PATH` | Путь к OpenTelemetry Java Agent | Не задан |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | Адрес OTLP | `http://localhost:4318` |

### Смена модели

Модель задаётся в двух местах:

- `litellm_config.yaml`: `model_name` — псевдоним, `litellm_params.model` — реальный ID модели у провайдера; здесь же задаются адрес API и ссылка на переменную с ключом.
- `src/main/resources/application.yml`: `mishai.llm.model` — тот же псевдоним (по умолчанию `deepseek-flash`).

Активный файл LiteLLM — именно `litellm_config.yaml`, поскольку он подключён в `docker-compose.yml`. После изменения конфигурации пересоздайте контейнер LiteLLM (`docker compose up -d --force-recreate litellm`) и перезапустите Java. Если меняется embedding-модель или её размерность, используйте новый путь векторного индекса и соответствующую размерность в `mishai.memory`.

## Использование

| Команда | Действие |
| --- | --- |
| `/start`, `/menu`, `/help` | Меню и справка |
| `/new` | Начать новый общий диалог CLI и Telegram |
| `/stats` | Статистика вызовов и токенов |
| `/tools` | Список зарегистрированных инструментов |
| `exit` | Штатное завершение приложения в CLI (без `/`) |

Обычный текст отправляется агенту. Например, можно попросить найти информацию, создать файл в рабочей папке, установить напоминание или показать ближайшие события календаря.

Если цвета в IDE не отображаются, используйте `$env:MISHAI_COLOR = 'always'` в ANSI-совместимом терминале. Для отключения цветов установите `never`, для отключения спиннера — `$env:MISHAI_ANIMATION = 'false'`. При проблемах с кириллицей в Windows выполните `chcp 65001` перед запуском.

## Тестирование

```powershell
.\gradlew.bat clean build
python -m unittest discover -s examples/mcp -v
```

В исходниках 64 JUnit-теста; они покрывают цикл агента, контекст, память, файловые пути, песочницу, очередь, доступ Telegram, форматирование, календарь, напоминания, GitHub, поиск, MCP-адаптер и статистику. Отчёт Gradle: `build/reports/tests/test/index.html`.

Для проверки интеграций запустите настоящую модель и нужные сервисы, проверьте `/tools`, передайте факт из CLI в Telegram, выполните `/new` и перезапуск с включённой памятью, создайте и отмените тестовое напоминание, запросите календарь и поиск. Для shell проверьте обычную команду и тайм-аут, для GitHub используйте тестовый репозиторий. При отключении внешнего сервиса агент должен возвращать ошибку, а не выдумывать результат. Автоматические тесты не заменяют эти проверки.
