package kz.kaznic.eppclient.xml;

import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.Profile;

/** Version strategy for typed command XML. */
public interface EppCodec {
    /**
     * The protocol profile implemented by this codec.
     *
     * @return profile whose commands this codec accepts
     */
    Profile profile();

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
