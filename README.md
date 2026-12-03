# EPP Client для реестра .KZ 


Клиент EPP для регистраторов доменов .KZ и .ҚАЗ: Java-библиотека и настольное приложение на её основе. Приложение (Spring Boot + Vaadin) открывается в браузере на `127.0.0.1`, а EPP-соединение с реестром устанавливает само.

| Модуль                  | Назначение                                                                                 |
| ----------------------- | ------------------------------------------------------------------------------------------ |
| `epp-client-core`       | библиотека EPP: транспорт RFC 5734, команды и ответы RFC 5730–5733, DNSSEC (RFC 5910), RGP |
| `epp-client-profile-kz` | профиль реестра .KZ `kz:2026` (метка `v1`): расширения и правила реестра                   |
| `epp-client-rdap`       | RDAP-клиент для публичного поиска доменов                                                  |
| `epp-client-web`        | настольное приложение и сборка Windows-exe                                                 |

## 1. Установка на ПК

**Пользователю** нужен только архив `EPP-Client.zip` (как его собрать — в разделе 2). Распакуйте его и запустите `EPP-Client.exe`. Java устанавливать не нужно: JRE уже лежит в `runtime\`. Файлы внутри каталога не перемещайте. Проверка целостности архива:

```powershell
(Get-FileHash .\EPP-Client.zip -Algorithm SHA256).Hash   # должно совпасть с EPP-Client.zip.sha256
```

**Разработчику** нужны:

- Windows (проверено на Windows 11 x64; exe собирается только в Windows);
- JDK 25 (проверено на 25.0.4; для сборки exe — не ниже 25.0.2);
- Git и интернет при первой сборке: Maven Wrapper скачивает Maven 3.9.15, Maven — зависимости, плагин Vaadin — Node.js и npm-пакеты фронтенда. Устанавливать Maven не нужно.

```powershell
git clone https://github.com/kaznic3/java-epp-client-library.git
cd java-epp-client-library
java -version   # 25.x
```

## 2. Сборка

Команды выполняются в PowerShell из корня репозитория. Параметры `-D…` пишите в кавычках.

```powershell
# jar приложения + 59 модульных тестов + проверка форматирования (Spotless)
.\mvnw.cmd -B -ntp -pl epp-client-web -am verify
```

Результат: `epp-client-web\target\epp-client-web-0.1.6.jar` (≈48 МБ, версия записана в манифест). Тесты не обращаются к реестру: EPP-ответы им отдаёт локальный сервер на `127.0.0.1`. Пропустить тесты можно параметром `"-DskipTests"`, исправить форматирование — командой `.\mvnw.cmd spotless:apply`.

```powershell
# Windows-приложение: exe со встроенной JRE (jpackage) и архив релиза
.\mvnw.cmd -B -ntp -Pwindows-package -pl epp-client-web -am package
```

Результат в `epp-client-web\target\windows-image\`:

```
EPP-Client\
├── EPP-Client.exe                         приложение
├── EPP-Client-Debug.exe                   то же с окном консоли (журнал для диагностики)
├── app\, runtime\                         jar и встроенная JRE
└── private-input\profiles\testepp.properties   шаблон тестового сервера
EPP-Client.zip, EPP-Client.zip.sha256      архив релиза (≈83 МБ) и его контрольная сумма
```

В exe встраивается JRE того JDK, которым запущен Maven. Если он старше `25.0.2`, сборка останавливается; порог меняется параметром `"-Dwindows.minJdk=<версия>"`.

```powershell
# библиотека (core, profile-kz, rdap) в локальный репозиторий ~\.m2 — для подключения в свои проекты
.\mvnw.cmd -B -ntp -pl epp-client-profile-kz,epp-client-rdap -am install "-DskipTests"
```

## 3. Запуск

**exe.** `EPP-Client.exe` стартует за пару секунд и открывает браузер с интерфейсом (`http://127.0.0.1:8080`). Ссылка содержит одноразовый токен; без него сервер отвечает 403. Повторный запуск не создаёт второй экземпляр, а снова открывает окно. В диспетчере задач у exe два процесса: лаунчер и JVM.

**jar.**

```powershell
java --enable-native-access=ALL-UNNAMED -jar .\epp-client-web\target\epp-client-web-0.1.6.jar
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
└── object-history.sqlite   история успешных create, update, delete, renew, restore
```

