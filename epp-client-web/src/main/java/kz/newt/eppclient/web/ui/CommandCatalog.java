package kz.newt.eppclient.web.ui;

import java.util.List;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.DigitalSignature;

/** Operation catalog, interface labels and submission rules independent of Vaadin form state. */
final class CommandCatalog {
    private CommandCatalog() {}

    /** Group name in the navigation and the title bar. */
    static String title(String group) {
        return switch (group) {
            case "contact" -> "Контакты";
            case "host" -> "Хосты";
            case "poll" -> "Очередь poll";
            case "account" -> "Учётная запись";
            case "tools" -> "Инструменты";
            case "session" -> "Сеанс";
            default -> "Домены";
        };
    }

    /** Operation descriptions displayed in tab tooltips. */
    static String operationDescription(String operation) {
        return switch (operation) {
            case "check" -> "Проверка доступности имён и идентификаторов";
            case "info" -> "Получить данные из реестра";
            case "create" -> "Создать объект";
            case "update" -> "Изменить данные объекта";
            case "status" -> "Добавить или снять client-статусы";
            case "renew" -> "Продлить регистрацию";
            case "transfer" -> "Перенос между регистраторами";
            case "restore" -> "Восстановить удалённый домен (RGP)";
            case "delete" -> "Удалить объект";
            case "req" -> "Прочитать первое сообщение очереди";
            case "ack" -> "Подтвердить получение и удалить сообщение из очереди";
            case "translit" -> "Транслитерация по таблицам KazNIC";
            case "sign-doc" -> "Документ для подписи регистранта";
            case "sign-send" -> "Отправить подпись подтверждения личности";
            case "rdap" -> "Публичный RDAP-запрос";
            case "hello" -> "Приветствие сервера";
            case "passwd" -> "Сменить пароль EPP";
            default -> "";
        };
    }

    /** A period for a slider label: "1 год", "3 года", "5 лет". */
    static String years(int count) {
        int lastTwo = count % 100;
        int last = count % 10;
        String word =
                lastTwo >= 11 && lastTwo <= 14
                        ? "лет"
                        : last == 1 ? "год" : last >= 2 && last <= 4 ? "года" : "лет";
        return count + " " + word;
    }

    /** Commands that remove registry objects; their confirmation button is red. */
    static boolean destructive(String command) {
        return command.endsWith(":delete");
    }

    /** Consequences shown in the send confirmation of a registry-changing command. */
    static String confirmationText(String command) {
        return switch (command) {
            case "domain:delete" ->
                    "Домен переходит в период восстановления (redemptionPeriod) и исключается из"
                            + " DNS. Вернуть его можно только командой restore (RGP) до окончания"
                            + " периода восстановления; после него домен освобождается.";
            case "contact:delete" ->
                    "Удаление контакта необратимо. Если контакт указан в каком-либо домене,"
                            + " сервер отклонит команду с кодом 2305.";
            case "host:delete" ->
                    "Удаление хоста необратимо. Если хост используется как NS какого-либо"
                            + " домена, сервер отклонит команду с кодом 2305.";
            case "poll:ack" ->
                    "Сообщение будет удалено из очереди. Повторно прочитать его через req будет"
                            + " нельзя.";
            default ->
                    "Операция изменяет данные реестра. Подтверждение относится к текущему"
                            + " XML-запросу.";
        };
    }

    static String describe(TransferAction action) {
        return switch (action) {
            case QUERY -> "Состояние текущего переноса";
            case REQUEST -> "Запросить перенос к текущему регистратору; требуется authInfo";
            case CANCEL -> "Отозвать запрос текущего регистратора";
            case APPROVE -> "Подтвердить перенос к запрашивающему регистратору";
            case REJECT -> "Отклонить запрос другого регистратора";
        };
    }

    static String describe(DomainInfo.Hosts hosts) {
        return switch (hosts) {
            case ALL -> "Делегированные и подчинённые хосты";
            case DEL -> "Только делегированные (NS)";
            case SUB -> "Только подчинённые хосты домена";
            case NONE -> "Без сведений о хостах";
        };
    }

