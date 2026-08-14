# Политика безопасности

Не публикуйте vulnerabilities, credentials, certificates или EPP payload в
обычном issue. Создайте private draft security advisory через GitHub
Security → Advisories.

Укажите затронутую версию, условия эксплуатации, влияние на TCP/TLS,
framing, XML parser, namespace negotiation или secret handling и безопасный
сценарий воспроизведения.

## Границы доверия

- Consumer отвечает за хранение credentials и serialization session calls.
- Plain TCP не защищает login/authInfo/personal data.
- TLS включает hostname verification; mTLS stores передаёт consumer.
- EppReply.xml() может содержать секреты; для вывода используйте
  redactedXml().
- Реальные secrets и stores не должны попадать в Git, issues или CI.

Ранее удалённый secret file остаётся в истории приватного репозитория.
Перед расширением доступа замените EPP password и связанные сертификаты.
