package kz.newt.eppclient.command;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;

/** Expert-mode command containing already formed EPP XML. */
public final class RawEppCommand implements EppCommand<EppResponses.RawResponse> {
    private final EppSpecification specification;
    private final String xml;

    public RawEppCommand(EppSpecification specification, String xml) {
        this.specification = Objects.requireNonNull(specification, "specification");
        this.xml = Objects.requireNonNull(xml, "xml");
        EppXml.validateRawCommand(xml);
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "raw:command";
    }

    public String xml() {
        return xml;
    }
}
