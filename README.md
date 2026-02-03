# Leon.bet Parser

Парсер  даних для букмекерської контори Leon.bet 

##  Опис

Парсер збирає дані по спортивним матчам з Leon.bet:
- **Спорти**: Футбол, Теніс, Хокей, Баскетбол
- **Top Leagues**: Перші 5 ліг у кожному спорті
- **Матчі**: Перші 2 матчі з кожної топ-ліги
- **Ринки**: Всі доступні ринки (All markets)

##  Швидкий старт


### Встановлення

1. Завантажте Gson бібліотеку:
```bash
wget https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar
```

Або через Maven:
```xml
<dependency>
    <groupId>com.google.code.gson</groupId>
    <artifactId>gson</artifactId>
    <version>2.10.1</version>
</dependency>
```

2. Компіляція:
```bash
javac -cp gson-2.10.1.jar LeonParser.java
```

3. Запуск:
```bash
java -cp .:gson-2.10.1.jar com.github.duskmage2009.LeonParser
```

**Для Windows:**
```bash
java -cp .;gson-2.10.1.jar com.github.duskmage2009.LeonParser
```

##  Формат виводу

```
Спорт, Ліга
Назва матча, дата+час початку в UTC, id матча
Назва ринку
  Назва ісхода, коефіцієнт, id
  Назва ісхода, коефіцієнт, id
Назва ринку
  Назва ісхода, коефіцієнт, id
  Назва ісхода, коефіцієнт, id
...
```

### Приклад виводу:

```
Football, England Premier League
Newcastle United - Leicester City, 2023-05-22 20:00:00 UTC, 1970324841966028
Draw No Bet
  1, 1.16, 1970325384409972
  2, 5.60, 1970325384409973
Double Chance
  1X, 1.09, 1970325384409737
  12, 1.14, 1970325384409739
  X2, 3.08, 1970325384409738
...
```

##  Технічні деталі

### Асинхронність
- Максимум **3 паралельні потоки** для завантаження даних
- Використовується `Semaphore` для контролю concurrent запитів
- `CompletableFuture` для асинхронної обробки

### API Endpoints
```
GET https://leon.bet/api-2/betline/events/all
    ?ctag=en-US
    &family={sport}
    &flags=reg,urlv2,mm2,rrc,nodup

GET https://leon.bet/api-2/betline/event/all
    ?eventId={id}
    &ctag=en-US
    &flags=reg,urlv2
```

### Структура коду
```
LeonParser.java
├── parse()                    - Головний метод запуску
├── processSport()             - Обробка одного спорту
├── processResponse()          - Парсинг відповіді API
├── fetchAndPrintEvent()       - Завантаження деталей події
└── printResult()              - Форматування виводу
```

##  Налаштування

### Зміна кількості потоків
```java
private static final int MAX_THREADS = 3; // Змініть на потрібне значення
```

### Зміна таймауту
```java
.connectTimeout(Duration.ofSeconds(15)) // Змініть на потрібне значення
```

### Додавання нових спортів
```java
Map<String, String> sports = new LinkedHashMap<>();
sports.put("Football", "soccer");
sports.put("Tennis", "tennis");
sports.put("Ice Hockey", "ice-hockey");
sports.put("Basketball", "basketball");
// Додайте нові спорти тут
```

##  Проблеми з доступом

Якщо leon.bet заблокований у вашому регіоні:

1. **Використайте VPN** (рекомендовано)
2. **Альтернативні домени:**
    - https://leonbets.com
    - https://leon.ru (можливо заблокований)
3. **Безкоштовні проксі сервіси:**
    - https://www.proxynova.com
    - https://www.hidemyass.com/proxy

### Налаштування проксі в коді:
```java
HttpClient client = HttpClient.newBuilder()
    .proxy(ProxySelector.of(new InetSocketAddress("proxy.example.com", 8080)))
    .build();
```


##  Можливі помилки

| Помилка | Причина | Рішення |
|---------|---------|---------|
| `HTTP 500` | Неправильний endpoint | Перевірте URL API |
| `HTTP 403` | Блокування по IP | Використайте VPN |
| `No leagues found` | Змінилась структура API | Запустіть debug версію |
| `Empty response` | Блокування регіону | Використайте VPN/проксі |
| `Connection timeout` | Повільний інтернет | Збільште timeout |


