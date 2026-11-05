/**
 * Registry profiles: the SPI a registry module implements and the selection of the configured
 * profile against the server greeting.
 *
 * <p>A profile combines compatibility rules, a command factory and a wire codec. Providers are
 * discovered through {@link java.util.ServiceLoader} via {@link
 * kz.newt.eppclient.profile.EppProfileProvider}; the application must pin one profile, which is
 * checked against the greeting before login.
 */
package kz.newt.eppclient.profile;
