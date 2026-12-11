# Java EPP Client Library

Java-библиотека EPP-клиента для регистраторов доменов .KZ и .ҚАЗ. Она подключается к EPP-серверу реестра, ведёт сеанс и отправляет команды над доменами, контактами и хостами, а ответы возвращает в виде типизированных Java-объектов. На основе библиотеки в этом же репозитории собирается настольный веб-клиент (раздел 2).

- EPP по RFC 5730–5734: транспорт поверх TCP/TLS, команды и ответы для доменов, контактов и хостов.
- DNSSEC (secDNS-1.1, RFC 5910).
- Профиль реестра .KZ `v1` (документация реестра от 01.06.2026): расширения contact-ext, kz-law-ext, srvloc, сведения об учётной записи, правила реестра.

| Модуль               | Назначение                                                                                 |
| -------------------- | ------------------------------------------------------------------------------------------ |
| `epp-client-core`    | библиотека EPP: транспорт RFC 5734, команды и ответы RFC 5730–5733, DNSSEC (RFC 5910) |
| `epp-client-profile` | профиль реестра .KZ `v1`: расширения и правила реестра                                     |
| `epp-client-web`     | веб-клиент на основе библиотеки: настольное приложение и сборка Windows-exe (раздел 2)     |

## 1. Библиотека

### 1.1. Подключение к своему проекту

Нужен JDK 25: библиотека собрана под Java 25. Maven устанавливать не нужно, в репозитории есть Maven Wrapper (`mvnw.cmd`). Команды выполняются в PowerShell из корня репозитория.

Сначала установите библиотеку в локальный репозиторий Maven `~\.m2`:

```powershell
.\mvnw.cmd -B -ntp -pl epp-client-profile -am install
```

Затем добавьте в свой проект одну зависимость: ядро и JAXB подтягиваются транзитивно.

```xml
<dependency>
    <groupId>kz.kaznic.eppclient</groupId>
    <artifactId>epp-client-profile</artifactId>
    <version>1.0.0</version>
</dependency>
```

Профиль .KZ находится автоматически (`ServiceLoader`), если этот модуль есть в classpath. После изменений в коде библиотеки повторите `install`, иначе ваш проект соберётся со старыми jar из `~\.m2`.

Адрес и порт сервера (их выдаёт реестр), логин и пароль примеры ниже берут из переменных окружения:

```powershell
$env:EPP_HOST = "<адрес сервера>"; $env:EPP_PORT = "<порт>"
$env:EPP_LOGIN = "<логин>"; $env:EPP_PASSWORD = "<пароль>"
```

### 1.2. Пример: проверка доступности и сведения о домене

```java
import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.EppClientConfig;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppSessionFactory;
import kz.kaznic.eppclient.profile.v1.Profile;
import kz.kaznic.eppclient.response.Availability;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.DomainInfoResult;

public class CheckAndInfo {
    public static void main(String[] args) throws Exception {
        EppClientConfig config = EppClientConfig.builder()
                .host(System.getenv("EPP_HOST"))
                .port(Integer.parseInt(System.getenv().getOrDefault("EPP_PORT", "700")))
                // TLS включён по умолчанию; тестовый сервер без TLS: .tls(false).allowPlaintextForOte(true)
                .credentials(System.getenv("EPP_LOGIN"), System.getenv("EPP_PASSWORD"))
                .profile(new Profile())  // профиль .KZ v1
                .build();

        // open(): соединение, greeting и выбор профиля; вход — отдельный шаг
        try (EppClient epp = new EppSessionFactory().open(config)) {
            System.out.println("Сервер: " + epp.greeting().serverId() + ", профиль " + epp.profile().version());
            EppReply<Void> login = epp.login();
            if (!login.isSuccess()) {
                System.out.println("Вход отклонён: " + login.result().code() + " " + login.result().message());
                return;
            }

            EppReply<CheckResult> check = epp.execute(
                    epp.commands().domainCheck().name("example.kz").name("my-new-site.kz").build());
            for (Availability item : check.data().items())
                System.out.println(item.id() + (item.available() ? " — свободен" : " — занят: " + item.reason()));

            for (String name : new String[] {"example.kz", "my-new-site.kz"}) {
                EppReply<DomainInfoResult> info = epp.execute(epp.commands().domainInfo().name(name).build());
                if (info.isSuccess()) {
                    DomainInfoResult d = info.data();
                    System.out.println(d.name() + ": статусы " + d.statuses() + ", NS " + d.nameservers()
                            + ", до " + d.expiresAt());
                } else { // отказ реестра — это данные, а не исключение
                    System.out.println(name + ": " + info.result().code() + " " + info.result().message());
                }
            }
            epp.logout();
        }
    }
}
```

