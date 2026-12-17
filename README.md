# Bitlab Internship — LMS Backend API

Backend-приложение для платформы онлайн-обучения (LMS), разработанное на **Spring Boot**. Проект поддерживает управление курсами, главами, уроками, ролевую авторизацию через **Keycloak (OAuth2 / JWT)** и хранение вложенных файлов к урокам в **MinIO (S3)**.

---

## 🛠 Технологический стек

- **Java** 17+
- **Spring Boot** (Web, Data JPA, Security, OAuth2 Resource Server, Validation)
- **PostgreSQL** — основная реляционная база данных
- **Liquibase** — миграции схемы БД и начальные тестовые данные
- **Keycloak** — аутентификация и управление ролями (JWT)
- **MinIO** — S3-совместимое объектное хранилище файлов
- **MapStruct** — маппинг сущностей и DTO
- **Lombok** — сокращение шаблонного кода
- **Springdoc OpenAPI (Swagger UI)** — интерактивная документация API
- **JUnit 5 / Mockito / MockMvc** — модульное и интеграционное тестирование
- **Gradle** — сборка проекта
- **Docker / Docker Compose** — контейнеризация окружения

---

## 🏗 Структура проекта

```text
src/main/java/com/bitlab/internship/
├── config/          # SecurityConfig, MinIO и OpenAPI конфигурации
├── controller/      # REST-контроллеры (Auth, Course, Chapter, Lesson, Attachment)
├── dto/             # Data Transfer Objects
├── exception/       # Глобальный обработчик ошибок (GlobalExceptionHandler)
├── mappers/         # MapStruct-мапперы
├── model/           # JPA-сущности (Course, Chapter, Lesson, Attachment)
├── repository/      # Spring Data JPA репозитории
└── service/         # Бизнес-логика и интеграции (FileService / MinIO, AttachmentService)

src/main/resources/
└── db/changelog/    # Liquibase master-файл и SQL/XML миграции
```

---

## 🔐 Роли и безопасность

Аутентификация выполняется через **JWT-токен**, выдаваемый **Keycloak**. Роли извлекаются из `realm_access.roles` и `resource_access.<client>.roles` в формате `ROLE_<NAME>`:

| Роль | Права доступа |
| :--- | :--- |
| **`ROLE_ADMIN`** | Полный доступ: регистрация пользователей, создание/обновление/удаление курсов, глав, уроков, загрузка и скачивание вложений. |
| **`ROLE_TEACHER`** | Просмотр материалов, загрузка вложений к урокам (`POST /api/attachments/upload`), скачивание вложений. |
| **`ROLE_USER`** | Просмотр курсов, глав и уроков, скачивание вложений к урокам (`GET /api/attachments/download/{id}`). |

---

## 🗄 База данных и миграции (Liquibase)

При старте приложения Liquibase автоматически применяет все изменения из `db.changelog-master.xml`:
- `t_course` — курсы
- `t_chapter` — главы (связь `ManyToOne` с `t_course`)
- `t_lesson` — уроки (связь `ManyToOne` с `t_chapter`)
- `t_attachment` — вложения уроков (`id`, `name`, `url`, `lesson_id`, `created_time`, связь `ManyToOne` с `t_lesson`)

В миграции также включены начальные тестовые данные (курсы по Java, GoLang и Python, главы и уроки).

---

## 📡 Основные API-эндпоинты

### Аутентификация (`/api/auth`)
- `POST /api/auth/login` — получение `accessToken` и `refreshToken` (доступен без авторизации)
- `POST /api/auth/refresh` — обновление токена (доступен без авторизации)
- `POST /api/auth/register` — регистрация пользователя (`ROLE_ADMIN`)
- `PUT /api/auth/update` — обновление профиля (авторизованные пользователи)

### Курсы, главы и уроки
- `GET /api/courses`, `GET /api/chapters`, `GET /api/lessons` — получение списка (поддерживается пагинация `page`, `size`, `sort`)
- `GET /api/lessons/{id}` — получение урока по ID
- `GET /api/lessons/chapter/{chapterId}` — получение уроков по ID главы
- `POST /.../create`, `PUT /.../update/{id}`, `DELETE /.../{id}` — управление сущностями (`ROLE_ADMIN`)

### Вложения к урокам (`/api/attachments`)
- `POST /api/attachments/upload?lessonId={id}` — загрузка файла (`multipart/form-data`) в MinIO и привязка к уроку (`ROLE_ADMIN`, `ROLE_TEACHER`)
- `GET /api/attachments/download/{id}` — скачивание файла по ID вложения с проверкой прав доступа к курсу (`ROLE_USER`, `ROLE_TEACHER`, `ROLE_ADMIN`)
- `GET /api/attachments/lesson/{lessonId}` — список всех вложений конкретного урока (`ROLE_USER`, `ROLE_TEACHER`, `ROLE_ADMIN`)

---

## 🚀 Запуск проекта

### 1. Предварительные требования
- Установленные **Java 17+** и **Docker / Docker Compose**
- Запущенные сервисы:
    - **PostgreSQL**
    - **Keycloak** (создан realm, клиент и роли `ADMIN`, `TEACHER`, `USER`)
    - **MinIO** (доступен по сконфигурированному URL, бакет создаётся автоматически при первой загрузке)

### 2. Настройка переменных окружения
Укажите параметры подключения в `src/main/resources/application.yml` / `application.properties` или через переменные окружения (БД, Keycloak URL/client, MinIO endpoint/accessKey/secretKey/bucket).

### 3. Сборка и запуск приложения
```bash
./gradlew bootRun
```

После запуска интерактивная документация **Swagger UI** будет доступна по адресу:
```
http://localhost:8080/swagger-ui.html
```

---

## 🧪 Тестирование

Запуск всех юнит- и веб-тестов (`FileServiceImplTest`, `AttachmentServiceImplTest`, `AttachmentControllerTest`, `AttachmentMapperTest` и др.):

```bash
./gradlew test
```

Запуск конкретного тестового класса:
```bash
./gradlew test --tests com.bitlab.internship.service.AttachmentServiceImplTest
```

---

## 📦 Работа со Swagger UI

1. Выполните `POST /api/auth/login` и скопируйте значение `accessToken` (без кавычек).
2. Нажмите **Authorize** в верхней части страницы Swagger UI и вставьте токен.
3. При необходимости загрузите файл через `POST /api/attachments/upload` с существующим `lessonId` и скачайте его через `GET /api/attachments/download/{id}`, передав `id` созданного вложения.
4. Перед повторным вызовом `/api/auth/login` после истечения токена нажмите **Authorize → Logout**, чтобы Swagger не отправлял просроченный заголовок `Authorization`.