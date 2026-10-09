package kz.newt.eppclient.command;

/**
 * Data for one EPP {@code <extension>} element attached to a command (RFC 5730 section 2.7.3).
 * Standard extensions (secDNS, RGP) live in the core; registry extensions are defined by profile
 * modules. The selected profile's codec decides whether it can encode a given extension, and the
 * codec rejects extensions the server did not advertise in its greeting.
 */
public interface CommandExtension {}
