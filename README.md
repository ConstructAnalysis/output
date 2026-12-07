# Output Service

Микросервис выдачи результатов проекта Analysis. Он получает результаты анализа и прогнозирования от Python-сервиса через RabbitMQ, сохраняет их в PostgreSQL и предоставляет API для получения результата по `requestId`.

Результаты связаны с пользователем по `userId`, извлечённому из JWT. Секрет `JWT_SECRET` должен совпадать с секретом, используемым модулем Auth.

## Стек

- Java 17
- Spring Boot 3.4.3: Web, Data JPA, AMQP, Security
- PostgreSQL
- Liquibase
- RabbitMQ
- JWT (JJWT 0.11.5)
- Gradle
- Springdoc OpenAPI / Swagger UI

## Запуск локально через Gradle

Для запуска необходимы Java 17, PostgreSQL и RabbitMQ. По умолчанию приложение подключается к PostgreSQL на `localhost:5432` и RabbitMQ на `rabbitmq:5672`.

Создайте базу `output_analysis_db` в PostgreSQL. Если брокер запущен локально на компьютере, задайте `RABBITMQ_HOST=localhost`: значение `rabbitmq` по умолчанию рассчитано на окружение, где брокер доступен по такому сетевому имени.

Из каталога `output` запустите приложение:

```bash
./gradlew bootRun
```

В Windows используйте:

```bat
gradlew.bat bootRun
```

При старте Liquibase применит миграции, а сервис объявит в RabbitMQ очередь результатов и bindings. Приложение будет доступно на `http://localhost:8080`.

## Переменные окружения

Если переменная не задана, используется значение по умолчанию из `application.properties`.

| Переменная | Значение по умолчанию | Назначение |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/output_analysis_db` | JDBC URL PostgreSQL |
| `DB_USERNAME` | `postgres` | Пользователь PostgreSQL |
| `DB_PASSWORD` | `root` | Пароль PostgreSQL |
| `RABBITMQ_HOST` | `rabbitmq` | Хост RabbitMQ |
| `RABBITMQ_PORT` | `5672` | Порт RabbitMQ |
| `RABBITMQ_USERNAME` | `guest` | Пользователь RabbitMQ |
| `RABBITMQ_PASSWORD` | `guest` | Пароль RabbitMQ |
| `RABBITMQ_RESULT_EXCHANGE` | `results.exchange` | Exchange для результатов |
| `RABBITMQ_QUEUE_RESULTS` | `results.queue` | Очередь результатов |
| `RABBITMQ_ROUTING-KEY_ANALYSIS` | `analysis.result.key` | Routing key результата анализа |
| `RABBITMQ_ROUTING-KEY_PREDICT` | `predict.result.key` | Routing key результата прогнозирования |
| `JWT_SECRET` | `myDefaultSecretKeyForLocalTests1234567890` | Секрет проверки JWT |

Пример настройки для локального запуска в Linux или macOS:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/output_analysis_db
export DB_USERNAME=postgres
export DB_PASSWORD=root

export RABBITMQ_HOST=localhost
export RABBITMQ_PORT=5672
export RABBITMQ_USERNAME=guest
export RABBITMQ_PASSWORD=guest

export JWT_SECRET='replace-with-the-same-secret-used-by-auth'

./gradlew bootRun
```

Для production задайте собственный `JWT_SECRET` и надёжные пароли для PostgreSQL и RabbitMQ. Не используйте локальные значения по умолчанию.

> В текущем `application.properties` имена переменных routing key содержат дефис: `RABBITMQ_ROUTING-KEY_ANALYSIS` и `RABBITMQ_ROUTING-KEY_PREDICT`. Некоторые платформы не позволяют задавать переменные окружения с дефисом. Если нужно переопределять эти значения через окружение, замените дефисы на подчёркивания и в placeholders конфигурации, и в именах переменных.

> Если удалённый RabbitMQ требует TLS, настройте SSL-параметры Spring AMQP, например через `SPRING_RABBITMQ_SSL_ENABLED=true`, и используйте host, port, учетные данные и virtual host из настроек брокера.

## API

Базовый путь: `/api/results`.

### Получить результат

`GET /api/results/{requestId}`

`requestId` — UUID, который возвращается модулями Input при запуске анализа или прогнозирования.

Для запроса передавайте JWT:

```http
Authorization: Bearer <jwt>
```

Сервис ищет результат по `requestId` и идентификатору пользователя из JWT. Если результат найден, возвращается `200 OK` и объект со статусом, типом запроса и данными результата:

```json
{
  "status": "COMPLETED",
  "requestType": "PREDICTION",
  "resultData": {
    "example": "result"
  }
}
```

Возможные статусы: `PROCESSING`, `COMPLETED`, `ERROR`. Типы запроса: `ANALYSIS`, `PREDICTION`, `ERROR`.

Если результат с таким `requestId` для текущего пользователя не найден, возвращается `404 Not Found`.

## RabbitMQ

Output читает сообщения из очереди `results.queue`. При запуске сервис объявляет очередь, exchange `results.exchange` и два binding:

- `analysis.result.key` — результаты анализа;
- `predict.result.key` — результаты прогнозирования.

Эти значения должны совпадать с exchange и routing keys, используемыми Python-сервисом при публикации результатов. Очередь является durable.

## Документация API

Swagger UI доступен по адресу:

`http://localhost:8080/swagger-ui/index.html`

OpenAPI-документ:

`http://localhost:8080/v3/api-docs`

## Запуск тестов

Из каталога `output` запустите все тесты модуля:

```bash
./gradlew test
```

Чтобы сначала очистить результаты предыдущей сборки:

```bash
./gradlew clean test
```

В Windows используйте:

```bat
gradlew.bat test
```

Текущий тест `@SpringBootTest` поднимает контекст приложения, поэтому PostgreSQL и RabbitMQ должны быть запущены и доступны с параметрами, заданными в `application.properties` или переменными окружения.

## Docker

В модуле есть `Dockerfile` для сборки образа приложения. Dockerfile сам по себе не запускает PostgreSQL или RabbitMQ: перед запуском контейнера настройте адреса доступных базы данных и брокера через переменные окружения.

Из каталога `output` соберите образ:

```bash
docker build -t output-service .
```

Запустите контейнер, передав адреса зависимостей, доступные из контейнера:

```bash
docker run --rm \
  -p 8080:8080 \
  -e DB_URL='jdbc:postgresql://<postgres-host>:5432/output_analysis_db' \
  -e DB_USERNAME='postgres' \
  -e DB_PASSWORD='<database-password>' \
  -e RABBITMQ_HOST='<rabbitmq-host>' \
  -e RABBITMQ_PORT='5672' \
  -e RABBITMQ_USERNAME='<rabbitmq-username>' \
  -e RABBITMQ_PASSWORD='<rabbitmq-password>' \
  -e JWT_SECRET='<same-secret-as-auth>' \
  output-service
```

Замените значения в угловых скобках на реальные адреса и секреты. `localhost` внутри контейнера указывает на сам контейнер, а не на компьютер, где он запущен.

Dockerfile собирает приложение с `-x test`, поэтому тесты выполняются отдельно командой `./gradlew test`.