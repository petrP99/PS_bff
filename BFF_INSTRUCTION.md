# Инструкция по запуску BFF (Backend for Frontend) + Backend API (Resource Server)

## 1. Архитектура

```
┌──────────────┐      ┌──────────────────────────┐      ┌──────────────────┐
│  Frontend    │      │  BFF (порт 9090)          │      │  Backend API     │
│  (SPA)       │ ───> │  Spring Cloud Gateway     │ ───> │  (порт 8080)     │
│              │      │  + OAuth2 Client          │      │  Resource Server │
└──────────────┘      │  (сессионные cookie)      │      │  (Stateless JWT) │
                      └──────────────────────────┘      └──────────────────┘
                               │                                  │
                               └─────────── Keycloak ─────────────┘
                                       (порт 8081)
```

## 2. Предварительные требования

- Java 17+
- Docker и Docker Compose (для Keycloak, PostgreSQL)
- Maven (или `mvnw`)

## 3. Запуск инфраструктуры (Keycloak + PostgreSQL + Kafka)

```bash
docker-compose up -d
```

Убедитесь, что Keycloak доступен на `http://localhost:8081`, а PostgreSQL — на `localhost:5432`.

> **Важно:** В Keycloak должен быть настроен Realm `psproject` с клиентом `psproject-frontend`
> (публичный клиент, Standard Flow включён, Valid Redirect URIs: `http://localhost:9090/login/oauth2/code/keycloak`).
> В токен добавлен кастомный Mapper, который передаёт `client_id` типа `Long`.

## 4. Запуск Backend API (service)

```bash
# Из корня проекта (PSproject_pt1)
./mvnw clean package -pl service -am -DskipTests
./mvnw spring-boot:run -pl service
```

Backend API будет доступен на `http://localhost:8080`.

## 5. Запуск BFF

```bash
# Из корня проекта (PSproject_pt1)
cd bff
../mvnw clean package -DskipTests
../mvnw spring-boot:run -pl .
```

Либо, если Maven установлен глобально:

```bash
cd bff
mvn spring-boot:run
```

BFF будет доступен на `http://localhost:9090`.

## 6. Проверка взаимодействия

### Шаг 1: Открыть BFF в браузере

Перейти на `http://localhost:9090` — произойдёт редирект на страницу логина Keycloak.

### Шаг 2: Авторизация в Keycloak

Ввести учётные данные пользователя из Realm `psproject`.

### Шаг 3: После успешного логина

- Если у пользователя роль `ADMIN` или `SUPER_ADMIN` → редирект на `/admin/main`
- Иначе → редирект на `/clients/home`

### Шаг 4: Проверка API через BFF

Фронтенд отправляет запросы на BFF, который проксирует их на Backend API:

```
GET http://localhost:9090/api/clients
```

BFF автоматически подставит Access Token в заголовок `Authorization: Bearer <JWT>`
и отправит запрос на `http://localhost:8080/api/clients`.

### Шаг 5: Проверка Logout

```
GET http://localhost:9090/logout
```

Произойдёт инвалидация сессии BFF и редирект на RP-Initiated Logout в Keycloak,
после чего пользователь вернётся на главную страницу BFF.

## 7. Проверка через curl

### Логин (через браузер — Authorization Code Flow)

BFF не поддерживает прямые REST-запросы без сессии. Используйте браузер или Postman
с включённым автоматическим следованием редиректов и Cookie Jar.

### Проверка API с сессией (через cookie)

После логина через браузер, откройте консоль разработчика (F12) и выполните в JavaScript:

```javascript
fetch('/api/clients', { credentials: 'include' })
  .then(res => res.json())
  .then(console.log);
```

## 8. Примечания

- **BFF порт:** `9090`
- **Backend API порт:** `8080`
- **Keycloak порт:** `8081`
- **Cookie `JSESSIONID`:** HttpOnly, SameSite=Lax, Secure=false (для HTTP локально)
- **CSRF на BFF:** включён через CookieServerCsrfTokenRepository
- **Backend API:** Stateless, принимает только JWT Bearer токены. CSRF отключён.