/**
 * Typed data decoded from successful EPP responses: check results, contact, domain and host
 * information, creation and renewal dates, transfer state and poll messages.
 *
 * <p>Authorization information is never copied into these types; registry-specific extension data
 * is reached through {@link kz.kaznic.eppclient.response.DomainInfoResult#extension(Class)}.
 */
package kz.kaznic.eppclient.response;
