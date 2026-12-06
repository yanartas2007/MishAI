это упрощенный README, здесь только о том как запустить

JDK 21
Docker Desktop
в .env в корне ключ в формате AIHIVE_API_KEY=?

docker compose up
./gradlew bootRun --args="--spring.profiles.active=dev-fake" --console=plain

если сбита кодировка в ide: chcp 65001


Переменная	Назначение	По умолчанию
LITELLM_API_KEY	ключ LiteLLM	sk-1234
AIHIVE_API_KEY	ключ провайдера (Docker Compose)	—
TELEGRAM_ENABLED	включает бота	false
TELEGRAM_BOT_TOKEN	токен от @BotFather	—
TELEGRAM_OWNER_ID	ваш numeric id (от @userinfobot)	0
MCP_ENABLED	включает MCP-клиент	false
MCP_DEMO_BASE_URL	URL демо-сервера MCP	http://127.0.0.1:8765
GITHUB_TOKEN	PAT с правами Issues (Read and write)	—
CALENDAR_FILE	путь к личному .ics	calendar.ics
EXTERNAL_CALENDAR_URL	URL фида расписания (.ics)	—
MISHAI_COLOR	always / never / auto	auto
MISHAI_ANIMATION	false отключает спиннер	true
OTEL_JAVAAGENT_PATH	путь к OTel Java Agent (опционально)	—


Модель задаётся в двух местах:

litellm_config.yaml — model_name (псевдоним) и litellm_params.model (реальный id у провайдера).

application.yml — mishai.llm.model (тот же псевдоним).