# ГрузЛайн – прототип системы управления междугородними автомобильными грузоперевозками

Прототип (MVP) к курсовой работе «Создание архитектуры и прототипа приложения для управления
междугородними автомобильными грузоперевозками».

**Архитектура:** микросервисы, API Gateway, MVC. **Стек:** Java 21, Spring Boot 4 (Web, Data JPA, Actuator),
Spring Cloud 2025.1 (Gateway, OpenFeign, CircuitBreaker/Resilience4j), REST API + OpenAPI, Liquibase,
PostgreSQL 18, Redis 8, клиент на HTML/CSS/JavaScript, Docker.

## Состав репозитория

| Модуль | Порт | Назначение |
|---|---|---|
| `gateway` | 8080 | API Gateway (Spring Cloud Gateway): маршрутизация, JWT, RBAC, rate limiting, Circuit Breaker, агрегация |
| `identity-service` | 8081 | пользователи, компании, автопарк, выпуск JWT (RS256), JWKS |
| `order-service` | 8082 | заявки, отклики, биржа (кэш Redis), сага назначения перевозчика |
| `trip-service` | 8083 | рейсы, диаграмма состояний, контрольные точки |
| `document-service` | 8084 | транспортные накладные и файлы |
| `notification-service` | 8085 | уведомления по доменным событиям |
| `tms-common` | – | общая библиотека: фильтры, Problem Details, Transactional Outbox |
| `tms-tools` | – | демонстрационные данные и сквозной сценарий (E2E) |
| `web` | 3000 | клиент на HTML/CSS/JS (nginx в Docker) |
| `infra` | – | инициализация PostgreSQL, конфигурация nginx |
| `postman` | – | коллекция запросов с тестами |

## Запуск на Windows

Нужен **JDK 21 или новее** (IntelliJ IDEA может скачать его сама: *File → Project Structure → SDK → Download JDK*)
и **Docker Desktop**.

1. Запустить инфраструктуру (PostgreSQL, Redis, веб-клиент):
   ```powershell
   docker compose up -d
   ```
2. Открыть папку проекта в IntelliJ IDEA (*File → Open…* → `pom.xml` → *Open as Project*).
   Дождаться загрузки зависимостей Maven.
3. Запустить конфигурацию **«Все сервисы»** (выпадающий список конфигураций справа вверху).
   Сервисы стартуют параллельно примерно за 20–40 секунд; миграции Liquibase создают таблицы автоматически.
4. Запустить конфигурацию **«Демо-данные»** – она создаст учетные записи и заявки в разных статусах.
5. Открыть в браузере **http://localhost:3000**. Учетные записи (пароль `Demo1234!`):
   `shipper@demo.ru` (грузовладелец), `carrier@demo.ru` (перевозчик), `dispatcher@demo.ru` (диспетчер),
   `admin@demo.ru` (администратор).

Без IntelliJ сервисы можно собрать и запустить из консоли: `mvnw.cmd package -DskipTests`, затем
`java -jar <модуль>\target\<модуль>-1.0.0.jar` для каждого сервиса.

## Проверка

* **Модульные тесты:** `mvnw.cmd test` (или *Maven → Lifecycle → test* в IntelliJ IDEA).
* **Сквозной сценарий:** конфигурация **«E2E-сценарий»** – проверки через API Gateway: роли, ошибки,
  биржа с поиском по расстоянию, сага, документы, события, уведомления, отзыв токена.
* **Компенсации саги:** остановить «4. Document Service», запустить «4b. Document Service (сбой накладной)»,
  затем «Сага – компенсации (при 4b)».
* **Postman:** *Import* → `postman/GruzLine.postman_collection.json` → *Run collection*.
* **Документация API (OpenAPI/Swagger UI):** http://localhost:8082/swagger-ui.html (аналогично для 8081, 8083–8085).

## Запуск в контейнерах и в Kubernetes

* **Все сервисы в Docker:** `docker compose -f docker-compose.yml -f docker-compose.apps.yml up -d --build`
  (образы собираются по `Dockerfile`, модуль задается аргументом `MODULE`).
