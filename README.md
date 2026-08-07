# Java EPP Client для NIC.KZ

[![CI](https://github.com/B1t1ng/epp-client-nic/actions/workflows/ci.yml/badge.svg)](https://github.com/B1t1ng/epp-client-nic/actions/workflows/ci.yml)

Полная документация по архитектуре, Java API, CLI, runtime-сценариям, развертыванию и техническому долгу: [docs/PROJECT_DOCUMENTATION.md](docs/PROJECT_DOCUMENTATION.md).

Модульный MVP-клиент EPP для Java 25: blocking TCP/TLS-транспорт, RFC 3734 framing, безопасный XML-парсер, XML-шаблонизатор и модели расширений NIC.KZ версии `2026-06-01`.

## Требования

- JDK 25: команды `java -version` и `javac -version` должны показывать версию 25.
- `JAVA_HOME` должен указывать на JDK 25, а каталог `JAVA_HOME\\bin` должен быть в `PATH`.
- Apache Maven 3.9+ (`mvn -version`).
- Git (`git --version`).
- Apache NetBeans 29 с поддержкой Java, Maven и Git.
- OpenSSL пригодится для подготовки тестовых TLS-сертификатов, но не требуется для сборки.

Проверка окружения в PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\verify-environment.ps1
```

Скрипт проверяет именно JDK 25, Maven 3.9+, Git, `JAVA_HOME` и `PATH`. Он не изменяет системные переменные.

## Сборка

Из корня проекта:

```powershell
mvn clean verify
```

Одна команда для CLI после сборки:

```powershell
java -jar .\epp-cli\target\epp-cli-0.1.0-SNAPSHOT.jar --help
```

Maven-зависимости загружаются автоматически; JAXB, SLF4J, FreeMarker и picocli для MVP вручную устанавливать не нужно.

## Модули

- `epp-xml` — безопасный namespace-aware JAXP-парсер greeting/response и человекопонятный вывод.
- `epp-core` — blocking TCP/TLS, RFC 3734 framing, EPP-сессия и versioned command SPI.
- `epp-template` — XML-шаблоны со scalar-переменными `${name}` в текстовых узлах и атрибутах.
- `epp-kz-2026` — модели и валидаторы `contact-ext 1.0` и `kz-law-ext 2.0`.
- `epp-cli` — команды `render`, `parse` и `send`.

Прикладные EPP-команды, login/logout и создание CMS/CAdES-T намеренно оставлены для следующих versioned-модулей. `epp-core` не должен меняться при добавлении новой версии команды.

## CLI

Рендеринг шаблона:

```powershell
java -jar .\epp-cli\target\epp-cli-0.1.0-SNAPSHOT.jar render `
  --template .\examples\templates\hello.xml `
  --var domain=example.kz
```

Разбор ответа:

```powershell
java -jar .\epp-cli\target\epp-cli-0.1.0-SNAPSHOT.jar parse `
  --input .\examples\responses\response-success.xml
```

TCP/TLS-сессия. Сервер сначала присылает greeting, затем клиент отправляет XML-запрос:

```powershell
java -jar .\epp-cli\target\epp-cli-0.1.0-SNAPSHOT.jar send `
  --host epp.example.kz --port 700 --tls `
  --trust-store C:\\secure\\nic-kz-truststore.p12 `
  --trust-store-password-env EPP_TRUSTSTORE_PASSWORD `
  --xml .\examples\templates\hello.xml
```

Для клиентского сертификата добавляются `--key-store` и `--key-store-password-env`. Режим trust-all отсутствует намеренно: TLS всегда использует проверку цепочки доверия и hostname verification.

По умолчанию CLI показывает тип сообщения, код и текст результата, `clTRID`/`svTRID`, очередь и XML-сведения об ошибке. `--raw` оставляет исходный XML.

Пароли не выводятся и не хранятся в шаблонах. Для production следует использовать защищённое хранилище секретов или переменные окружения.

## Java API

```java
var options = EppConnectionOptions.builder("epp.example.kz", 700)
        .tls(true)
        .sslContext(TlsContextFactory.fromKeyStores(
                null, null,
                Path.of("truststore.p12"),
                System.getenv("EPP_TRUSTSTORE_PASSWORD").toCharArray()))
        .build();

try (var client = EppClient.connect(options)) {
    System.out.println(EppXmlFormatter.human(client.greeting()));
    EppMessage response = client.send(xmlRequest);
}
```

В одной сессии поддерживается один незавершённый запрос. Pipelining и asynchronous API пока не входят в MVP.

## Разработка

Правила локальной разработки, проверки изменений и подготовки pull request описаны в [CONTRIBUTING.md](CONTRIBUTING.md). GitHub Actions выполняет `mvn clean verify` на JDK 25 для каждого push и pull request в `main`.

Сообщения об уязвимостях следует передавать приватно согласно [SECURITY.md](SECURITY.md). Не публикуйте реальные EPP-данные, сертификаты и пароли в issues.

Полезные спецификации: [RFC 3734](https://www.rfc-editor.org/rfc/rfc3734.html), [архив NIC.KZ](https://nic.kz/archive/epp-standarts.jsp), [Contact validation](https://www.nic.kz/archive/appendix-1-contact-validation-and-structure-changes_kk.txt8), [KZ Law Extension 2.0](https://www.nic.kz/archive/kz-law-ext-2.0.txt).
