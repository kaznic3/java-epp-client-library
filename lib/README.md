# Локальный Maven-репозиторий

`lib/maven` — файловый Maven-репозиторий для зависимостей, которых нет в Maven Central. Его подключает `epp-client-web/pom.xml` (репозиторий `kalkan-local`, проверка контрольных сумм включена), поэтому сборка и GitLab CI работают без дополнительной настройки.

## KalkanCrypt

| | |
|---|---|
| Артефакт | `kz.gov.pki.kalkan:kalkancrypt:0.7.6-certified` |
| Источник | SDK НУЦ РК 2.0 (changelog от 19.11.2026), файл `Java/provider/kalkancrypt-0.7.6-certified.jar` |
| SHA-1 | `393eed97e30c4ae2d5012f87b5f8db552860fda5` |
| Подпись jar | `META-INF/KNCA.SF`, `META-INF/KNCA.RSA` (НУЦ РК), не изменялась |

Криптопровайдер НУЦ РК, сертифицированная сборка. Клиент использует из него ГОСТ 34.11-2015 (512 бит) и ASN.1-структуры CMS/TSP: так к подписи из NCALayer добавляется метка времени ГОСТ 2015 (`CadesTimestamp`).

Из SDK в репозиторий взят только этот jar. Тестовые ключи, примеры и остальные библиотеки SDK не коммитятся.

## Обновление

Новую версию из SDK кладут командой из корня репозитория (все `-D` — в кавычках, иначе PowerShell разбивает их на точках). Затем меняют `kalkancrypt.version` в `epp-client-web/pom.xml` и удаляют каталог старой версии.

```powershell
$repo = (Resolve-Path .).Path -replace '\\','/'
.\mvnw.cmd -B -ntp -N deploy:deploy-file "-Dfile=SDK 2.0/Java/provider/kalkancrypt-<версия>.jar" "-DgroupId=kz.gov.pki.kalkan" "-DartifactId=kalkancrypt" "-Dversion=<версия>" "-Dpackaging=jar" "-DgeneratePom=true" "-Durl=file:///$repo/lib/maven" "-DrepositoryId=kalkan-local"
```
