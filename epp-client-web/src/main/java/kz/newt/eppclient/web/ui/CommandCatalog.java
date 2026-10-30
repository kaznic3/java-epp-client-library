package kz.newt.eppclient.web.ui;

import java.util.List;
import kz.newt.eppclient.command.TransferAction;

/** Command choices, labels and send rules, independent of a Vaadin form instance. */
final class CommandCatalog {
    private CommandCatalog() {}

    static String title(String group) {
        return switch (group) {
            case "contact" -> "Контакт";
            case "host" -> "Хост";
            case "poll" -> "Очередь poll";
            case "account" -> "Аккаунт";
            case "tools" -> "Инструменты";
            case "session" -> "Сеанс";
            default -> "Домен";
        };
    }

    /** The command a group opens with. */
    static String firstOperation(String group) {
        return switch (group) {
            case "poll" -> "req";
            case "account" -> "info";
            case "tools" -> "translit";
            case "session" -> "hello";
            default -> "check";
        };
    }

    static String identifierLabel(String group, String operation) {
        String label =
                switch (group) {
                    case "contact" -> "ID контакта";
                    case "host" -> "Имя хоста";
                    case "poll" -> "ID сообщения для ack";
                    default -> "Имя домена";
                };
        return "check".equals(operation) ? label + " (можно несколько через запятую)" : label;
    }

    static String identifierPlaceholder(String group) {
        return switch (group) {
            case "contact" -> "CONTACT123";
            case "host" -> "ns1.example.kz";
            case "poll" -> "12345";
            default -> "example.kz";
        };
    }

    static String sendText(String command) {
        return switch (command) {
            case "account:info" -> "Получить данные";
            case "tools:sign-doc" -> "Создать документ";
            case "tools:rdap" -> "Выполнить RDAP";
            case "session:passwd" -> "Сменить пароль";
            default -> "OK";
        };
    }

    /** Commands whose request view is not an EPP command the XML view could resend as is. */
    static boolean xmlCommand(String command) {
        return switch (command) {
            case "tools:translit",
                    "tools:rdap",
                    "tools:sign-doc",
                    "session:hello",
                    "session:passwd" ->
                    false;
            default -> true;
        };
    }

    /** Every command that changes registry data asks first; reads go straight out. */
    static boolean needsConfirmation(String command, TransferAction transfer) {
        return switch (command) {
            case "poll:ack",
                    "domain:status",
                    "domain:create",
                    "domain:update",
                    "domain:renew",
                    "domain:restore",
                    "domain:delete",
                    "contact:status",
                    "contact:create",
                    "contact:update",
                    "contact:delete",
                    "host:create",
                    "host:update",
                    "host:delete",
                    "tools:sign-send" ->
                    true;
            case "domain:transfer", "contact:transfer" -> transfer != TransferAction.QUERY;
            default -> false;
        };
    }

    static List<String> operationsFor(String group) {
        return switch (group) {
            case "poll" -> List.of("req", "ack");
            case "account" -> List.of("info");
            case "tools" -> List.of("translit", "sign-doc", "sign-send", "rdap");
            case "session" -> List.of("hello", "passwd");
            case "domain" ->
                    List.of(
                            "check",
                            "info",
                            "create",
                            "update",
                            "status",
                            "renew",
                            "transfer",
                            "restore",
                            "delete");
            case "contact" ->
                    List.of("check", "info", "create", "update", "status", "transfer", "delete");
            case "host" -> List.of("check", "info", "create", "update", "delete");
            default -> List.of("check", "info");
        };
    }

    static String hintFor(String command) {
        return switch (command) {
            case "domain:status" ->
                    "Только client-статусы. clientUpdateProhibited снимайте отдельной командой; clientHold отключает домен от DNS.";
            case "contact:status" ->
                    "Только client-статусы. clientUpdateProhibited снимайте отдельной командой.";
            case "domain:renew" ->
                    "exDate возьмите из domain info. Сервер проверяет эту дату перед продлением.";
            case "domain:transfer" ->
                    "Для request нужен authInfo. Период 0 означает без добавления лет.";
            case "contact:transfer" -> "Для request нужен authInfo контакта.";
            case "domain:delete" -> "Удаление домена требует отдельного подтверждения.";
            case "contact:delete", "host:delete" ->
                    "Удаление объекта требует отдельного подтверждения.";
            case "host:create" ->
                    "Для дочернего хоста внутри домена обычно нужны IP-адреса. Для внешнего хоста они могут не требоваться.";
            case "host:update" ->
                    "Укажите только изменения. clientUpdateProhibited снимайте отдельной командой.";
            case "poll:ack" ->
                    "ACK удаляет сообщение из очереди. Сначала прочитайте его через req.";
            case "tools:translit" ->
                    "Локальный расчёт по таблицам KazNIC. Текст не отправляется на EPP-сервер.";
            case "tools:sign-send" ->
                    "Отправляет detached CMS/CAdES-T подпись подтверждения личности через kz-law-ext. Перед отправкой проверьте домен, роль подписанта и XML.";
            case "tools:sign-doc" ->
                    "Читает domain:info и registrant contact:info, затем создаёт точный UTF-8 документ для detached подписи. Реестр не изменяется.";
            case "tools:rdap" ->
                    "Публичный HTTPS RDAP. Для entity, domains и help укажите base URL; domain и nameserver могут использовать IANA bootstrap.";
            case "session:hello" ->
                    "Проверяет доступность сервера и показывает его текущее приветствие.";
            case "session:passwd" ->
                    "Пароль меняется только при входе (login с newPW): текущий сеанс завершится, клиент войдёт заново. После кода 1000 новый пароль записывается в файл аккаунта. В XML пароли скрыты, clTRID при отправке будет новым.";
            default -> "";
        };
    }
}