Пример вывода (локальный тестовый EPP-сервер; ответы реального реестра будут другими):

```
Сервер: <имя сервера>, профиль v1
example.kz — занят: In use
my-new-site.kz — свободен
example.kz: статусы [ok], NS [ns1.example.kz, ns2.example.kz], до 2027-01-01T00:00:00Z
my-new-site.kz: 2303 Object does not exist
```

В первой строке — название сервера из его greeting и выбранный профиль.

### 1.3. Пример: регистрация домена с предпросмотром XML

`preview()` показывает XML запроса без отправки (пароли заменены на `***`), а правила реестра проверяются ещё до неё. Это удобно, чтобы проверить команду перед изменением данных реестра.

```java
import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.EppClientConfig;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppSessionFactory;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.profile.v1.Profile;
import kz.kaznic.eppclient.response.CreatedResult;

public class CreateDomain {
    public static void main(String[] args) throws Exception {
        EppClientConfig config = EppClientConfig.builder()
                .host(System.getenv("EPP_HOST"))
                .port(Integer.parseInt(System.getenv().getOrDefault("EPP_PORT", "700")))
                .credentials(System.getenv("EPP_LOGIN"), System.getenv("EPP_PASSWORD"))
                .profile(new Profile())
                .build();

        try (EppClient epp = new EppSessionFactory().open(config)) {
            if (!epp.login().isSuccess()) return;

            DomainCreate create = epp.commands().domainCreate()
                    .name("my-new-site.kz")
                    .years(1)
                    .registrant("CONTACT-1")          // контакт должен уже существовать в реестре
                    .nameserver("ns1.example.kz")
                    .nameserver("ns2.example.kz")
                    .authInfo("Str0ng-AuthInfo")
                    .build();
            System.out.println(epp.preview(create)); // ничего не отправляется

            EppReply<CreatedResult> reply = epp.execute(create);
            if (reply.isSuccess())
                System.out.println("Создан " + reply.data().id() + ", до " + reply.data().expiresAt());
            else
                System.out.println("Отказ: " + reply.result().code() + " " + reply.result().message());
            epp.logout();
        }
    }
}
```

### 1.4. Пример: разбор очереди сообщений (poll)

Настройки здесь задаются теми же ключами, что в `config.example.properties`.

```java
import java.nio.file.Path;
import java.util.Properties;
import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.EppClientConfig;
import kz.kaznic.eppclient.EppConfigFile;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppSessionFactory;
import kz.kaznic.eppclient.response.PollResult;

public class PollQueue {
    public static void main(String[] args) throws Exception {
        Properties settings = new Properties();
        settings.setProperty("server.host", System.getenv("EPP_HOST"));
        settings.setProperty("server.port", System.getenv().getOrDefault("EPP_PORT", "700"));
        settings.setProperty("server.profile", "v1");
        settings.setProperty("server.tls", "true"); // тестовый сервер без TLS: "false"
        settings.setProperty("server.allowPlaintextForOte", "false"); // и здесь "true"
        settings.setProperty("credentials.login", System.getenv().getOrDefault("EPP_LOGIN", ""));
        settings.setProperty("credentials.password", System.getenv().getOrDefault("EPP_PASSWORD", ""));
        // второй аргумент — каталог, от которого считаются относительные пути tls.keyStore/trustStore
        EppClientConfig config = EppConfigFile.parseClient(settings, Path.of("."));

        try (EppClient epp = new EppSessionFactory().open(config)) {
            if (!epp.login().isSuccess()) return;
            while (true) {
                EppReply<PollResult> req = epp.execute(epp.commands().poll().request().build());
                int code = req.result().code();
                if (code == 1300) { // 1300 — очередь пуста
                    System.out.println("Очередь пуста");
                    break;
                }
                if (code != 1301) { // 1301 — есть сообщение; иное — ошибка
                    System.out.println("poll: " + code + " " + req.result().message());
                    break;
                }
                PollResult message = req.data();
                System.out.println("Сообщение " + message.messageId() + " от " + message.queuedAt()
                        + ": " + message.message() + " (в очереди: " + message.count() + ")");
                // сначала сохраните сообщение у себя: ack удаляет его из очереди
                EppReply<PollResult> ack = epp.execute(epp.commands().poll().acknowledge(message.messageId()).build());
                System.out.println("ack: " + ack.result().code() + " " + ack.result().message());
                if (!ack.isSuccess()) break;
            }
            epp.logout();
        }
    }
}
```

