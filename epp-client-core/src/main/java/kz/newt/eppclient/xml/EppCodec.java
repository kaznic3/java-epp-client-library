package kz.newt.eppclient.xml;

import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.EppReply;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.ProfileId;

/** Version strategy for typed command XML. */
public interface EppCodec {
    /**
     * The protocol profile implemented by this codec.
     *
     * @return stable identifier of the profile implemented by this codec
     */
    ProfileId profileId();

    /**
     * Encodes an EPP command as XML.
     *
     * @param command typed command to encode
     * @param greeting server capabilities used for negotiation
     * @return outbound EPP XML document
     * @throws EppClientException if the command cannot be encoded
     */
    String marshal(EppCommand<?> command, EppGreeting greeting) throws EppClientException;

    /**
     * Decodes a command response using its typed command and the server greeting.
     *
     * @param <R> response data type produced by the command
     * @param xml inbound EPP response document
     * @param command command whose response is being decoded
     * @param greeting server capabilities used for decoding
     * @return typed response with redacted diagnostic XML
     * @throws EppClientException if the response is invalid or cannot be decoded
     */
    <R> EppReply<R> unmarshal(String xml, EppCommand<R> command, EppGreeting greeting)
            throws EppClientException;

    /**
     * Decodes a session-level response that has no command-specific data.
     *
     * @param xml inbound EPP response document
     * @return session response with redacted diagnostic XML
     * @throws EppClientException if the response is invalid or cannot be decoded
     */
    EppReply<Void> unmarshalSession(String xml) throws EppClientException;
}