* **Kubernetes** (Docker Desktop, *Settings → Kubernetes → Enable Kubernetes*): конфигурация
  **«7. Kubernetes: собрать образы и развернуть»** (сценарий `deploy/k8s-up.sh`) собирает образы и применяет
  манифесты из каталога `k8s` (`kubectl apply -k k8s`). Веб-клиент: http://localhost:30080.
  Демо-данные: конфигурация **«Демо-данные (Kubernetes)»**. Состояние: **«8. Kubernetes: состояние»**,
  удаление: **«9. Kubernetes: удалить»**.

## Непрерывная интеграция

Конвейер `.github/workflows/ci.yml` (GitHub Actions) при каждом изменении собирает проект и запускает модульные тесты,
поднимает все сервисы в Docker Compose и выполняет сквозной сценарий, а для ветки `main` публикует образы
в GitHub Container Registry (`ghcr.io/<владелец>/gruzline-<сервис>`).

## Полезные адреса

* веб-клиент – http://localhost:3000
* API Gateway – http://localhost:8080 (`/actuator/health`)
* PostgreSQL – `localhost:5433` (порт 5433, чтобы не конфликтовать с локально установленным PostgreSQL), пользователь `postgres` / `postgres`; базы `identity_db`, `order_db`, `trip_db`,
  `document_db`, `notification_db`
* Redis – `localhost:6379`

Остановка инфраструктуры: `docker compose down` (данные сохраняются в томах; `docker compose down -v` – с удалением).

## Проверка из консоли

Команды выполняются из корня проекта. На Windows нужен JDK 21 или новее с целевой версией Java 21.

В текущем окне PowerShell задается `JAVA_HOME` с путем к подходящему JDK. Например, на проверенном компьютере:

```powershell
$env:JAVA_HOME = 'C:\Users\rodya\.jdks\openjdk-23.0.2'
& "$env:JAVA_HOME\bin\java.exe" -version
```

На другом компьютере путь заменяется на установленный JDK. Скрипт `deploy/run-tools.ps1` также принимает `-JavaHome <каталог JDK>` и использует его для Maven и Java; версия ниже 21 отклоняется до запуска. Глобальные настройки Java не изменяются.

1. Сборка и модульные тесты: `mvnw.cmd -B verify`.
2. Контейнерная сборка и запуск:
   ```powershell
   docker compose -f docker-compose.yml -f docker-compose.apps.yml up -d --build
   docker compose -f docker-compose.yml -f docker-compose.apps.yml ps
   ```
3. До тестирования каждый из портов 8080–8085 должен возвращать HTTP 200 на `/actuator/health/readiness`.
4. Подготовка classpath и запуск сценариев:
   ```powershell
   .\mvnw.cmd -B -q -pl tms-tools -am install -DskipTests
   .\mvnw.cmd -B -q -pl tms-tools dependency:build-classpath -Dmdep.outputFile=cp.txt
   $taskClasspath = 'tms-tools\target\classes;' + (Get-Content tms-tools\cp.txt -Raw).Trim()
   java -cp $taskClasspath ru.tms.tools.DemoDataSeeder
   java -cp $taskClasspath ru.tms.tools.E2eScenario
   ```
   Для Windows те же действия доступны через `deploy/run-tools.ps1`:
   `.\deploy\run-tools.ps1 Seed`, затем `.\deploy\run-tools.ps1 E2E`.
5. Коллекция API: `npx --yes newman@6.2.1 run postman/GruzLine.postman_collection.json` (нужен Node.js).
6. Компенсации саги:
   ```powershell
   docker compose -f docker-compose.yml -f docker-compose.apps.yml -f docker-compose.saga-failure.yml up -d --no-deps document-service
   # После готовности Document Service:
   java -cp $taskClasspath ru.tms.tools.SagaFailureScenario
   # Восстановление обычного режима создания накладных:
   docker compose -f docker-compose.yml -f docker-compose.apps.yml up -d --no-deps document-service
   ```
   Вариант без ручного classpath: `.\deploy\run-tools.ps1 SagaFailure`.
7. Остановка с сохранением данных:
   `docker compose -f docker-compose.yml -f docker-compose.apps.yml down`.