Пример вывода (локальный тестовый EPP-сервер):

```
Сообщение 101 от 2026-12-01T10:00:00Z: Transfer requested. (в очереди: 1)
ack: 1000 Command completed successfully
Очередь пуста
```

### 1.5. Советы

- **Профиль задаётся явно:** `.profile(new Profile())` — объект профиля .KZ версии `v1` (импорт `kz.kaznic.eppclient.profile.v1.Profile`). В файле настроек тот же профиль задаётся его версией: `server.profile=v1` (регистр не важен); `EppConfigFile` находит по ней установленный профиль, а неизвестное значение отклоняет со списком установленных профилей. Без профиля `open()` ещё до подключения бросает `IllegalArgumentException: Explicit server.profile is required before connecting`.
- **TLS.** По умолчанию TLS включён, порт — 700. Без TLS логин, пароль и данные идут открытым текстом, поэтому так можно подключаться только к тестовому серверу (OT&E); с боевым сервером реестра — только TLS. Для сервера без TLS нужны оба вызова, `tls(false)` и `allowPlaintextForOte(true)`, иначе `build()` бросит исключение. Подключение по TLS к серверу без TLS заканчивается ошибкой `SSLException: Unsupported or unrecognized SSL message`.
- **Жизненный цикл:** `open()` читает greeting и ничего не отправляет (`CONNECTED`) → `login()` (`AUTHENTICATED`) → `logout()` (`CLOSED`). `execute()` до входа бросает `IllegalStateException`. `close()` закрывает сокет без logout, поэтому используйте try-with-resources и вызывайте `logout()` явно.
- **Отказ реестра — не исключение.** Проверяйте `reply.isSuccess()` и `reply.result().code()` (например, 2303 «Object does not exist»). Исключения означают ошибку ввода, сети или разбора ответа. О сообщениях в очереди сервер может сообщить в ответе на любую команду: смотрите `reply.messageQueue()`.
- **Проверка до отправки.** Правила реестра проверяются до отправки: только зоны .kz и .ҚАЗ (`Domain example.com is outside the registry zones .kz and .қаз`), латиница в данных контакта (с подсказкой: `Иван Петров` → `suggested: Ivan Petrov`), registrant обязателен для `domain:create`. Кириллические имена переводятся в A-label: `пример.қаз` → `xn--e1afmkfd.xn--80ao21a`.
- **Одна сессия — один поток:** `EppClient` не потокобезопасен.
- **Без автоповторов:** после сетевой ошибки сессия закрывается, а изменяющая команда не повторяется — её результат на сервере неизвестен. Перед повтором проверьте объект командой `info`.
- **Учётные данные** храните вне кода. `private-input`, ключи (`*.p12`, `*.jks`, `*.pem`, `*.key`) и `.env` исключены из Git.

### 1.6. Сборка и тесты библиотеки

```powershell
# компиляция, тесты, проверка форматирования (Spotless) и javadoc
.\mvnw.cmd -B -ntp -pl epp-client-core,epp-client-profile verify
```

Тесты (JUnit) лежат в `src/test` каждого модуля и не требуют сети: EPP-сервер для них поднимается на `127.0.0.1`. Исправить форматирование — командой `.\mvnw.cmd spotless:apply`.

```powershell
# аудит зависимостей на известные уязвимости (OWASP dependency-check, база NVD)
.\mvnw.cmd -B -ntp -Psecurity-audit verify dependency-check:aggregate
```

