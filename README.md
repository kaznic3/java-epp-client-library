# EPP Client

![Java 25](https://img.shields.io/badge/Java-25-blue) ![EPP RFC 5730–5734](https://img.shields.io/badge/EPP-RFC%205730--5734-informational) ![Platform Windows](https://img.shields.io/badge/app-Windows-lightgrey)

Java-библиотека и локальное настольное приложение для работы с EPP-сервером реестра доменов .KZ.

## Установка приложения

Windows-сборка публикуется в [релизах](../../releases/latest): `KZ-EPP.zip` и контрольная сумма `KZ-EPP.zip.sha256`. Архив содержит каталог `KZ-EPP\` с `KZ-EPP.exe` и встроенной JRE. Порядок проверки, установки и работы приведён в [руководстве пользователя](docs/user-guide.md#2-установка).

| Документ | Содержание |
|---|---|
| [docs/user-guide.md](docs/user-guide.md) | установка, работа с приложением, диагностика |
| [CHANGELOG.md](CHANGELOG.md) | изменения по версиям |
| README | архитектура, API библиотеки, сборка |
| [SECURITY.md](SECURITY.md) | передача сведений об уязвимостях, известные ограничения |

## О проекте

- **Библиотека** (`epp-client-core`): блокирующий EPP-клиент по [RFC 5730][rfc5730]–[5734][rfc5734] с типизированными командами, подключаемыми профилями реестров и защищённым XML-слоем.
- **Профиль реестра .KZ** (`epp-client-kz-2026`): расширения и правила реестра по документации от 01.06.2026.
- **RDAP-клиент** (`epp-client-rdap`): запросы RDAP для проверки данных, опубликованных реестром после изменений по EPP.
- **Приложение** (`epp-client-web`): Spring Boot и Vaadin, HTTP-интерфейс на `127.0.0.1`; для Windows собирается в exe со встроенной JRE.

Версия: `0.1.6` · Java: `25` · Сборка: Maven 3.9 (wrapper в комплекте)

---

## Содержание

1. [Архитектура](#1-архитектура)
2. [Структура репозитория](#2-структура-репозитория)
3. [Сборка и проверки](#3-сборка-и-проверки)
4. [Использование библиотеки](#4-использование-библиотеки)
5. [Конфигурация соединения](#5-конфигурация-соединения)
6. [Профили реестров (SPI)](#6-профили-реестров-spi)
7. [Профиль .KZ 2026](#7-профиль-kz-2026)
8. [XML и транспорт](#8-xml-и-транспорт)
9. [RDAP](#9-rdap)
10. [Настольное приложение](#10-настольное-приложение)
11. [Упаковка для Windows](#11-упаковка-для-windows)
12. [CI](#12-ci)
13. [Тесты](#13-тесты)
14. [Инварианты безопасности](#14-инварианты-безопасности)
15. [Стандарты и ссылки](#15-стандарты-и-ссылки)

---

## 1. Архитектура

```mermaid
flowchart LR
    web["epp-client-web<br/>Spring Boot · Vaadin"]
    kz["epp-client-kz-2026<br/>EppProfileProvider"]
    rdap["epp-client-rdap"]
    core["epp-client-core<br/>EppClient · SPI · JAXB"]
    kalkan[("kalkancrypt<br/>lib/maven")]

    web --> core
    web --> kz
    web --> rdap
    web --> kalkan
    kz --> core
    rdap --> core
    kz -. "ServiceLoader<br/>META-INF/services" .-> core
```

| Модуль | Пакет | Зависит от | Точки входа |
|---|---|---|---|
| `epp-client-core` | `kz.newt.eppclient` | JAXB 4 (`jakarta.xml.bind`, `org.glassfish.jaxb`) | [`EppSessionFactory`][EppSessionFactory], [`EppClient`][EppClient], [`EppProfile`][EppProfile] |
| `epp-client-kz-2026` | `kz.newt.eppclient.kz.v2026` | `epp-client-core` | [`Kz2026Profile`][Kz2026Profile], [`KzCommandFactory`][KzCommandFactory] |
| `epp-client-rdap` | `kz.newt.rdap` | `epp-client-core` | [`RdapClient`][RdapClient], [`PublicDomainLookup`][PublicDomainLookup] |
| `epp-client-web` | `kz.newt.eppclient.web` | все модули выше, Spring Boot 4.1.1, Vaadin 25.3.2, `sqlite-jdbc`, KalkanCrypt | [`EppClientWebApplication`][EppClientWebApplication], [`EppConnectionService`][EppConnectionService] |

Ядро не содержит правил конкретного реестра: расширения, правила проверки и особенности протокола реестра реализуются в профиле. Профиль подключается через [`java.util.ServiceLoader`](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/ServiceLoader.html). Из [`profile/package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/profile/package-info.java):

> A profile combines compatibility rules, a command factory and a wire codec. […] the application must pin one profile, which is checked against the greeting before login.

---

## 2. Структура репозитория

```
.
├── pom.xml                         родительский POM: модули, версии плагинов, spotless, enforcer, javadoc, профиль security-audit
├── mvnw, mvnw.cmd, .mvn/           Maven Wrapper (Maven 3.9.15)
├── config.example.properties       пример профиля подключения (формат EppConfigFile)
├── CHANGELOG.md, SECURITY.md
├── docs/user-guide.md              руководство пользователя
├── .github/                        GitHub Actions, Dependabot, шаблоны issue и pull request
├── .gitlab-ci.yml                  build → test → security
├── lib/maven/                      файловый Maven-репозиторий (KalkanCrypt), см. lib/README.md
├── epp-client-core/
│   └── src/main/java/kz/newt/eppclient/
│       ├── *.java                  EppSessionFactory, EppClient, EppClientConfig, EppConfigFile, EppReply, EppResult …
│       ├── command/                неизменяемые команды RFC 5730–5733, secDNS, RGP и их builder'ы
│       ├── response/               типизированные данные ответов
│       ├── profile/                SPI профилей и выбор профиля по greeting
│       ├── xml/                    JAXB-модели, AbstractEppCodec, SecureXml, XmlRedactor
│       └── internal/               транспорт RFC 5734 (не входит в javadoc)
├── epp-client-kz-2026/
│   └── src/main/
│       ├── java/kz/newt/eppclient/kz/v2026/   профиль .KZ 2026
│       └── resources/META-INF/services/kz.newt.eppclient.profile.EppProfileProvider
├── epp-client-rdap/
│   └── src/main/java/kz/newt/rdap/            RDAP-клиент, bootstrap IANA, JSON-ридер
└── epp-client-web/
    ├── package/                    WindowsPackage.java (jpackage), шаблон private-input
    ├── src/main/frontend/          JS-компоненты Vaadin (редактор XML, тема)
    ├── src/main/resources/         application.properties, ncalayer-sign.js, шрифты, стили
    └── src/main/java/kz/newt/eppclient/web/
        ├── desktop/                жизненный цикл локального приложения
        ├── session/                EPP-сессия, хранилища, подписи, RDAP
        └── ui/                     экраны и формы Vaadin
```

