package kz.newt.eppclient.xml.kzlaw20;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import java.util.ArrayList;
import java.util.List;

/** Контейнер {@code kz-law-ext:digitalSignatures}. */
@XmlAccessorType(XmlAccessType.FIELD)
public class DigitalSignatures {
    @XmlElement(name = "digitalSignature")
    public List<DigitalSignature> digitalSignatures = new ArrayList<>();
}
