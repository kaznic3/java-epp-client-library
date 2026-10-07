package kz.newt.eppclient.xml;

import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;

/** Version strategy for typed command XML. */
public interface EppCodec {
    ProfileId profileId();

    String marshal(EppCommand<?> command, EppGreeting greeting) throws EppClientException;

    <R> EppReply<R> unmarshal(String xml, EppCommand<R> command, EppGreeting greeting)
            throws EppClientException;

    EppReply<Void> unmarshalSession(String xml) throws EppClientException;
}