Файл `.properties` с логином и паролем (формат — `config.example.properties`), положенный в `profiles\`, импортируется в `accounts.sqlite` при запуске или по кнопке «Обновить список» и переносится в `private-input\old`.

## 4. Команды в приложении

1. **Учётная запись.** «Добавить» → логин и пароль. Сервер, порт и TLS подставляются из шаблона (в exe — `testepp.nic.kz:3121` без TLS). Затем «Войти»; в шапке появится «СЕАНС АКТИВЕН».
2. **Команда.** Слева выберите группу, сверху — вкладку операции. По полям формы сразу строится XML в панели «XML-запрос»; его можно отредактировать и отправить кнопкой «Отправить XML».
3. **Отправка** — «Отправить запрос». Ошибки ввода показываются до отправки. Команды, меняющие данные реестра, сначала открывают окно подтверждения с описанием последствий.
4. **Результат** появляется в «Журнале обмена»: код, пояснение, разобранные поля и исходный XML. «Выгрузить журнал» сохраняет его в ZIP.

| Группа | Операции |
|---|---|
| Домены | check, info, create, update, status, renew, transfer, restore (RGP), delete |
| Контакты | check, info, create, update, status, transfer, delete |
| Хосты | check, info, create, update, delete |
| Очередь poll | req, ack |
| Учётная запись | info: баланс, кредитный лимит, заблокированная сумма |
| Инструменты | translit (транслитерация по таблицам реестра), sign-doc и sign-send (подпись подтверждения личности регистранта: NCALayer или готовый CMS-файл), rdap |
| Сеанс | hello, passwd (смена пароля EPP) |

Пример сеанса из журнала (локальный тестовый EPP-сервер; ответы реального реестра будут другими):

```
domain:check · nic.kz, my-new-site.kz   1000 OK   nic.kz — занят (In use); my-new-site.kz — свободен
domain:info  · nic.kz                   1000 OK   статус ok; NS ns1.nic.kz, ns2.nic.kz; срок действия 2027-01-01
poll:req                                1301 OK   в записи журнала — кнопка «Подтвердить (ack)»
poll:ack     · 101                      1000 OK   после окна «Сообщение будет удалено из очереди…»
```

В поле имени для `check` можно указать несколько доменов через запятую. «Поиск домена» в шапке выполняет публичный RDAP-запрос к `rdap.nic.kz`. В «Настройках входа» включается автоматический опрос очереди (по умолчанию выключен; интервал 5–1440 минут, по умолчанию 15). Клиент сначала сохраняет сообщение в `poll-messages.sqlite`, а `ack` отправляет только после успешной записи. Архив открывает кнопка «Сообщения реестра».

## 5. Библиотека в своём проекте

После `install` (раздел 2) достаточно одной зависимости: ядро и JAXB подтягиваются транзитивно. Библиотека собрана под Java 25, поэтому проекту нужен JDK 25.

```xml
<dependency>
    <groupId>kz.nic</groupId>
    <artifactId>epp-client-profile-kz</artifactId>
    <version>0.1.6</version>
</dependency>
```

Профиль .KZ находится автоматически (`ServiceLoader`), если этот модуль есть в classpath. Для публичного поиска добавьте `epp-client-rdap` той же версии. Логин и пароль примеры берут из переменных окружения:

```powershell
$env:EPP_LOGIN = "<логин>"; $env:EPP_PASSWORD = "<пароль>"
```

### Пример 1. Проверка доступности и сведения о домене

```java
import kz.nic.eppclient.EppClient;
import kz.nic.eppclient.EppClientConfig;
import kz.nic.eppclient.EppReply;
import kz.nic.eppclient.EppSessionFactory;
import kz.nic.eppclient.profile.ProfilePreference;
import kz.nic.eppclient.response.Availability;
import kz.nic.eppclient.response.CheckResult;
import kz.nic.eppclient.response.DomainInfoResult;

