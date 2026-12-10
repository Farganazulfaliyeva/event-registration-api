# Event Registration API

Tədbirlərə qeydiyyat üçün sadə REST API. Tədbir yaratmaq, iştirakçını qeydiyyata almaq və tədbir haqqında məlumat (qeydiyyat sayı, boş yerlər) əldə etmək mümkündür.

## Texnologiyalar

- Java 25+
- Spring Boot 4 (Web, Data JPA, Validation)
- PostgreSQL 16
- Docker Compose
- JUnit 5 + Testcontainers

## İşə salma

**Tələblər:** Java 17+ və Docker.

1. Repo-nu klonlayın:
   ```bash
   git clone https://github.com/<username>/event-registration-api.git
   cd event-registration-api
   ```
2. PostgreSQL-i işə salın:
   ```bash
   docker compose up -d
   ```
3. Tətbiqi işə salın:
   ```bash
   ./mvnw spring-boot:run
   ```
   Windows üçün: `mvnw.cmd spring-boot:run`

API `http://localhost:8080` ünvanında işləyir. Cədvəllər tətbiq ilk dəfə başlayanda avtomatik yaradılır.

## Testlər

Testlər Testcontainers vasitəsilə ayrıca PostgreSQL konteyneri qaldırır, ona görə Docker işləməlidir:

```bash
./mvnw test
```

Testlər eyni anda gələn sorğular zamanı tutumun aşılmadığını və eyni e-poçtla təkrar qeydiyyatın mümkün olmadığını yoxlayır.

## Endpoint-lər

### 1. Tədbir yaratmaq — `POST /events`

```bash
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"name":"Java Meetup","date":"2027-03-15T18:00:00","capacity":100}'
```

Cavab — `201 Created`:
```json
{
  "id": 1,
  "name": "Java Meetup",
  "date": "2027-03-15T18:00:00",
  "capacity": 100,
  "registeredCount": 0,
  "availableSeats": 100
}
```

### 2. Qeydiyyat — `POST /events/{id}/registrations`

```bash
curl -X POST http://localhost:8080/events/1/registrations \
  -H "Content-Type: application/json" \
  -d '{"name":"Fargana","email":"fargana@example.com"}'
```

Cavab — `201 Created`:
```json
{
  "id": 1,
  "eventId": 1,
  "name": "Fargana",
  "email": "fargana@example.com"
}
```

### 3. Tədbir məlumatı — `GET /events/{id}`

```bash
curl http://localhost:8080/events/1
```

Cavab — `200 OK`:
```json
{
  "id": 1,
  "name": "Java Meetup",
  "date": "2027-03-15T18:00:00",
  "capacity": 100,
  "registeredCount": 1,
  "availableSeats": 99
}
```

## Xəta cavabları

Bütün xətalar eyni formatda qaytarılır:

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "Event is full"
}
```

| Status | Nə vaxt |
|--------|---------|
| `400 Bad Request` | Məcburi sahə boşdur, e-poçt formatı səhvdir, tutum müsbət deyil, tarix keçmişdədir, JSON səhvdir və ya ID rəqəm deyil |
| `404 Not Found` | Göstərilən ID-yə uyğun tədbir yoxdur |
| `409 Conflict` | Tədbirdə boş yer qalmayıb və ya bu e-poçt artıq qeydiyyatdan keçib |

## Dizayn qərarları

- **Boş yer yoxlaması atomikdir.** Yoxlama və sayğacın artırılması tək SQL əmri ilə edilir: `UPDATE events SET registered_count = registered_count + 1 WHERE id = ? AND registered_count < capacity`. Əmr 0 sətir yeniləyirsə, tədbir doludur.
- **Təkrar qeydiyyat bazada qorunur.** `registrations` cədvəlində `(event_id, email)` üzərində unique constraint var. Kodda əvvəlcədən yoxlama da edilir, amma son zəmanəti baza verir.
- **E-poçt normallaşdırılır.** `Ali@Mail.com` və `ali@mail.com` eyni şəxs sayılır.
- **Qeydiyyat tək transaction-dır.** Qeydiyyat yazılmasa (məsələn, unique constraint pozulsa), tutulan yer də geri qaytarılır.

## Əlavə suallar

### 1. İki nəfər son boş yerə eyni anda qeydiyyatdan keçməyə çalışarsa, nə baş verər?

Sadə "əvvəlcə say, sonra yaz" yanaşmasında hər iki sorğu boş yer olduğunu görüb qeydiyyatdan keçə bilər və tədbir tutumdan artıq dolar (race condition). Mənim kodumda yer yoxlaması və artırılması tək atomik `UPDATE` əmri ilə edilir. PostgreSQL bu sətri kilidlədiyi üçün ikinci sorğu birincinin transaction-ı bitənə qədər gözləyir, sonra şərti yenilənmiş dəyərlə yoxlayır, 0 sətir yeniləyir və istifadəçiyə `409 Event is full` qaytarılır. Eyni e-poçtla eyni anda gələn sorğulara qarşı isə unique constraint işləyir və bu halda transaction tam rollback olunur, yəni tutulan yer də geri qayıdır. Bu davranış `EventRegistrationConcurrencyTest` testində 20 paralel sorğu ilə yoxlanılır.

### 2. 100 000 nəfər bir dəqiqə ərzində qeydiyyatdan keçməyə çalışarsa, ilk hansı problem yaranar?

İlk problem bütün sorğuların bazada eyni `events` sətrini yeniləməsi olacaq (hot row): sətir kilidi üzündən sorğular ardıcıl növbəyə düzülür, DB connection pool tükənir və cavab müddətləri kəskin artır, bir hissə sorğu isə timeout ilə uğursuz olur. Həll üçün boş yer sayğacını Redis-ə daşıyardım: atomik `DECR` əməliyyatı yaddaşda çox sürətli işləyir və bazanı kilid yükündən azad edir. Redis-də yer alan sorğunu dərhal qəbul edib, bazaya yazmanı message queue (Kafka və ya RabbitMQ) vasitəsilə asinxron və idarə olunan sürətlə edərdim. Bundan əlavə, rate limiting və virtual növbə (waiting room) tətbiq edərdim ki, sistemə daxil olan yük nəzarətdə qalsın, unique constraint isə son qoruyucu kimi bazada saxlanılardı.