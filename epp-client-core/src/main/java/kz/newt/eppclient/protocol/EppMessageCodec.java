package kz.newt.eppclient.protocol;

import java.util.List;
import kz.newt.eppclient.EppGreeting;
import kz.newt.eppclient.EppNamespaces;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.EppSettings;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.RawEppCommand;
import kz.newt.eppclient.response.EppResponseData;

/**
 * Формирование запросов и разбор ответов для одной версии спецификации.
 *
 * <p>Разделение по спецификациям сделано именно здесь: команды у профилей могут отличаться, но
 * отличаться могут и ответы сервера, поэтому обе стороны обмена живут в одной реализации. Новый
 * профиль добавляется как ещё один кодек в {@link EppCodecs} — существующий код не меняется.
 */
public interface EppMessageCodec {
    EppSpecification specification();

    String hello();

    String login(EppSettings settings, List<String> objectUris, List<String> extensionUris);

    String logout();

    EppGreeting greeting(String xml);

    /**
     * XML команды с точными URI расширений, объявленными сервером.
     *
     * <p>Экспертный режим не зависит от профиля: готовый кадр уходит байт в байт, мимо JAXB, и это
     * решается здесь один раз — иначе каждый новый кодек обязан был бы помнить про эту проверку.
     */
    default String marshal(EppCommand<?> command, EppNamespaces namespaces) {
        if (command instanceof RawEppCommand raw) return raw.xml();
        return marshalCommand(command, namespaces);
    }

    /** Формирует XML типизированной команды; {@link RawEppCommand} сюда не доходит. */
    String marshalCommand(EppCommand<?> command, EppNamespaces namespaces);

    <R extends EppResponseData> EppReply<R> unmarshal(
            String xml, EppCommand<R> command, EppNamespaces namespaces);
}