public class CheckAndInfo {
    public static void main(String[] args) throws Exception {
        EppClientConfig config = EppClientConfig.builder()
                .host(System.getenv().getOrDefault("EPP_HOST", "testepp.nic.kz"))
                .port(Integer.parseInt(System.getenv().getOrDefault("EPP_PORT", "3121")))
                .tls(false).allowPlaintextForOte(true)   // тестовый сервер реестра работает без TLS
                .credentials(System.getenv("EPP_LOGIN"), System.getenv("EPP_PASSWORD"))
                .profile(ProfilePreference.parse("v1"))  // профиль .KZ (kz:2026)
                .build();

        // open(): соединение, greeting и выбор профиля; вход — отдельный шаг
        try (EppClient epp = new EppSessionFactory().open(config)) {
            System.out.println("Сервер: " + epp.greeting().serverId() + ", профиль " + epp.profileId());
            EppReply<Void> login = epp.login();
            if (!login.isSuccess()) {
                System.out.println("Вход отклонён: " + login.result().code() + " " + login.result().message());
                return;
            }

            EppReply<CheckResult> check = epp.execute(
                    epp.commands().domainCheck().name("nic.kz").name("my-new-site.kz").build());
            for (Availability item : check.data().items())
                System.out.println(item.id() + (item.available() ? " — свободен" : " — занят: " + item.reason()));

            for (String name : new String[] {"nic.kz", "my-new-site.kz"}) {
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

Вывод на локальном тестовом EPP-сервере (`EPP_HOST=127.0.0.1`, `EPP_PORT=7700`):

```
Сервер: Local mock EPP server, профиль kz:2026
nic.kz — занят: In use
my-new-site.kz — свободен
nic.kz: статусы [ok], NS [ns1.nic.kz, ns2.nic.kz], до 2027-01-01T00:00:00Z
my-new-site.kz: 2303 Object does not exist
```

С `testepp.nic.kz:3121` первая строка будет `Сервер: KazNIC Registry EPP server, профиль kz:2026` (название сервера присылает сам реестр).

### Пример 2. Разбор очереди сообщений (poll)

Настройки здесь задаются теми же ключами, что в `config.example.properties`.

```java
import java.nio.file.Path;
import java.util.Properties;
import kz.nic.eppclient.EppClient;
import kz.nic.eppclient.EppClientConfig;
import kz.nic.eppclient.EppConfigFile;
import kz.nic.eppclient.EppReply;
import kz.nic.eppclient.EppSessionFactory;
import kz.nic.eppclient.response.PollResult;

public class PollQueue {
    public static void main(String[] args) throws Exception {
        Properties settings = new Properties();
        settings.setProperty("server.host", System.getenv().getOrDefault("EPP_HOST", "testepp.nic.kz"));
        settings.setProperty("server.port", System.getenv().getOrDefault("EPP_PORT", "3121"));
        settings.setProperty("server.profile", "v1");
        settings.setProperty("server.tls", "false");
        settings.setProperty("server.allowPlaintextForOte", "true");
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

Вывод на локальном тестовом EPP-сервере:

```
Сообщение 101 от 2026-12-01T10:00:00Z: Transfer requested. (в очереди: 1)
ack: 1000 Command completed successfully
Очередь пуста
```

### Советы

- **Профиль задаётся явно:** `ProfilePreference.parse("v1")` или `"kz:2026"`; прежний ID `kaznic:2026` из сохранённых учётных записей читается как `kz:2026`. Без него `open()` ещё до подключения бросает `IllegalArgumentException: Explicit server.profile is required before connecting`.
- **TLS.** По умолчанию TLS включён, порт — 700. Для сервера без TLS нужны оба вызова, `tls(false)` и `allowPlaintextForOte(true)`, иначе `build()` бросит исключение. Подключение по TLS к серверу без TLS заканчивается ошибкой `SSLException: Unsupported or unrecognized SSL message`.
- **Жизненный цикл:** `open()` читает greeting и ничего не отправляет (`CONNECTED`) → `login()` (`AUTHENTICATED`) → `logout()` (`CLOSED`). `execute()` до входа бросает `IllegalStateException`. `close()` закрывает сокет без logout, поэтому используйте try-with-resources и вызывайте `logout()` явно.
- **Отказ реестра — не исключение.** Проверяйте `reply.isSuccess()` и `reply.result().code()` (например, 2303 «Object does not exist»). Исключения означают ошибку ввода, сети или разбора ответа. О сообщениях в очереди сервер может сообщить в ответе на любую команду: смотрите `reply.messageQueue()`.
- **Проверка до отправки.** `epp.preview(command)` возвращает XML запроса, ничего не отправляя; пароли в нём заменены на `***`. Правила реестра проверяются до отправки: только зоны .kz и .ҚАЗ (`Domain example.com is outside the registry zones .kz and .қаз`), латиница в данных контакта (с подсказкой: `Иван Петров` → `suggested: Ivan Petrov`), registrant обязателен для `domain:create`. Кириллические имена переводятся в A-label: `пример.қаз` → `xn--e1afmkfd.xn--80ao21a`.
- **Одна сессия — один поток:** `EppClient` не потокобезопасен.
- **Без автоповторов:** после сетевой ошибки сессия закрывается, а изменяющая команда не повторяется — её результат на сервере неизвестен. Перед повтором проверьте объект командой `info`.
- **Обновили код — повторите `install`.** Иначе другой проект соберётся со старыми jar из `~\.m2`: при проверке там лежала 0.1.6 со старым пакетом `kz.newt.eppclient`.
- **Учётные данные** храните вне кода. `private-input`, ключи (`*.p12`, `*.jks`, `*.pem`, `*.key`) и `.env` исключены из Git.

## 6. Частые проблемы

| Симптом | Что делать |
|---|---|
| `Unsupported or unrecognized SSL message` | сервер работает без TLS (как `testepp.nic.kz:3121`): снимите флажок «TLS-соединение» или используйте `tls(false)` + `allowPlaintextForOte(true)` |
| «Порт 8080 занят другим приложением…» | запустите с `--server.port=8081` |
| `http://127.0.0.1:8080` в браузере отвечает «Open this application with the local launcher.» | открывайте окно через exe или jar: нужен адрес с одноразовым токеном |
| exe не запускается или окно не открывается | запустите `EPP-Client-Debug.exe`: журнал будет в консоли |
| сборка exe: «The build JDK … is older than the required 25.0.2» | обновите JDK 25 или осознанно задайте `"-Dwindows.minJdk=<версия>"` |
| в своём проекте не находятся классы `kz.nic.eppclient…` | повторите `install` из раздела 2; зависимость — `epp-client-profile-kz` (до переименования — `epp-client-kaznic-2026`) |

## 7. Локальный Maven-репозиторий `lib/maven` (KalkanCrypt)

`lib/maven` — файловый Maven-репозиторий для зависимости, которой нет в Maven Central. Его подключает `epp-client-web/pom.xml` (репозиторий `kalkan-local`, `checksumPolicy=fail`), поэтому сборка и CI работают без дополнительной настройки.

| | |
|---|---|
| Артефакт | `kz.gov.pki.kalkan:kalkancrypt:0.7.6-certified` |
| Источник | SDK НУЦ РК 2.0, файл `Java/provider/kalkancrypt-0.7.6-certified.jar` |
| SHA-1 | `393eed97e30c4ae2d5012f87b5f8db552860fda5` |
| Подпись jar | `META-INF/KNCA.SF`, `META-INF/KNCA.RSA` (НУЦ РК), не изменялась |

Клиент берёт из провайдера ГОСТ 34.11-2015 (512 бит) и ASN.1-структуры CMS/TSP: так к подписи из NCALayer добавляется метка времени ГОСТ 2015. Из SDK в репозиторий взят только этот jar. Новую версию кладут командой ниже, затем меняют `kalkancrypt.version` в `epp-client-web/pom.xml` и удаляют каталог старой версии:

```powershell
$repo = (Resolve-Path .).Path -replace '\\','/'
.\mvnw.cmd -B -ntp -N deploy:deploy-file "-Dfile=SDK 2.0/Java/provider/kalkancrypt-<версия>.jar" "-DgroupId=kz.gov.pki.kalkan" "-DartifactId=kalkancrypt" "-Dversion=<версия>" "-Dpackaging=jar" "-DgeneratePom=true" "-Durl=file:///$repo/lib/maven" "-DrepositoryId=kalkan-local"
```

## 8. CI и безопасность

- `.gitlab-ci.yml`: сборка jar и `verify` (тесты, Spotless, правила зависимостей) на каждый коммит. Проверка зависимостей OWASP dependency-check (профиль `security-audit`, ключ NVD в переменной `NVD_API_KEY`) запускается по расписанию и для тегов.
- Интерфейс слушает только `127.0.0.1` и пускает лишь окно, открытое по одноразовой ссылке.
- В журнале обмена, его выгрузке и предпросмотре XML пароли и authInfo заменяются на `***`; файлы настроек и ключи в Git не попадают (`.gitignore`).

## Как проверялся этот документ

03.12.2026, Windows 11 x64, JDK 25.0.4, версия 0.1.6 (после переименования профиля в `epp-client-profile-kz` / `kz:2026`):

- `clean verify` — BUILD SUCCESS, 59 тестов без ошибок; Javadoc собирается без предупреждений; `windows-package` собрал `EPP-Client.exe`, zip и `.sha256`;
- jar и exe запускались: вход, `domain:check`, `domain:info`, `poll req`/`ack`, журнал, закрытие — на локальном тестовом EPP-сервере (имитация реестра на `127.0.0.1`); учётная запись со старым ID `kaznic:2026` импортирована и вошла; RDAP-поиск — на `rdap.nic.kz`; greeting `testepp.nic.kz:3121` без TLS прочитан, профиль `kz:2026` выбран;
- примеры из раздела 5 собраны отдельным Maven-проектом с зависимостью выше и выполнены; вывод приведён как есть.

Не проверялись: вход в реальный реестр (нужны учётные данные регистратора), обновление KalkanCrypt, OWASP-аудит.
