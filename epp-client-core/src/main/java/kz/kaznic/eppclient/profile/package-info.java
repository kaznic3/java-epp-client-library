/**
 * Registry profiles: the SPI a registry module implements and the selection of the configured
 * profile against the server greeting.
 *
 * <p>A profile combines compatibility rules, a command factory and a wire codec. Profiles are
 * discovered through {@link java.util.ServiceLoader} as implementations of {@link
 * kz.kaznic.eppclient.profile.Profile}; the application must pin one profile, which is checked
 * against the greeting before login.
 */
package kz.kaznic.eppclient.profile;
