package kz.newt.eppclient.xml.kaznicpoll;

import jakarta.xml.bind.annotation.adapters.XmlAdapter;
import java.time.Instant;
import kz.newt.eppclient.protocol.EppXmlTypes;

/** Тот же разбор {@code xs:dateTime}, что и у сгенерированных из XSD классов. */
public final class InstantAdapter extends XmlAdapter<String, Instant> {
    @Override
    public Instant unmarshal(String value) {
        return EppXmlTypes.toInstant(value);
    }

    @Override
    public String marshal(Instant value) {
        return EppXmlTypes.fromInstant(value);
    }
}
