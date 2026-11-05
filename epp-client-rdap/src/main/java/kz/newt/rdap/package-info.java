/**
 * RDAP client for checking what a registry publishes after an EPP change: domain, nameserver and
 * entity lookups, help and domain search (RFC 7480-7484).
 *
 * <p>Only HTTPS services are used; without a configured base URL the IANA bootstrap file locates
 * the service for a domain. Responses are parsed by the bundled {@link kz.newt.rdap.Json} reader
 * and can be outlined for display with {@link kz.newt.rdap.RdapSummary}.
 */
package kz.newt.rdap;