---

## 3. Сборка и проверки

### Требования

| Компонент | Версия | Где задано |
|---|---|---|
| JDK | 25 (для exe: не ниже `25.0.2`) | `maven.compiler.release` в [`pom.xml`](pom.xml), `windows.minJdk` в [`epp-client-web/pom.xml`](epp-client-web/pom.xml) |
| Maven | 3.9.15 (Maven Wrapper) | [`.mvn/wrapper/maven-wrapper.properties`](.mvn/wrapper/maven-wrapper.properties) |
| Сеть при первой сборке | Maven Central, npm-пакеты Vaadin | — |
| ОС для exe и теста DPAPI | Windows | [`WindowsPackage.java`](epp-client-web/package/WindowsPackage.java#L46), `@EnabledOnOs(OS.WINDOWS)` в [`DpapiTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/DpapiTest.java#L16) |

### Команды

Команды выполняются из корня репозитория в PowerShell. Параметры `-D…` указываются в кавычках: без кавычек PowerShell разбивает их по точкам ([lib/README.md](lib/README.md)).

```powershell
.\mvnw.cmd -B -ntp verify
```

`verify` компилирует проект, запускает тесты, проверяет форматирование (Spotless) и согласованность зависимостей (Enforcer).

```powershell
.\mvnw.cmd -B -ntp -pl epp-client-web -am verify
```

Сборка приложения и модулей, от которых оно зависит. Результат: `epp-client-web\target\epp-client-web-0.1.6.jar`. Версия записывается в манифест (`Implementation-Version`).

```powershell
.\mvnw.cmd spotless:apply
```

Форматирование кода: google-java-format 1.28.0, стиль AOSP. Цель `spotless:check` в фазе `verify` завершает сборку ошибкой при расхождении формата.

```powershell
.\mvnw.cmd -B -ntp "-DskipTests" verify javadoc:javadoc
```

Сборка javadoc в `*\target\reports\apidocs\`. Корневой POM задаёт `doclint=all` и `failOnWarnings=true`: предупреждение javadoc завершает сборку ошибкой. Пакет `kz.newt.eppclient.internal` исключён из документации. Для `epp-client-web` задано `doclint=all,-missing`.

```powershell
.\mvnw.cmd -B -ntp "-DskipTests" -Psecurity-audit verify dependency-check:aggregate
```

OWASP dependency-check по базе NVD. Ключ API читается из переменной окружения `NVD_API_KEY`. Отчёт: `target\security\dependency-check-report.html` и `.json`. Уязвимость с CVSS ≥ 7 завершает сборку ошибкой (`failBuildOnCVSS`). Анализатор OSS Index отключён. Настройки: профиль `security-audit` в [`pom.xml#L166`](pom.xml#L166).

### Контроль качества в сборке

| Проверка | Плагин | Где |
|---|---|---|
| Формат кода | `spotless-maven-plugin` 2.44.5, цель `check` в фазе `verify` | [`pom.xml#L141`](pom.xml#L141) |
| Сходимость зависимостей | `maven-enforcer-plugin`, правило `dependencyConvergence` | [`pom.xml#L128`](pom.xml#L128) |
| Пропатченные веб-зависимости: Tomcat и Jackson закреплены свойствами `tomcat.version` (11.0.27) и `jackson.version` (3.1.8), версии ниже запрещены | `maven-enforcer-plugin`, `patched-web-dependencies` | [`epp-client-web/pom.xml#L151`](epp-client-web/pom.xml#L151) |
| Строгий javadoc | `maven-javadoc-plugin` 3.12.0 | [`pom.xml#L109`](pom.xml#L109) |
| Контрольные суммы локального репозитория | репозиторий `kalkan-local`, `checksumPolicy=fail` | [`epp-client-web/pom.xml#L38`](epp-client-web/pom.xml#L38), [`lib/README.md`](lib/README.md) |

---

## 4. Использование библиотеки

### Минимальный пример

```java
import kz.newt.eppclient.EppClient;
import kz.newt.eppclient.EppClientConfig;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppSessionFactory;
import kz.newt.eppclient.profile.ProfilePreference;
import kz.newt.eppclient.response.Availability;
import kz.newt.eppclient.response.CheckResult;

EppClientConfig config = EppClientConfig.builder()
        .host("testepp.nic.kz")
        .port(3121)
        .tls(false)
        .allowPlaintextForOte(true)                   // только для тестового сервера без TLS
        .credentials("YOUR_EPP_LOGIN", "CHANGE_ME")
        .profile(ProfilePreference.parse("v1"))       // метка v1 = профиль kz:2026
        .build();

try (EppClient client = new EppSessionFactory().open(config)) {          // CONNECTED
    EppReply<Void> login = client.login();                                // AUTHENTICATED при 1000
    if (!login.isSuccess()) throw new IllegalStateException(login.result().message());

    EppReply<CheckResult> check = client.execute(
            client.commands().domainCheck().name("example.kz").build());
    for (Availability item : check.data().items())
        System.out.println(item.id() + " available=" + item.available());

    client.logout();                                                      // CLOSED
}
```

`new EppSessionFactory()` находит профили через `ServiceLoader` ([`ProfileRegistry.discover()`](epp-client-core/src/main/java/kz/newt/eppclient/profile/ProfileRegistry.java#L53)); модуль `epp-client-kz-2026` должен находиться в classpath. В тестах и при встраивании реестр профилей передаётся явно: `new EppSessionFactory(ProfileRegistry.of(profile), new ProfileSelector())`.

### Команды конкретного реестра

Фабрика команд профиля .KZ — [`KzCommandFactory`][KzCommandFactory]; к командам RFC она добавляет `account:info`. Расширения команд реализуют [`CommandExtension`](epp-client-core/src/main/java/kz/newt/eppclient/command/CommandExtension.java#L9) и передаются в builder через `extension(...)`:

```java
import kz.newt.eppclient.kz.v2026.*;

if (client.commands() instanceof KzCommandFactory kz) {
    EppReply<AccountInfoResult> account = client.execute(kz.accountInfo().all().build());
    System.out.println(account.data().balance() + " / " + account.data().creditLimit());

    client.execute(kz.domainCreate()
            .name("example.kz")
            .years(1)
            .registrant("CONTACT001")
            .contact("admin", "CONTACT001")
            .nameserver("ns1.example.kz")
            .nameserver("ns2.example.kz")
            .authInfo(authInfo)
            .extension(new RegistrationPurpose("Company website"))
            .extension(new ServerLocation("Rymbeka Iliasheva st., 47", "Semey", "Abay"))
            .build());
}
```

Значения в примерах — заглушки из [`config.example.properties`](config.example.properties) и [`FormExamples`](epp-client-web/src/main/java/kz/newt/eppclient/web/ui/FormExamples.java); `authInfo` — код доступа, сформированный вызывающим кодом.

Данные расширений из ответа `domain:info` читаются через [`DomainInfoResult.extension(Class)`](epp-client-core/src/main/java/kz/newt/eppclient/response/DomainInfoResult.java#L131).

### Жизненный цикл сессии

```mermaid
stateDiagram-v2
    [*] --> CONNECTED: EppSessionFactory.open()<br/>TCP/TLS, greeting, выбор профиля
    CONNECTED --> AUTHENTICATED: login() → 1000
    CONNECTED --> CLOSED: close() · IOException
    AUTHENTICATED --> AUTHENTICATED: execute() · hello() · prepare()
    AUTHENTICATED --> CLOSED: logout() · код 1500/25xx · ошибка транспорта
    CLOSED --> [*]
```

Состояние доступно через [`EppClient.state()`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L63). Класс намеренно не потокобезопасен ([`EppClient.java#L20`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L20)):

> Facade over transport, profile strategy and XML codecs for one blocking EPP session. Instances are intentionally not thread-safe.

В приложении все вызовы одной сессии выполняются в одном рабочем потоке, см. [§10](#10-настольное-приложение).

### Методы `EppClient`

| Метод | Назначение | Источник |
|---|---|---|
| `login()` / `login(newPassword)` | `<login>` по RFC 5730 §2.9.1.1, при необходимости с `<newPW>` | [`#L128`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L128) |
| `execute(command)` | проверка, кодирование, отправка, декодирование в `EppReply<R>` | [`#L298`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L298) |
| `execute(command, redactedRequestObserver)` | то же, но наблюдатель получает отправленный XML с замаскированными секретами | [`#L446`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L446) |
| `prepare(command)` → `executePrepared(prepared)` | одноразовый запрос с назначенным `clTRID`; отображаемый XML совпадает с отправляемым | [`#L313`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L313), [`#L333`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L333) |
| `executeRawXml(xml[, responseType])` | отправка XML, написанного вручную; ответ декодируется под тип указанной команды | [`#L366`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L366) |
| `preview(command)` | XML команды без отправки на сервер | [`#L473`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L473) |
| `hello()` / `helloRequestXml()` | keep-alive. Форму `<hello>` задаёт профиль | [`#L246`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L246) |
| `logout()` / `close()` | `close()` закрывает сокет без `<logout>`, повторный вызов ничего не делает | [`#L510`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L510), [`#L610`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L610) |

У методов с суффиксом `…WithWire` (`loginWithWire`, `helloWithWire`, `logoutWithWire`) есть вариант, который возвращает [`EppWireExchange`](epp-client-core/src/main/java/kz/newt/eppclient/EppWireExchange.java): в нём оба XML-документа обмена.

### Модель ошибок

Отказ реестра возвращается как данные ответа, а не как исключение. Из [`package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/package-info.java):

> A registry refusal is an ordinary reply with its result code; transport and decoding failures are `IOException`s and close the session. Mutating commands are never retried, because after a lost connection their outcome on the server is unknown.

| Ситуация | Что получает вызывающий код | Сессия |
|---|---|---|
| Код `1xxx` | `EppReply`, `isSuccess() == true` | открыта |
| Код `2xxx`, кроме `25xx` | `EppReply`, `isSuccess() == false`, подробности в `result().details()` ([`EppExtendedError`](epp-client-core/src/main/java/kz/newt/eppclient/EppExtendedError.java)) | открыта |
| Код `1500` или `25xx` | `EppReply`, `endsSession() == true` ([`EppResult.java#L43`](epp-client-core/src/main/java/kz/newt/eppclient/EppResult.java#L43)) | закрывается |
| Ошибка сокета, таймаут, неверный фрейм | `IOException` | закрывается: позиция в потоке и состояние на сервере неизвестны |
| Ответ прочитан, но не декодируется | `EppClientException`; методы, которые возвращают `EppWireExchange`, бросают `EppWireDecodeException` с обоими XML ([`EppClient.java#L426`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L426)) | остаётся открытой, если сырой код ответа не завершает сессию |
| Команда нарушает правила RFC или профиля | `IllegalArgumentException` до отправки | не меняется |
| Профиль не поддерживает операцию | `UnsupportedOperationException` | не меняется |
| Вызов в неподходящем состоянии сессии | `IllegalStateException` | не меняется |

Логика обработки собрана в [`EppClient.exchange`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L538). Очередь сообщений `<msgQ>` может прийти в ответе на любую команду, а не только на `poll`: [`EppReply.messageQueue()`](epp-client-core/src/main/java/kz/newt/eppclient/EppReply.java).

---

## 5. Конфигурация соединения

### `EppClientConfig`

Неизменяемый объект, создаётся через [`EppClientConfig.builder()`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java#L46). Значения по умолчанию: порт 700, TLS включён, таймаут соединения 10 с, таймаут чтения 30 с, системные хранилища JSSE, профиль не задан.

В конструкторе проверяются ограничения:

- открытый (без TLS) EPP разрешён, только если явно указано `allowPlaintextForOte=true` ([`#L30`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java#L30));
- проверку имени хоста TLS отключить нельзя: `tls.verifyHostname must be true` ([`#L328`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java#L328));
- `EppSessionFactory.open` отклоняет конфигурацию, в которой профиль не закреплён (`automatic()`).

### Файл `.properties` (`EppConfigFile`)

Разбор выполняет [`EppConfigFile.parseClient(Properties, Path)`](epp-client-core/src/main/java/kz/newt/eppclient/EppConfigFile.java#L86). Пример файла: [`config.example.properties`](config.example.properties). Кодировка UTF-8.

| Ключ | По умолчанию | Значение |
|---|---|---|
| `server.host` | — (обязателен) | адрес EPP-сервера |
| `server.port` | `700` | порт |
| `server.profile` | — (обязателен) | метка `v1` или точный ID `семейство:версия`, например `kz:2026` ([`ProfilePreference.parse`](epp-client-core/src/main/java/kz/newt/eppclient/profile/ProfilePreference.java#L38)) |
| `server.tls` | `true` | TLS поверх TCP |
| `server.allowPlaintextForOte` | `false` | разрешает `server.tls=false` (тестовый сервер, OT&E) |
| `server.connectTimeoutMillis` | `10000` | таймаут соединения |
| `server.readTimeoutMillis` | `30000` | таймаут чтения фрейма |
| `credentials.login`, `credentials.password` | `""` | clID и пароль |
| `tls.keyStore`, `tls.keyStorePassword`, `tls.keyStoreType` | —, `""`, `PKCS12` | клиентский сертификат; относительный путь отсчитывается от `tlsBase` |
| `tls.trustStore`, `tls.trustStorePassword`, `tls.trustStoreType` | —, `""`, `PKCS12` | доверенные сертификаты; без них используется хранилище JSSE |
| `tls.verifyHostname` | `true` | значение `false` отклоняется |

Какие ключи считаются секретными, решает [`EppConfigFile.isSecret`](epp-client-core/src/main/java/kz/newt/eppclient/EppConfigFile.java#L177): префикс `credentials.`, вхождение `password` или `secret`, окончание `token`, `apikey` или `authinfo`. Такие значения маскируются в диагностике.

---

## 6. Профили реестров (SPI)

### Контракт

[`EppProfile`][EppProfile] — стратегия, которая объединяет три вещи: правила совместимости с сервером, фабрику команд и кодек.

| Метод | Обязателен | Назначение |
|---|---|---|
| `ProfileId id()` | да | стабильный ID `семейство:версия` |
| `String versionLabel()` | нет (по умолчанию `id().version()`) | метка для пользователя, например `v1` |
| `int priority()` | да | порядок профилей одного семейства |
| `ProfileMatch match(EppGreeting)` | да | совместим ли сервер; если нет — причины в читаемом виде |
| `EppCommandFactory commands()` | да | builder'ы команд и `validate(EppCommand)` ([`#L80`](epp-client-core/src/main/java/kz/newt/eppclient/command/EppCommandFactory.java#L80)) |
| `EppCodec codec()` | да | `marshal` / `unmarshal` ([`EppCodec`](epp-client-core/src/main/java/kz/newt/eppclient/xml/EppCodec.java)) |
| `loginObjectUris(greeting)` | нет | `<objURI>` в `<login>` |
| `loginExtensionUris(greeting)` | нет | `<extURI>` в `<svcExtension>` |
| `helloRequest()` | нет | форма keep-alive (по умолчанию `<hello/>` по RFC 5730 §2.3) |

Операции, которые фабрика не поддерживает, по умолчанию выбрасывают `UnsupportedOperationException("<id> does not support <op>")`. Список поддерживаемых операций возвращает `supportedOperations()`. Каждая команда помечена аннотацией [`@EppOperation`](epp-client-core/src/main/java/kz/newt/eppclient/command/EppOperation.java) и привязана к `profileId()`; команду другого профиля `execute` отклоняет с `IllegalArgumentException`.

### Выбор профиля

```mermaid
sequenceDiagram
    participant App
    participant F as EppSessionFactory
    participant T as EppTransport
    participant S as ProfileSelector
    App->>F: open(config)
    F->>T: connect, TLS handshake
    T-->>F: greeting XML
    F->>S: select(greeting, registry, config.profile())
    S->>S: match() каждого профиля → ProfileSelectionReport
    S->>S: find(pinned): точный ID или family + versionLabel
    alt профиль не найден или несовместим
        S-->>App: ProfileSelectionException (причины, установленные профили)
    else
        S-->>F: Selection(profile, report)
        F-->>App: EppClient (CONNECTED)
    end
```

Реализация: [`ProfileSelector.select`](epp-client-core/src/main/java/kz/newt/eppclient/profile/ProfileSelector.java#L22), [`ProfileRegistry.find`](epp-client-core/src/main/java/kz/newt/eppclient/profile/ProfileRegistry.java#L77). Профиль не выбирается автоматически: `server.profile` обязателен, а greeting только подтверждает выбор. Отчёт о выборе доступен через `EppClient.selectionReport()`.

### Состав модуля профиля

1. Maven-модуль с зависимостью от `epp-client-core`, включённый в `<modules>` корневого [`pom.xml`](pom.xml) и в зависимости приложения.
2. Реализация `EppProfile`. Кодек наследуется от [`AbstractEppCodec`](epp-client-core/src/main/java/kz/newt/eppclient/xml/AbstractEppCodec.java#L57), который кодирует команды RFC 5730–5733, secDNS и RGP; расширения, команды реестра и альтернативные URI namespace добавляются через protected-методы.
3. Реализация [`EppProfileProvider`][EppProfileProvider], зарегистрированная в `src/main/resources/META-INF/services/kz.newt.eppclient.profile.EppProfileProvider`.
4. Префиксы namespace, закреплённые в `package-info.java` через `@XmlSchema(xmlns = …)` (см. [§8](#8-xml-и-транспорт)).

Образец — [`Kz2026Profile`][Kz2026Profile] и [`Kz2026ProfileProvider`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026ProfileProvider.java).

---

## 7. Профиль .KZ 2026

ID: `kz:2026` ([`Kz2026Profile.java#L25`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026Profile.java#L25)), метка `v1`, приоритет `2026`. Профиль реализует документацию реестра от 01.06.2026.

### Совместимость с сервером

[`match`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026Profile.java#L152) требует, чтобы в greeting были EPP `1.0`, `urn:ietf:params:xml:ns:contact-1.0` и хотя бы одна форма URI `contact-ext-1.0`. В документации реестра одно расширение указано под разными URI; профиль принимает все эти формы ([`*_ALIASES`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026Profile.java#L31)) и использует первую форму, объявленную сервером.

### Расширения

| Расширение | Канонический namespace | Java API | Команды |
|---|---|---|---|
| contact-ext-1.0 | `urn:kaznic:params:xml:ns:contact-ext-1.0` | [`ResidenceDetails`](epp-client-core/src/main/java/kz/newt/eppclient/command/ResidenceDetails.java), [`IdentifierFormats`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/IdentifierFormats.java#L20) | `contact:create`, `contact:update`, `contact:info` |
| kz-law-ext 2.0.1 (откат на 1.0) | `urn:kaznic:params:xml:ns:kz-law-ext-2.0` | [`RegistrationPurpose`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/RegistrationPurpose.java), [`DigitalSignature`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/DigitalSignature.java#L16) | `domain:create`, `domain:update`, `domain:info` |
| srvloc-1.0 | `urn:kaznic:params:xml:ns:srvloc-1.0` | [`ServerLocation`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/ServerLocation.java) | `domain:create`, `domain:update`, `domain:info` |
| account-1.0 | `urn:kaznic:params:xml:ns:account-1.0` (в запросе — `urn:ietf:params:xml:ns:account-1.0`) | [`AccountInfo`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/AccountInfo.java) → [`AccountInfoResult`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/AccountInfoResult.java) | `<info><account:info>` |
| poll_response_ext_1.0 | namespace домена RFC 5731 | [`RegistryNotice`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/RegistryNotice.java#L10) | `poll` (`domain:chgData`, `domain:delData`) |

> Namespace `urn:kaznic:…` задаёт EPP-сервер реестра. Это идентификаторы протокола; запросы с другими URI сервер не обработает.

### Правила реестра

[`KzValidation.validate`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/KzValidation.java#L43) вызывается через `KzCommandFactory.validate`, до кодирования команды:

- домены — только в зонах `kz` и `xn--80ao21a` (.ҚАЗ) ([`ZONES`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/KzValidation.java#L32));
- `domain:create` без регистранта отклоняется;
- делегирование: нужны два разных NS ([`KzDelegation.validate`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/KzDelegation.java#L35));
- контакт (приложение 1): указано имя (физлицо) или организация (юрлицо); все текстовые поля, кроме `postalInfo type="loc"`, — латиницей; `residenceDetails` для `country=KZ` — 12-значный БИН или ИИН ([`IdentifierFormats`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/IdentifierFormats.java#L20)).

Транслитерация выполняется классом [`Transliterator`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Transliterator.java#L16) — таблицы `translit_ru.txt` и `translit_kk.txt` из документации реестра.

### Особенности протокола реестра

- **Keep-alive.** Реестр отвечает на `<hello/>` по RFC кодом 2000; профиль отправляет `<hello>` внутри `<command>` ([`helloRequest`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026Profile.java#L192), [`SessionXml.commandHello`](epp-client-core/src/main/java/kz/newt/eppclient/xml/SessionXml.java#L30)).
- **Объекты при login.** Запрашиваются все объектные namespace, которые объявил сервер: contact, domain и host.
- **Сообщения poll.** `domain:chgData` и `domain:delData` приходят в namespace домена, хотя RFC 5731 таких элементов не определяет ([`RegistryPollWire`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/RegistryPollWire.java)).

### Подпись подтверждения данных регистранта

Реестр проверяет подпись по тексту документа, который формирует сам; текст на стороне клиента должен совпадать с ним побайтно.

```mermaid
flowchart LR
    A["RegistrantIdentityDocument<br/>текст DOC-SPEC-…-V1"] -->|UTF-8 байты| B["NCALayer<br/>ncalayer-sign.js"]
    B -->|CMS CAdES-BES| C["DetachedSignature<br/>нормализация"]
    C --> D["CadesTimestamp<br/>TSP ГОСТ 34.11-2015"]
    D -->|CAdES-T Base64| E["DigitalSignature<br/>kz-law-ext в domain:update"]
```

- [`RegistrantIdentityDocument.TEMPLATE`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/RegistrantIdentityDocument.java#L40) — нормативный шаблон: UTF-8 без BOM, переводы строк LF, без перевода строки в конце. Шаблон не изменяется.
- [`DetachedSignature`](epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/DetachedSignature.java#L17) — подпись создаётся вне клиента:
  > Signature generation remains external because the JDK has no GOST 34.10 provider and the registrar application does not hold the registrant's private key.
- [`CadesTimestamp`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/CadesTimestamp.java#L64) добавляет метку времени RFC 3161 с политикой TSA `1.2.398.3.3.2.6.4` (ГОСТ 2015). NCALayer запрашивает только политики, которые реестр не принимает для ключей ГОСТ 2015. Хеш и ASN.1-структуры берутся из KalkanCrypt; провайдер используется как библиотека и не регистрируется в JCA.

---

## 8. XML и транспорт

### Транспорт (RFC 5734)

| Параметр | Значение | Источник |
|---|---|---|
| Фрейм | 4 байта длины (вместе с заголовком) + UTF-8 XML | [`EppFrameChannel`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppFrameChannel.java#L15) |
| Максимум фрейма | 16 MiB; максимум полезной нагрузки — `EppClient.MAX_REQUEST_XML_BYTES` | [`EppFrameChannel.java#L15`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppFrameChannel.java#L15) |
| TLS | `SSLContext("TLS")`, проверка имени хоста `HTTPS` | [`EppTransport.java#L83`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppTransport.java#L83) |
| Ключи | PKCS12/JKS через `KeyManagerFactory`/`TrustManagerFactory`; массивы паролей затираются после загрузки | [`EppTransport.java`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppTransport.java) |
| Таймауты | `connectTimeout` на `connect`, `readTimeout` как `SO_TIMEOUT` | [`EppTransport.open`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppTransport.java#L43) |
| Повторы | нет | [`package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/package-info.java) |

### Кодек

[`AbstractEppCodec`](epp-client-core/src/main/java/kz/newt/eppclient/xml/AbstractEppCodec.java#L57) — общий JAXB-кодек для contact, domain, host, poll, secDNS и RGP. Модели находятся в `*Wire`-классах (`EppWire`, `DomainWire`, `ContactWire`, `HostWire`, `SecDnsWire`, `RgpWire`).

Префиксы namespace закреплены явно. Из [`xml/package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/xml/package-info.java):

> An automatically assigned prefix such as `ns2` can cause result code 2400 without a detailed error description.

### Защита XML

- [`SecureXml`](epp-client-core/src/main/java/kz/newt/eppclient/xml/SecureXml.java#L24): разбор с учётом namespace, при этом отключены DOCTYPE, внешние сущности и XInclude, а `ACCESS_EXTERNAL_DTD`, `ACCESS_EXTERNAL_SCHEMA` и `ACCESS_EXTERNAL_STYLESHEET` пусты. Это защита от XXE.
- [`XmlRedactor`](epp-client-core/src/main/java/kz/newt/eppclient/xml/XmlRedactor.java#L8): «Removes credentials, identity identifiers and signatures from diagnostic XML». Через него проходит XML журнала и `EppReply.redactedXml()`.
- `EppWireExchange` и `EppPreparedRequest` содержат XML без маскировки и не записываются в логи и хранилища.

---

## 9. RDAP

Модуль `epp-client-rdap` ([`package-info.java`](epp-client-rdap/src/main/java/kz/newt/rdap/package-info.java)) выполняет RDAP-запросы для проверки данных, опубликованных реестром после изменений по EPP.

| Класс | Назначение |
|---|---|
| [`RdapClient`][RdapClient] | запросы `domain`, `nameserver`, `entity`, `help` (RFC 7480/9082), `Accept: application/rdap+json` |
| [`RdapBootstrap`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapBootstrap.java#L16) | поиск сервиса по [`https://data.iana.org/rdap/dns.json`](https://data.iana.org/rdap/dns.json) (RFC 9224): выигрывает самый длинный совпавший суффикс, принимаются только HTTPS-сервисы |
| [`RdapUris`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapUris.java#L12) | проверка, что адрес — HTTPS и корень сервиса |
| [`RdapHttp`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapHttp.java) | ограниченный размер тела ответа, явная обработка HTTPS-редиректов |
| [`Json`](epp-client-rdap/src/main/java/kz/newt/rdap/Json.java) | минимальный ридер RFC 8259 с ограничением глубины вложенности, без внешних библиотек |
| [`RdapSummary`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapSummary.java) | читаемая сводка ответа RFC 9083 |
| [`PublicDomainLookup`][PublicDomainLookup] | точный публичный поиск в .KZ и .ҚАЗ, `KZ_BASE = https://rdap.nic.kz/`; в результат попадают только поля из белого списка ([`PublicDomainRecord`](epp-client-rdap/src/main/java/kz/newt/rdap/PublicDomainRecord.java)) |

---

## 10. Настольное приложение

### Слои

| Пакет | Ответственность | Ключевые классы |
|---|---|---|
| `web` | запуск Spring Boot | [`EppClientWebApplication`][EppClientWebApplication] |
| `web.desktop` | жизненный цикл локального процесса | [`LocalAccessFilter`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/LocalAccessFilter.java#L24) (доступ только из окна, открытого этим процессом), [`SingleInstance`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/SingleInstance.java#L19), [`ApplicationShutdown`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/ApplicationShutdown.java#L25), [`LocalBrowserLauncher`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/LocalBrowserLauncher.java) |
| `web.session` | EPP-сессия, хранилища, подписи, RDAP | [`EppConnectionService`][EppConnectionService], [`AccountStore`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/AccountStore.java#L50), [`PollMessages`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/PollMessages.java#L23), [`ObjectHistory`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/ObjectHistory.java#L32), [`Dpapi`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/Dpapi.java#L19), [`FormCommandFactory`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/FormCommandFactory.java) |
| `web.ui` | экраны и формы Vaadin | `LoginScreen`, `MainView`, `Workbench`, `CommandForm`, `DomainMutationForm`, `ContactMutationForm`, `SignatureForm`, `NcaLayer`, `XmlCodeEditor`, `ExchangeLog` |

### Модель потоков

[`EppConnectionService`][EppConnectionService] владеет единственной EPP-сессией приложения:

> Owns the one active, blocking EPP session on a dedicated worker thread. Background work runs on the same thread, so it never overlaps a command: hello keeps an idle session open, an optional automatic poll reads, stores and acknowledges registry messages, and account:info keeps the balance current. When the server has closed an idle session, the next command logs in again once with the saved account before it is sent; a command is never resent after a failure.

- **Keep-alive.** `hello` отправляется после 240 с простоя ([`#L62`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/EppConnectionService.java#L62)); `-Depp.keepAliveSeconds=0` его отключает.
- **Автоматический poll.** Цикл `poll req` → запись в `poll-messages.sqlite` → `poll ack`. Если запись не удалась, `ack` не отправляется. Сообщения с тем же `msgID` для той же пары «сервер, профиль, логин» не дублируются. За один проход забирается не больше 100 сообщений. Интервал настраивается от 5 до 1440 минут, по умолчанию 15 минут; изначально автоматический poll выключен.
- **Публичный RDAP** ([`PublicLookupService`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/PublicLookupService.java#L25)) выполняется отдельно от рабочего потока EPP и от учётной записи.

### Локальное хранилище (`private-input/`)

| Файл | Класс | Содержимое |
|---|---|---|
| `accounts.sqlite` | [`AccountStore`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/AccountStore.java#L50) | учётные записи как пары «имя — значение»; пароли с префиксом `dpapi:` (Windows DPAPI текущего пользователя) |
| `profiles/*.properties` | `AccountStore.importFiles()` | файл без логина — шаблон сервера; файл с логином импортируется в базу и переносится в `old/` |
| `object-history.sqlite` | [`ObjectHistory`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/ObjectHistory.java#L32) | журнал операций только на добавление: идентификаторы и метаданные, без XML и учётных данных |
| `poll-messages.sqlite` | [`PollMessages`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/PollMessages.java#L23) | сообщения реестра до `ack`: ID, текст, XML ответа |

Каталог настроек выбирается в таком порядке ([`locateConfigDirectory`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/EppConnectionService.java#L1367)):

1. `-Depp.configDirectory`;
2. `-Depp.packageRoot`/`private-input` (это свойство задаёт exe, см. [`WindowsPackage.java#L117`](epp-client-web/package/WindowsPackage.java#L117));
3. `./private-input`;
4. `../private-input`.

### Параметры запуска

| Свойство | По умолчанию | Назначение |
|---|---|---|
| `epp.configDirectory` | — | каталог настроек |
| `epp.config` | — | один профиль `.properties` в обход базы ([`#L1362`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/EppConnectionService.java#L1362)) |
| `epp.keepAliveSeconds` | `240` | интервал keep-alive; `0` отключает |
| `server.address` / `server.port` | `127.0.0.1` / `8080` | HTTP-адрес интерфейса ([`application.properties`](epp-client-web/src/main/resources/application.properties)) |
| `app.open-browser` | `true` | открывать браузер после старта |
| `app.browser` | — | путь к конкретному браузеру |
| `app.publicRdapBaseUrl` | `https://rdap.nic.kz/` | RDAP для публичного поиска |
| `vaadin.heartbeatInterval` | `30` | окно, от которого нет сигнала 150 с, считается закрытым ([`ApplicationShutdown`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/ApplicationShutdown.java#L25)) |

Запуск jar:

```powershell
java --enable-native-access=ALL-UNNAMED "-Depp.configDirectory=C:\epp\private-input" -jar .\epp-client-web\target\epp-client-web-0.1.6.jar
```

`--enable-native-access` нужен для [`Dpapi`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/Dpapi.java#L19) (FFM API). Если DPAPI недоступен (не Windows, 32-битная JVM, native-доступ запрещён), пароли хранятся без шифрования.

---

## 11. Упаковка для Windows

```powershell
.\mvnw.cmd -B -ntp -Pwindows-package -pl epp-client-web -am package
```

Профиль `windows-package` ([`epp-client-web/pom.xml#L231`](epp-client-web/pom.xml#L231)) запускает [`WindowsPackage.java`](epp-client-web/package/WindowsPackage.java): `jpackage` собирает app-image со встроенной JRE того JDK, которым запущен Maven.

| Результат | Описание |
|---|---|
| `epp-client-web\target\windows-image\KZ-EPP\KZ-EPP.exe` | приложение без консоли |
| `…\KZ-EPP\KZ-EPP-Debug.exe` | то же с консолью для диагностики ([`debug-launcher.properties`](epp-client-web/package/debug-launcher.properties)) |
| `…\KZ-EPP\app\`, `…\KZ-EPP\runtime\` | jar и JRE; используются из каталога `KZ-EPP\` |
| `…\KZ-EPP\private-input\profiles\testepp.properties` | шаблон тестового сервера ([`private-input-template`](epp-client-web/package/private-input-template/profiles/testepp.properties)) |
| `epp-client-web\target\windows-image\KZ-EPP.zip` и `KZ-EPP.zip.sha256` | архив релиза (внутри — каталог `KZ-EPP\`) и его SHA-256 в формате `<hex> *KZ-EPP.zip` |

| Параметр | Назначение |
|---|---|
| `-Dwindows.minJdk=<версия>` | минимальная версия JDK для сборки (по умолчанию `25.0.2`) |
| `-Dwindows.excludeModules=…` | модули, которые не попадают в JRE: `jdk.jdwp.agent`, `jdk.jdi`, `jdk.compiler`, `jdk.jshell` и др. ([`#L29`](epp-client-web/pom.xml#L29)) |
| `-Dwindows.package.directory=<путь>` | каталог результата |

При повторной сборке без `clean` прежний образ удаляется. Если его `private-input` содержит учётные записи или историю, образ переименовывается в `KZ-EPP-<дата-время>`.

---

## 12. CI

### GitHub Actions

| Workflow | Когда | Что делает |
|---|---|---|
| [`ci.yml`](.github/workflows/ci.yml) | push в `main`, pull request | `mvnw verify javadoc:javadoc` на Ubuntu, Temurin 25; отчёты surefire сохраняются как артефакт |
| [`release.yml`](.github/workflows/release.yml) | тег `v*` | проверяет, что тег равен `v<project.version>`; собирает `-Pwindows-package` на Windows (с тестами); публикует GitHub Release с `KZ-EPP.zip` и `.sha256`; описание берётся из раздела [`CHANGELOG.md`](CHANGELOG.md) этой версии |
| [`security-audit.yml`](.github/workflows/security-audit.yml) | по понедельникам, вручную | OWASP dependency-check; секрет `NVD_API_KEY`; база NVD кэшируется |
| [`dependabot.yml`](.github/dependabot.yml) | еженедельно | PR с обновлениями Maven-зависимостей (группы Vaadin, Spring, плагины) и actions; KalkanCrypt исключён |

Условия публикации релиза: тег `vX.Y.Z` совпадает с `v<project.version>`, в `CHANGELOG.md` есть раздел `## [X.Y.Z]`. Версия задаётся в `<version>` корневого `pom.xml` и в `<parent><version>` каждого модуля.

### GitLab CI

[`.gitlab-ci.yml`](.gitlab-ci.yml), образ `eclipse-temurin:25-jdk`, локальный Maven-репозиторий кэшируется.

| Job | Stage | Когда | Команда | Артефакты |
|---|---|---|---|---|
| `build-client` | build | каждый коммит | `mvnw -DskipTests -pl epp-client-web -am package` | `epp-client-web-*.jar`, 7 дней |
| `test` | test | каждый коммит | `mvnw verify` | JUnit XML |
| `dependency-audit` | security | по расписанию и на тегах | `mvnw -DskipTests -Psecurity-audit verify dependency-check:aggregate` | `target/security/`, 30 дней |

`NVD_API_KEY` — masked-переменная CI/CD; без неё загрузка NVD выполняется с ограничением скорости.

---

## 13. Тесты

Тесты не обращаются к серверам реестра. В `EppClientSessionTest` и `AutomaticPollTest` EPP-ответы формирует сервер на loopback-интерфейсе (`ServerSocket`, фреймы RFC 5734) по заданному сценарию.

| Тест | Проверяемое поведение |
|---|---|
| [`EppClientSessionTest`](epp-client-core/src/test/java/kz/newt/eppclient/EppClientSessionTest.java) | после недекодируемого ответа сессия остаётся аутентифицированной; закрывается, если ответ завершает сессию или получен на `login`; `EppWireExchange` хранит оба документа и идентификатор сообщения для `ack` |
| [`ResponseDecodingTest`](epp-client-core/src/test/java/kz/newt/eppclient/xml/ResponseDecodingTest.java) | `poll`: состояние очереди и данные pending action, сообщение без `count` или с некорректной датой, пустая очередь, сообщение без идентификатора; ответ, завершающий сессию; отклонение недекодируемого ответа и недопустимого кода результата; чтение сырых кодов без исключений |
| [`AccountStoreTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/AccountStoreTest.java) | `accounts.sqlite`: сохранение настроек сеанса без перезаписи учётных данных и TLS; импорт профилей и файла секретов прежних версий; шаблон без учётных данных остаётся в `profiles`; регистр логина; удаление учётной записи; пароли старой схемы с зарезервированными префиксами; конфликт при импорте |
| [`AutomaticPollTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/AutomaticPollTest.java) | сохранение сообщения до `ack` без дублирования при повторе; при ошибке записи сообщение остаётся в реестре; автоматический `poll` выключен по умолчанию; запуск при входе; повторное подключение закрытой сессии с сохранённой учётной записью; привязка сообщений к сессии; смена адреса сервера при переподключении |
| [`CadesTimestampTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/CadesTimestampTest.java) | хеш Streebog для метки времени; идентификаторы KalkanCrypt; порядок нескольких подписантов; PEM-блок из NCALayer; замена метки RSA с сохранением прочих неподписанных атрибутов; отклонение метки другой политики, метки по другим данным, присоединённой подписи и данных не в формате CMS; ответы службы меток времени; выбор тестовой службы для OTE |
| [`SignatureHashTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/SignatureHashTest.java) | пробелы и PEM-обёртка не изменяют хеш; `signatureHash` в форме, вычисляемой реестром |
| [`DpapiTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/DpapiTest.java) | шифрование и расшифровка DPAPI; отклонение повреждённого значения. `@EnabledOnOs(OS.WINDOWS)`; тест пропускается, если `crypt32.dll` недоступна |
| [`RdapServiceBaseTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/session/RdapServiceBaseTest.java) | имена `.kz` без указанного адреса — RDAP `.kz`; прочие зоны, некорректные имена и поиск — IANA bootstrap; указанный адрес имеет приоритет |
| [`JournalExportTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/ui/JournalExportTest.java) | пустые строки внутри XML сохраняются, секреты маскируются; парные документы сохраняют метки |
| [`NcaLayerTest`](epp-client-web/src/test/java/kz/newt/eppclient/web/ui/NcaLayerTest.java) | скрипт запрашивает у NCALayer (`wss://127.0.0.1:13579/`) отсоединённую CMS без метки времени; причины отказа преобразуются в сообщения оператору |

```powershell
.\mvnw.cmd -B -ntp test
```

```powershell
.\mvnw.cmd -B -ntp -pl epp-client-core test "-Dtest=EppClientSessionTest"
```

---

## 14. Инварианты безопасности

| Инвариант | Где обеспечивается |
|---|---|
| Проверка имени хоста TLS всегда включена | [`EppClientConfig.TlsConfig`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java#L328), [`EppTransport`](epp-client-core/src/main/java/kz/newt/eppclient/internal/EppTransport.java#L83) |
| EPP без TLS — только при явном `allowPlaintextForOte` | [`EppClientConfig.java#L30`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java#L30) |
| Изменяющие команды не повторяются автоматически | [`EppClient.execute`](epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L298), [`EppConnectionService`][EppConnectionService] |
| XML разбирается без DTD, внешних сущностей и XInclude | [`SecureXml`](epp-client-core/src/main/java/kz/newt/eppclient/xml/SecureXml.java#L24) |
| Секреты маскируются в журнале и диагностике | [`XmlRedactor`](epp-client-core/src/main/java/kz/newt/eppclient/xml/XmlRedactor.java#L8), [`EppConfigFile.isSecret`](epp-client-core/src/main/java/kz/newt/eppclient/EppConfigFile.java#L177) |
| `authInfo` не попадает в типы ответов | [`response/package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/response/package-info.java) |
| Пароли хранятся под DPAPI текущего пользователя | [`AccountStore`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/AccountStore.java#L50), [`Dpapi`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/Dpapi.java#L19) |
| HTTP-интерфейс слушает только `127.0.0.1`; cookie `HttpOnly`, `SameSite=Strict`; открытие окна — по одноразовому токену | [`application.properties`](epp-client-web/src/main/resources/application.properties), [`LocalAccessFilter`](epp-client-web/src/main/java/kz/newt/eppclient/web/desktop/LocalAccessFilter.java#L24) |
| RDAP — только HTTPS, размер ответа ограничен | [`RdapUris`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapUris.java#L12), [`RdapHttp`](epp-client-rdap/src/main/java/kz/newt/rdap/RdapHttp.java) |
| `private-input/`, `*.p12`, `*.jks`, `*.pem`, `*.key`, `.env` не попадают в Git | [`.gitignore`](.gitignore) |
| Сторонний jar KalkanCrypt проверяется по контрольным суммам, подпись НУЦ РК не изменена | [`lib/README.md`](lib/README.md) |

---

## 15. Стандарты и ссылки

| Документ | Где используется |
|---|---|
| [RFC 5730][rfc5730] — Extensible Provisioning Protocol | `EppClient`, `EppWire`, `SessionXml` |
| [RFC 5731][rfc5731] — Domain Name Mapping | `Domain*`, `DomainWire` |
| [RFC 5732][rfc5732] — Host Mapping | `Host*`, `HostWire` |
| [RFC 5733][rfc5733] — Contact Mapping | `Contact*`, `ContactWire`, `PhoneNumbers` |
| [RFC 5734][rfc5734] — Transport over TCP | `EppTransport`, `EppFrameChannel` |
| [RFC 5910][rfc5910] — DNSSEC Extension | `SecDnsCreate`, `SecDnsUpdate`, `DnssecTools` |
| [RFC 3915][rfc3915] — Grace Period Mapping (RGP) | `RgpRestore`, `RgpWire` |
| [RFC 7480][rfc7480], [RFC 9082][rfc9082], [RFC 9083][rfc9083], [RFC 9224][rfc9224] — RDAP (заменили RFC 7482–7484) | `epp-client-rdap` |
| [RFC 8259][rfc8259] — JSON | `Json` |
| [RFC 5652][rfc5652] — CMS, [RFC 3161][rfc3161] — Time-Stamp Protocol, [ETSI EN 319 122][cades] — CAdES | `DetachedSignature`, `CadesTimestamp` |
| Документация EPP реестра .KZ от 01.06.2026 | `epp-client-kz-2026` |

Используемые технологии: [Spring Boot](https://docs.spring.io/spring-boot/), [Vaadin](https://vaadin.com/docs/latest), [Jakarta XML Binding](https://jakarta.ee/specifications/xml-binding/), [jpackage](https://docs.oracle.com/en/java/javase/25/jpackage/), [OWASP Dependency-Check](https://owasp.org/www-project-dependency-check/), [Spotless](https://github.com/diffplug/spotless).

<!-- Ссылки на исходники -->
[EppSessionFactory]: epp-client-core/src/main/java/kz/newt/eppclient/EppSessionFactory.java#L40
[EppClient]: epp-client-core/src/main/java/kz/newt/eppclient/EppClient.java#L24
[EppProfile]: epp-client-core/src/main/java/kz/newt/eppclient/profile/EppProfile.java#L11
[EppProfileProvider]: epp-client-core/src/main/java/kz/newt/eppclient/profile/EppProfileProvider.java#L4
[Kz2026Profile]: epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/Kz2026Profile.java#L23
[KzCommandFactory]: epp-client-kz-2026/src/main/java/kz/newt/eppclient/kz/v2026/KzCommandFactory.java#L34
[RdapClient]: epp-client-rdap/src/main/java/kz/newt/rdap/RdapClient.java#L40
[PublicDomainLookup]: epp-client-rdap/src/main/java/kz/newt/rdap/PublicDomainLookup.java#L17
[EppClientWebApplication]: epp-client-web/src/main/java/kz/newt/eppclient/web/EppClientWebApplication.java#L16
[EppConnectionService]: epp-client-web/src/main/java/kz/newt/eppclient/web/session/EppConnectionService.java#L59

<!-- Стандарты -->
[rfc5730]: https://www.rfc-editor.org/rfc/rfc5730
[rfc5731]: https://www.rfc-editor.org/rfc/rfc5731
[rfc5732]: https://www.rfc-editor.org/rfc/rfc5732
[rfc5733]: https://www.rfc-editor.org/rfc/rfc5733
[rfc5734]: https://www.rfc-editor.org/rfc/rfc5734
[rfc5910]: https://www.rfc-editor.org/rfc/rfc5910
[rfc3915]: https://www.rfc-editor.org/rfc/rfc3915
[rfc7480]: https://www.rfc-editor.org/rfc/rfc7480
[rfc9082]: https://www.rfc-editor.org/rfc/rfc9082
[rfc9083]: https://www.rfc-editor.org/rfc/rfc9083
[rfc9224]: https://www.rfc-editor.org/rfc/rfc9224
[rfc8259]: https://www.rfc-editor.org/rfc/rfc8259
[rfc5652]: https://www.rfc-editor.org/rfc/rfc5652
[rfc3161]: https://www.rfc-editor.org/rfc/rfc3161
[cades]: https://www.etsi.org/deliver/etsi_en/319100_319199/31912201/
