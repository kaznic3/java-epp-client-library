package kz.nic.epp.core;

import kz.nic.epp.xml.EppMessage;

public interface EppCommand {
    EppCommandKey key();

    String toXml();

    EppMessage parse(EppMessage response) throws EppException;
}
