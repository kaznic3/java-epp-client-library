# Безопасность

Приложение хранит учётные данные регистратора и передаёт в реестр команды, изменяющие данные. Сведения об уязвимостях передаются по закрытому каналу.

## Сообщение об уязвимости

Канал: вкладка **Security** репозитория → **Report a vulnerability** ([GitHub Private vulnerability reporting](https://docs.github.com/code-security/security-advisories/guidance-on-reporting-and-writing-information-about-vulnerabilities/privately-reporting-a-security-vulnerability)). Публичные issue для сведений об уязвимостях не используются.

Состав сообщения:

- компонент и версия (номер релиза или хеш коммита);
- условия и шаги воспроизведения;
- наблюдаемый результат и его последствия.

В сообщение не включаются пароли, `authInfo`, ключи и хранилища ключей, ИИН/БИН, номера документов, содержимое подписей и файлы каталога `private-input/`.

## Область

- Модули `epp-client-core`, `epp-client-kz-2026`, `epp-client-rdap`, `epp-client-web` и сборка `KZ-EPP.exe`.
- Раскрытие учётных данных через журнал обмена, логи, файлы, сеть или локальный HTTP-интерфейс.
- Обход ограничений TLS: проверки имени хоста и запрета EPP без TLS при `allowPlaintextForOte=false`.
- Обработка XML-ответов EPP-сервера (XXE и аналогичные атаки) и ответов RDAP-серверов.
- Доступ к интерфейсу на `127.0.0.1` без одноразового токена, выданного процессом приложения.
- Изменение или повреждение подписи CMS/CAdES при обработке.

## Вне области

- EPP- и RDAP-серверы реестра.
- NCALayer и SDK НУЦ РК.
- Атаки от имени той же учётной записи Windows. DPAPI ограничивает расшифровку учётной записью Windows, которая зашифровала данные ([`Dpapi`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/Dpapi.java)), и не защищает от процессов этой учётной записи.

## Известные ограничения

| Ограничение | Источник |
|---|---|
| Если DPAPI недоступен (не Windows, 32-битная JVM, запрещён native-доступ), пароли хранятся в `accounts.sqlite` без шифрования. | [`Dpapi`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/Dpapi.java), [`AccountStore`](epp-client-web/src/main/java/kz/newt/eppclient/web/session/AccountStore.java) |
| При соединении без TLS логин и пароль передаются открытым текстом. Режим допускается только при `allowPlaintextForOte=true`. | [`EppClientConfig`](epp-client-core/src/main/java/kz/newt/eppclient/EppClientConfig.java) |
| `KZ-EPP.exe` не имеет кодовой подписи. Целостность архива релиза проверяется по файлу `KZ-EPP.zip.sha256` ([порядок проверки](docs/user-guide.md#проверка-архива)). | [`WindowsPackage.java`](epp-client-web/package/WindowsPackage.java) |
| Объекты `EppWireExchange` и `EppPreparedRequest` содержат XML без маскировки секретов. | [`package-info.java`](epp-client-core/src/main/java/kz/newt/eppclient/package-info.java) |

## Реализованные меры

Перечень инвариантов со ссылками на исходный код приведён в [README, раздел 14](README.md#14-инварианты-безопасности).

Контроль зависимостей:

- OWASP dependency-check, профиль `security-audit` ([`pom.xml`](pom.xml)): сборка завершается ошибкой при уязвимости с CVSS ≥ 7. Запуск — workflow [`security-audit.yml`](.github/workflows/security-audit.yml) (еженедельно и вручную) и job `dependency-audit` в [`.gitlab-ci.yml`](.gitlab-ci.yml) (по расписанию и для тегов).
- Dependabot ([`dependabot.yml`](.github/dependabot.yml)): Maven-зависимости и GitHub Actions.
- Правило Enforcer `patched-web-dependencies` ([`epp-client-web/pom.xml`](epp-client-web/pom.xml)): минимальные версии Tomcat и Jackson.
- Локальный репозиторий KalkanCrypt подключён с `checksumPolicy=fail` ([`lib/README.md`](lib/README.md)).
