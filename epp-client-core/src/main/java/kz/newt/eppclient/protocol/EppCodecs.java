package kz.newt.eppclient.protocol;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.spec.v20260601.Kaznic20260601Codec;

/**
 * Реестр кодеков по версиям спецификации — зеркало {@link kz.newt.eppclient.EppCommandFactories}
 * для стороны XML. Добавление профиля — одна строка здесь и один новый пакет {@code
 * spec.vNNNNNNNN}.
 */
public final class EppCodecs {
    private static final Map<EppSpecification, EppMessageCodec> CODECS = codecs();

    private EppCodecs() {}

    public static EppMessageCodec forSpecification(EppSpecification specification) {
        EppMessageCodec codec = CODECS.get(Objects.requireNonNull(specification, "specification"));
        if (codec == null) {
            throw new IllegalArgumentException("Unsupported EPP specification: " + specification);
        }
        return codec;
    }

    public static EppMessageCodec forCommand(EppCommand<?> command) {
        return forSpecification(Objects.requireNonNull(command, "command").specification());
    }

    private static Map<EppSpecification, EppMessageCodec> codecs() {
        EnumMap<EppSpecification, EppMessageCodec> codecs = new EnumMap<>(EppSpecification.class);
        codecs.put(EppSpecification.KAZNIC_2026_06_01, new Kaznic20260601Codec());
        return Map.copyOf(codecs);
    }
}
