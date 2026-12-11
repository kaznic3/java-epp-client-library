/**
 * Entry points of the EPP client: {@link kz.kaznic.eppclient.EppSessionFactory} opens a connection
 * described by {@link kz.kaznic.eppclient.EppClientConfig} or {@link
 * kz.kaznic.eppclient.EppConfigFile}, and {@link kz.kaznic.eppclient.EppClient} logs in, sends
 * typed commands and returns {@link kz.kaznic.eppclient.EppReply} values.
 *
 * <p>A registry refusal is an ordinary reply with its result code; transport and decoding failures
 * are {@link java.io.IOException}s and close the session. Mutating commands are never retried,
 * because after a lost connection their outcome on the server is unknown. Unredacted XML from
 * {@link kz.kaznic.eppclient.EppWireExchange} and {@link kz.kaznic.eppclient.EppPreparedRequest}
 * may contain credentials and must stay out of logs and storage.
 */
package kz.kaznic.eppclient;