    static String describeRdap(String type) {
        return switch (type) {
            case "domain" -> "Домен по имени";
            case "nameserver" -> "Сервер имён по имени";
            case "entity" -> "Контакт или регистратор по идентификатору handle";
            case "domains" -> "Поиск доменов; требуется адрес RDAP-сервера";
            case "help" -> "Справка RDAP-сервера";
            default -> "";
        };
    }

    static String describe(DigitalSignature.SignerRole role) {
        return switch (role) {
            case CURRENT_REGISTRANT -> "Текущий регистрант";
            case NEW_REGISTRANT -> "Новый регистрант";
            case REGISTRAR -> "Регистратор";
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
                    case "poll" -> "ID сообщения";
                    default -> "Имя домена";
                };
        return label;
    }

    static String identifierPlaceholder(String group) {
        return switch (group) {
            case "contact" -> FormExamples.CONTACT_ID;
            case "host" -> FormExamples.HOST;
            case "poll" -> FormExamples.MESSAGE_ID;
            default -> FormExamples.DOMAIN;
        };
    }

    static String sendText(String command) {
        return switch (command) {
            case "account:info" -> "Получить данные";
            case "tools:sign-doc" -> "Создать документ";
            case "tools:rdap" -> "Выполнить RDAP";
            case "session:passwd" -> "Сменить пароль";
            default -> "Отправить запрос";
        };
    }

    /** Identifies requests supported by the EPP XML resubmission view. */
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

    /** Requires confirmation for registry mutations and submits read operations directly. */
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
            case "domain:create" -> "Владелец — ID контакта, который уже существует в реестре.";
            case "domain:update" ->
                    "Изменения применяются к выбранному домену. Перед отправкой требуется проверка полей с образцами.";
            case "contact:create" ->
                    "Создание контакта требует проверки имени, адреса и электронной почты.";
            case "contact:update" ->
                    "Команда содержит изменения контакта; новый адрес требует указания улицы и города.";
            case "domain:status" ->
                    "Изменению подлежат только клиентские статусы. Снятие clientUpdateProhibited выполняется отдельной командой; clientHold приостанавливает делегирование домена. «Загрузить текущие статусы» оставляет в списках только применимые значения.";
            case "contact:status" ->
                    "Изменению подлежат только клиентские статусы. Снятие clientUpdateProhibited выполняется отдельной командой. «Загрузить текущие статусы» оставляет в списках только применимые значения.";
            case "domain:renew" ->
                    "Продление требует текущей даты окончания регистрации из domain:info.";
            case "domain:transfer" ->
                    "Операция request требует authInfo домена. Период 0 означает перенос без продления регистрации.";
            case "contact:transfer" -> "Операция request требует authInfo контакта.";
            case "domain:delete" ->
                    "Удаление домена требует отдельного подтверждения. Удалённый домен"
                            + " восстанавливается только командой restore (RGP).";
            case "contact:delete", "host:delete" ->
                    "Удаление объекта необратимо и требует отдельного подтверждения. Связанный"
                            + " с доменами объект не удаляется (код 2305).";
            case "host:create" -> "Создание дочернего хоста требует IP-адресов его сервера.";
            case "host:update" ->
                    "Команда содержит только изменяемые параметры. Снятие clientUpdateProhibited выполняется отдельной командой.";
            case "poll:ack" ->
                    "Операция ack подтверждает получение и удаляет сообщение из очереди. Содержимое сообщения доступно через req до подтверждения.";
            case "tools:translit" ->
                    "Локальный расчёт по таблицам KazNIC. Текст не отправляется на EPP-сервер.";
            case "tools:sign-send" ->
                    "Требуется подпись CMS/CAdES-T для выбранного домена и подписанта: подписание в NCALayer (метку времени ГОСТ 2015 клиент добавляет сам) или готовый CMS-файл.";
            case "tools:sign-doc" ->
                    "Документ для подписи формируется по данным домена и его владельца из реестра.";
            case "tools:rdap" ->
                    "Типы entity, domains и help требуют адреса RDAP-сервера; domain и nameserver поддерживают определение сервера через IANA.";
            case "session:hello" ->
                    "Проверяет доступность сервера и показывает его текущее приветствие.";
            case "session:passwd" ->
                    "Смена пароля завершает текущий сеанс и устанавливает новый. После успешного входа пароль сохраняется в локальном файле учётных данных.";
            default -> "";
        };
    }
}
