package kz.newt.eppclient.spec.v20260601;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.EppExtendedError;
import kz.newt.eppclient.EppGreeting;
import kz.newt.eppclient.EppNamespaces;
import kz.newt.eppclient.EppPollQueue;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppResult;
import kz.newt.eppclient.EppSettings;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.protocol.EppCommandTransactionIds;
import kz.newt.eppclient.protocol.EppMessageCodec;
import kz.newt.eppclient.protocol.EppRawXml;
import kz.newt.eppclient.protocol.EppXmlBinding;
import kz.newt.eppclient.response.EppResponseData;
import kz.newt.eppclient.response.EppResponses;
import kz.newt.eppclient.xml.epp.Epp;
import kz.newt.eppclient.xml.epp.ExtErrValueType;
import kz.newt.eppclient.xml.epp.GreetingType;
import kz.newt.eppclient.xml.epp.MsgQType;
import kz.newt.eppclient.xml.epp.MsgType;
import kz.newt.eppclient.xml.epp.ResponseType;
import kz.newt.eppclient.xml.epp.ResultType;
import kz.newt.eppclient.xml.epp.SvcMenuType;
import kz.newt.eppclient.xml.epp.TrIDType;

/**
 * Кодек профиля KazNIC 2026-06-01: собирает запросы и разбирает ответы через JAXB.
 *
 * <p>Сам класс тонкий — вся работа в {@link Kaznic20260601Commands} и {@link
 * Kaznic20260601Responses}. Следующий профиль наследует нужную половину и переопределяет только
 * отличия.
 */
public class Kaznic20260601Codec implements EppMessageCodec {
    private final Kaznic20260601Commands commands;
    private final Kaznic20260601Responses responses;

    public Kaznic20260601Codec() {
        this(new Kaznic20260601Commands(), new Kaznic20260601Responses());
    }

    /**
     * Точка подмены для профиля-наследника: он передаёт свои пары {@code Commands}/{@code
     * Responses}, унаследовав от здешних всё, что не изменилось.
     */
    protected Kaznic20260601Codec(
            Kaznic20260601Commands commands, Kaznic20260601Responses responses) {
        this.commands = commands;
        this.responses = responses;
    }

    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    @Override
    public String hello() {
        return EppXmlBinding.write(commands.hello(), EppNamespaces.canonical());
    }

    @Override
    public String login(EppSettings settings, List<String> objectUris, List<String> extensionUris) {
        return EppXmlBinding.write(
                commands.login(settings, objectUris, extensionUris, transactionId("LOGIN")),
                EppNamespaces.canonical());
    }

    @Override
    public String logout() {
        return EppXmlBinding.write(
                commands.logout(transactionId("LOGOUT")), EppNamespaces.canonical());
    }

    @Override
    public EppGreeting greeting(String xml) {
        Epp epp = EppXmlBinding.read(xml, Epp.class, EppNamespaces.canonical());
        GreetingType greeting = epp.getGreeting();
        if (greeting == null) {
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP greeting");
        }
        SvcMenuType services = greeting.getSvcMenu();
        return new EppGreeting(
                greeting.getSvID(),
                greeting.getSvDate(),
                services == null ? List.of() : List.copyOf(services.getVersions()),
                services == null ? List.of() : List.copyOf(services.getLangs()),
                services == null ? List.of() : List.copyOf(services.getObjURIs()),
                services == null || services.getSvcExtension() == null
                        ? List.of()
                        : List.copyOf(services.getSvcExtension().getExtURIs()),
                xml);
    }

    @Override
    public String marshalCommand(EppCommand<?> command, EppNamespaces namespaces) {
        return EppXmlBinding.write(
                commands.tree(command, transactionId(command)),
                namespaces == null ? EppNamespaces.canonical() : namespaces);
    }

    @Override
    public <R extends EppResponseData> EppReply<R> unmarshal(
            String xml, EppCommand<R> command, EppNamespaces namespaces) {
        EppNamespaces exact = namespaces == null ? EppNamespaces.canonical() : namespaces;
        Epp epp = EppXmlBinding.read(xml, Epp.class, exact);
        ResponseType response = epp.getResponse();
        if (response == null) {
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP response");
        }
        if (response.getResults().isEmpty()) {
            throw new IllegalArgumentException(
                    "The server response does not contain an EPP result");
        }

        List<EppResult> results = results(response, xml);
        boolean successful =
                results.stream()
                        .allMatch(result -> result.code() >= 1_000 && result.code() < 2_000);

        // Сессионные кадры (login/logout) приходят без команды: у них payload-а нет по определению.
        @SuppressWarnings("unchecked")
        R data =
                successful
                        ? (R)
                                (command == null
                                        ? EppResponses.NoData.INSTANCE
                                        : responses.payload(command, response, xml))
                        : null;

        TrIDType transaction = response.getTrID();
        return new EppReply<>(
                results,
                data,
                pollQueue(response.getMsgQ()),
                transaction == null ? "" : transaction.getClTRID(),
                transaction == null ? "" : transaction.getSvTRID(),
                xml);
    }

    /**
     * Коды и сообщения берутся из разобранного дерева, а {@code extValue} — из исходного XML.
     *
     * <p>KazNIC кладёт объясняющий элемент прямо в {@code extValue}, без обёртки {@code <value>},
     * которую требует RFC 5730, и часто оставляет {@code reason} пустым. JAXB такой элемент
     * отбрасывает, поэтому разбор идёт по DOM — иначе теряется самое конкретное, что реестр
     * сообщает об отказе. Документ читается второй раз только когда extValue действительно есть.
     */
    private List<EppResult> results(ResponseType response, String xml) {
        List<List<EppExtendedError>> extended =
                hasExtValues(response) ? EppRawXml.extendedErrors(xml) : List.of();
        List<EppResult> results = new ArrayList<>();
        for (int index = 0; index < response.getResults().size(); index++) {
            ResultType result = response.getResults().get(index);
            results.add(
                    new EppResult(
                            result.getCode(),
                            text(result.getMsg()),
                            index < extended.size() ? extended.get(index) : List.of()));
        }
        return results;
    }

    private boolean hasExtValues(ResponseType response) {
        for (ResultType result : response.getResults()) {
            for (Object value : result.getValuesAndExtValues()) {
                if (value instanceof ExtErrValueType) return true;
            }
        }
        return false;
    }

    private EppPollQueue pollQueue(MsgQType queue) {
        if (queue == null) return null;
        String message = "";
        if (queue.getMsg() != null) {
            StringBuilder text = new StringBuilder();
            for (Object part : queue.getMsg().getContent()) {
                if (part instanceof String value) text.append(value);
            }
            message = text.toString().trim();
        }
        return new EppPollQueue(
                queue.getCount() == null ? 0 : queue.getCount().longValueExact(),
                queue.getId(),
                queue.getQDate(),
                message);
    }

    private String text(MsgType message) {
        if (message == null) return "";
        return message.getValue() == null ? "" : message.getValue();
    }

    private String transactionId(EppCommand<?> command) {
        return EppCommandTransactionIds.id(command);
    }

    private String transactionId(String prefix) {
        return EppCommandTransactionIds.next(prefix);
    }
}