Отчёт — в `target\security\`. Первый запуск скачивает базу NVD и идёт долго; с ключом NVD в переменной окружения `NVD_API_KEY` — быстрее.

## 2. Веб-клиент

Из модуля `epp-client-web` собирается настольное приложение для работы с реестром без программирования. Это Spring Boot + Vaadin: интерфейс открывается в браузере на `127.0.0.1`, а EPP-соединение с реестром устанавливается само. Приложение можно собрать как jar или как Windows-exe со встроенной JRE.

### 2.1. Что нужно для сборки

- JDK 25 не ниже 25.0.1 (рекомендуется последнее обновление 25: в exe встраивается его JRE);
- Windows x64;
- Git и интернет при первой сборке: Maven Wrapper скачивает Maven 3.9.15, Maven — зависимости, плагин Vaadin — Node.js и npm-пакеты фронтенда. Устанавливать Maven не нужно.

```powershell
git clone <адрес репозитория>
cd <каталог репозитория>
java -version   # 25.x
```

### 2.2. Сборка

Команды выполняются в PowerShell из корня репозитория. Параметры `-D…` пишите в кавычках.

```powershell
# jar приложения + проверка форматирования (Spotless)
.\mvnw.cmd -B -ntp -pl epp-client-web -am verify
```

Результат: `epp-client-web\target\epp-client-web-1.0.0.jar`.

```powershell
# Windows-приложение: exe со встроенной JRE (jpackage) и архив релиза
.\mvnw.cmd -B -ntp -Pwindows-package -pl epp-client-web -am package
```

Результат в `epp-client-web\target\windows-image\`:

- `EPP-Client\` — готовое приложение: `EPP-Client.exe`, `EPP-Client-Debug.exe` (тот же запуск с консолью для журнала), `app\` (jar приложения), `runtime\` (встроенная JRE) и `private-input\profiles\server.properties` (шаблон сервера);
- `EPP-Client.zip` — архив каталога `EPP-Client\` для релиза;
- `EPP-Client.zip.sha256` — контрольная сумма SHA-256 архива.

Если из прежнего `EPP-Client\` уже запускали приложение и в его `private-input` появились свои данные, каталог не удаляется, а переименовывается в `EPP-Client-<дата>-<время>`.

В exe встраивается JRE того JDK, которым запущен Maven. Если он старше `25.0.1`, сборка останавливается; порог меняется параметром `"-Dwindows.minJdk=<версия>"`.

### 2.3. Установка на ПК

Для работы нужен только архив `EPP-Client.zip`. Распакуйте его и запустите `EPP-Client.exe`. Java устанавливать не нужно: JRE уже лежит в `runtime\`. Файлы внутри каталога не перемещать. Проверка целостности архива:

```powershell
(Get-FileHash .\EPP-Client.zip -Algorithm SHA256).Hash   # должно совпасть с EPP-Client.zip.sha256
```

### 2.4. Запуск

**exe.** `EPP-Client.exe` стартует за пару секунд и открывает браузер с интерфейсом (`http://127.0.0.1:8080`). Ссылка содержит одноразовый токен; без него сервер отвечает 403. Повторный запуск не создаёт второй экземпляр, а снова открывает окно. В диспетчере задач у exe два процесса: лаунчер и JVM.

**jar.**

```powershell
java --enable-native-access=ALL-UNNAMED -jar .\epp-client-web\target\epp-client-web-1.0.0.jar
```

- Если порт 8080 занят: `--server.port=8081` (в конце команды jar или после `EPP-Client.exe`).
- Каталог настроек для jar: `"-Depp.configDirectory=<путь>"` перед `-jar`. Без него берётся `.\private-input` от рабочего каталога, если его нет — существующий `..\private-input`, а если нет обоих, создаётся `.\private-input`.

**Завершение:** кнопка выключения в карточке сеанса (слева внизу) или «Завершить сеанс» на форме входа. При закрытии журнал обмена очищается, поэтому в окне подтверждения есть ссылка «Выгрузить журнал обмена (ZIP)». Если закрыть последнее окно браузера, приложение завершится само (в проверке — примерно через 3 минуты).

**Каталог настроек `private-input`** (исключён из Git; у exe лежит рядом с ним):

```
private-input\
├── accounts.sqlite         учётные записи: сервер, порт, TLS, логин, пароль
├── profiles\*.properties   шаблоны серверов без логина; «Добавить» берёт настройки из первого
├── poll-messages.sqlite    архив сообщений реестра (poll)
└── object-history.sqlite   история успешных create, update, delete, renew
```

**Хранение паролей.** В Windows пароли в `accounts.sqlite` шифруются через DPAPI и читаются только под той же учётной записью Windows. В Linux и macOS DPAPI нет: пароли лежат открытым текстом, а защита — только права `0600` на файл (ставятся по возможности, ошибки не выводятся). Используйте там зашифрованный диск и не давайте другим пользователям доступа к каталогу `private-input`.

**Локальная защита.** Ссылка запуска с одноразовым токеном передаётся браузеру аргументом командной строки, поэтому на общем сервере (RDP, терминальный сервер) другой пользователь может увидеть её в списке процессов. Токен одноразовый и привязан к случайному имени хоста `*.localhost`, но на многопользовательской машине приложение лучше не запускать. Адрес `/local/reopen` не требует входа: любой локальный процесс может отправить туда POST, и тогда откроется ещё одно окно браузера.

