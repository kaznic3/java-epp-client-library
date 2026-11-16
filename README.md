# KazNIC EPP Client

Локальный Web/desktop-клиент на Spring Boot и Vaadin для работы с EPP KazNIC. Поддерживает домены, контакты, хосты, DNSSEC, poll, баланс, ручной XML, смену пароля, публичный RDAP-поиск и локальную историю операций.

## Сборка и запуск

Требуется JDK 25. Из корня проекта в PowerShell:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress -Dmaven.test.skip=true -pl epp-client-web -am verify
java --enable-native-access=ALL-UNNAMED -jar .\epp-client-web\target\epp-client-web-0.1.3.jar
```

Приложение открывает браузер и слушает локальный адрес 127.0.0.1:8080. Spring HTTP обслуживает интерфейс самого клиента. Сборка включает четыре модуля: core, kaznic-2026, rdap и web. Maven Wrapper закрепляет версию Maven; frontend собирает Vaadin.

## Локальные настройки

В форме доступны логин, пароль, сервер, порт и список профилей под паролем. Начальный порт — 4121; используйте порт и TLS-настройки, согласованные с реестром.

Каталог установки private-input исключён из Git и дистрибутива:

- profiles/profileN.properties — адрес сервера, порт, server.profile, параметры TLS и пути хранилищ сертификатов. Учётные данные здесь запрещены.
- secrets.properties — единственный локальный файл сохранённых секретов. Для профиля profile1 используются ключи profile.profile1.credentials.login, profile.profile1.credentials.password, при необходимости profile.profile1.tls.keyStorePassword и profile.profile1.tls.trustStorePassword. Для другого профиля меняется его имя в префиксе.
- login.properties — выбранный профиль и флаг автоматического входа.
- object-history.sqlite — локальная история операций.

Пути хранилищ сертификатов считаются относительно серверного профиля. Ключевой материал хранится локально вне Git; его пароль находится в secrets.properties. Значения файлов читаются как UTF-8 Java Properties.

Без локальных файлов доступен ручной вход. Флажок «Входить автоматически» сохраняет серверные настройки в выбранный или новый профиль, а логин и пароль — в secrets.properties. При отсутствии сохранённых учётных данных автоматический вход отключён. Смена принятого реестром пароля обновляет только secrets.properties. Серверные профили не получают пароль.

Другой каталог задаётся JVM-параметром -Depp.configDirectory=<абсолютный путь> перед -jar. Для запуска с конкретным серверным профилем доступен -Depp.config=<путь к профилю>; учётные данные читаются из secrets.properties соответствующей установки.

## Windows-приложение

На Windows с JDK 25: .\mvnw.cmd -Dmaven.test.skip=true -Pwindows-package -pl epp-client-web -am package. Образ находится в epp-client-web/target/windows-image/KazNIC-EPP. Для повторной упаковки задайте новый каталог через -Dwindows.package.directory=<путь>. Настройки и секреты в образ не копируются; они создаются при сохранении профиля пользователем.

GitLab CI собирает клиент через Maven Wrapper без локальных секретов. Публикация и push выполняются владельцем проекта вручную.
