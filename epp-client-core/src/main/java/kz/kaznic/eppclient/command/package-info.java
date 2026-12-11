/**
 * Immutable EPP commands of RFC 5730-5733 with their builders, and the standard secDNS (RFC 5910)
 * and RGP (RFC 3915) extensions.
 *
 * <p>Every command is bound to one profile and validates its values on construction, so an invalid
 * request fails before it reaches the network. Builders are obtained from {@link
 * kz.kaznic.eppclient.command.EppCommandFactory}, which a profile supplies together with its
 * registry rules.
 */
package kz.kaznic.eppclient.command;