Файл `.properties` с логином и паролем (формат — `config.example.properties`), положенный в `profiles\`, импортируется в `accounts.sqlite` при запуске или по кнопке «Обновить список» и переносится в `private-input\old`.

### 2.5. Работа в приложении

1. **Учётная запись.** «Добавить» → логин и пароль. Адрес и порт EPP-сервера выдаёт реестр; если один раз прописать их в шаблоне `private-input\profiles\server.properties`, они будут подставляться сами. Для тестового сервера без TLS снимите флажок «TLS-соединение». Затем «Войти»; в шапке появится «СЕАНС АКТИВЕН».
2. **Команда.** Слева выберите группу, сверху — вкладку операции. По полям формы сразу строится XML в панели «XML-запрос»; его можно отредактировать и отправить кнопкой «Отправить XML».
3. **Отправка** — «Отправить запрос». Ошибки ввода показываются до отправки. Команды, меняющие данные реестра, сначала открывают окно подтверждения с описанием последствий.
4. **Результат** появляется в «Журнале обмена»: код, пояснение, разобранные поля и исходный XML. «Выгрузить журнал» сохраняет его в ZIP.

| Группа | Операции |
|---|---|
| Домены | check, info, create, update, status, renew, transfer, delete |
| Контакты | check, info, create, update, status, transfer, delete |
| Хосты | check, info, create, update, delete |
| Очередь poll | req, ack |
| Учётная запись | info: баланс, кредитный лимит, заблокированная сумма |
| Инструменты | translit (транслитерация по таблицам реестра), sign-doc и sign-send (подпись подтверждения личности регистранта: NCALayer с меткой времени ГОСТ 2015 от НУЦ РК или готовый CMS-файл) |
| Сеанс | hello, passwd (смена пароля EPP) |

Пример сеанса из журнала (локальный тестовый EPP-сервер; ответы реального реестра будут другими):

```
domain:check · example.kz, my-new-site.kz   1000 OK   example.kz — занят (In use); my-new-site.kz — свободен
domain:info  · example.kz                   1000 OK   статус ok; NS ns1.example.kz, ns2.example.kz; срок действия 2027-01-01
poll:req                                    1301 OK   в записи журнала — кнопка «Подтвердить (ack)»
poll:ack     · 101                          1000 OK   после окна «Сообщение будет удалено из очереди…»
```

В поле имени для `check` можно указать несколько доменов через запятую. В «Настройках входа» включается автоматический опрос очереди (по умолчанию выключен; интервал 5–1440 минут, по умолчанию 15). Клиент сначала сохраняет сообщение в `poll-messages.sqlite`, а `ack` отправляет только после успешной записи. Архив открывает кнопка «Сообщения реестра».

## 3. Частые проблемы

| Симптом | Что делать |
|---|---|
| `Unsupported or unrecognized SSL message` | сервер работает без TLS. Отключать TLS можно только для тестового сервера (OT&E): снимите флажок «TLS-соединение» или используйте `tls(false)` + `allowPlaintextForOte(true)`. С боевым сервером реестра работайте только по TLS: если ошибка появилась там, проверьте адрес и порт |
| в своём проекте не находятся классы `kz.kaznic.eppclient…` | повторите `install` из раздела 1.1; зависимость — `epp-client-profile` |
| «Порт 8080 занят другим приложением…» | запустите с `--server.port=8081` |
| `http://127.0.0.1:8080` в браузере отвечает «Open this application with the local launcher.» | открывайте окно через exe или jar: нужен адрес с одноразовым токеном |
| exe не запускается или окно не открывается | запустите `EPP-Client-Debug.exe`: журнал будет в консоли |
| сборка exe: «The build JDK … is older than the required 25.0.1» | обновите JDK 25 или осознанно задайте `"-Dwindows.minJdk=<версия>"` |
| «Метка времени не получена» | Клиент не достучался до сервиса меток НУЦ РК: `test.pki.gov.kz/tsp/` для OT&E, `tsp.pki.gov.kz` для боевого реестра. Проверьте доступ с этого ПК по HTTP (прокси, файрвол) и повторите подписание |
| «TSP: Untrusted timestamp certificate chain» в статусе домена | Подпись отправлена с меткой не той политики или не того сервиса. Клиент сам ставит метку ГОСТ 2015 (`1.2.398.3.3.2.6.4`); подпишите документ заново через sign-doc и отправьте sign-send |

## 4. Лицензия

MIT. Полный текст — в [LICENSE](./LICENSE). Встроенные в веб-клиент шрифты JetBrains Mono и Manrope распространяются по SIL Open Font License (`epp-client-web/src/main/resources/META-INF/resources/fonts/*-OFL.txt`).