В Linux classpath разделяется двоеточием: `CP="tms-tools/target/classes:$(cat tms-tools/cp.txt)"`.
Успех проверяется по коду завершения 0 и итоговой строке сценария; наличие сценария не подтверждает его успешное выполнение.

## Проверки в Kubernetes

После `deploy/k8s-up.ps1` веб-клиент доступен на `http://localhost:30080`.

1. Выполнить `.\deploy\run-tools.ps1 Seed -ApiUrl http://localhost:30080`.
2. В отдельных окнах открыть `kubectl --context docker-desktop -n gruzline port-forward service/order-service 18082:8082` и `kubectl --context docker-desktop -n gruzline port-forward service/gateway 18080:8080`.
3. Выполнить `.\deploy\run-tools.ps1 E2E -ApiUrl http://localhost:30080 -OrderUrl http://localhost:18082`.
4. Выполнить `npx --yes newman@6.2.1 run postman/GruzLine.postman_collection.json --env-var baseUrl=http://localhost:18080 --env-var orderUrl=http://localhost:18082`. Коллекция проверяет реальный JSON Actuator со статусом UP; адрес веб-клиента не заменяет прямой адрес Gateway для этого запроса.
5. Выполнить `.\deploy\k8s-check-saga.ps1`. Он включает отказ накладной, проверяет компенсации и в блоке finally возвращает Document Service в штатный режим.
6. Выполнить `.\deploy\k8s-verify.ps1`. Проверяются новые UID Order Service и PostgreSQL, прежние PVC/PV, сохранность контрольной записи и повторное чтение одной и той же заявки через API.

Сценарии ограничены локальным контекстом `docker-desktop` и namespace `gruzline`. После удаления пода Order Service его port-forward завершается; при повторном E2E или Newman это перенаправление следует запустить заново. Проверки добавляют отдельные демонстрационные записи, не удаляют PVC и не очищают существующие заявки.

## Ограничения Kubernetes MVP

1. Развертывание рассчитано на Kubernetes в Docker Desktop и локальные образы. На Windows:
   `powershell -File deploy/k8s-up.ps1`.
   Linux/Git Bash: `bash deploy/k8s-up.sh`. Контекст должен называться `docker-desktop`.
2. Namespace: `gruzline`. Все приложения имеют по одной реплике. Identity загружает ключ из
   `TMS_JWT_PRIVATE_JWK` либо файла `TMS_JWT_KEY_FILE` и создает его только при отсутствии.
   Host-сценарий сохраняет файл в `logs/host/jwt-rsa.json`; в текущих контейнерах и Kubernetes
   постоянный том для ключа не задан. После пересоздания контейнера или пода потребуется повторный вход;
   для нескольких реплик нужен постоянный общий ключ подписи.
3. PostgreSQL использует StatefulSet и PVC. Redis использует Deployment без PVC; после удаления пода
   теряются кэш, ограничения частоты и список отозванных токенов. Постоянное хранение Redis предусмотрено только в Compose.
4. Проверка восстановления пода и сохранности PostgreSQL:
   `powershell -File deploy/k8s-verify.ps1`.
   Она удаляет поды `order-service` и `postgres-0` только в локальном namespace `gruzline`,
   проверяет новый UID и сохранение контрольной записи в отдельной служебной таблице БД `postgres`.
5. `kubectl apply -k k8s` следует выполнять после создания ConfigMap `postgres-init` из `infra/postgres/init.sql`;
   сценарии развертывания выполняют этот шаг автоматически. Самостоятельный вывод `kubectl kustomize k8s`
   подтверждает обработку конфигурации и не подтверждает доступность кластера.
6. GitHub Actions не выполняет автоматический деплой. Публикация GHCR выполняется после build, E2E,
   Postman и проверки компенсаций при push в main. Состояние удаленного workflow проверяется по фактическому run в GitHub.
7. Для E2E в Kubernetes веб-адрес передается как `-ApiUrl http://localhost:30080`.
   Отдельная проверка защиты сервиса от обхода Gateway требует прямого соединения с Order Service:
   в другом окне `kubectl -n gruzline port-forward service/order-service 18082:8082`, затем
   `.\deploy\run-tools.ps1 E2E -ApiUrl http://localhost:30080 -OrderUrl http://localhost:18082`.
