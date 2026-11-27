package kz.newt.eppclient.command;

import java.util.Locale;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.DomainInfoResult;

/**
 * RFC 5731 domain:info; a Unicode name such as {@code пример.қаз} is sent as its A-label.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name domain name to query
 * @param hosts which name server and subordinate host data to return; {@code ALL} when null
 * @param authInfo domain authorization information permitting a non-sponsoring registrar to read
 *     full data, empty when not sent
 */
@EppOperation("domain:info")
public record DomainInfo(ProfileId profileId, String name, Hosts hosts, String authInfo)
        implements EppCommand<DomainInfoResult> {
    /** Which name server and subordinate host data the server should return. */
    public enum Hosts {
        /** Requests both delegation nameservers and subordinate hosts. */
        ALL,
        /** Requests delegation nameservers only. */
        DEL,
        /** Requests subordinate hosts only. */
        SUB,
        /** Requests neither delegation nameservers nor subordinate hosts. */
        NONE;

        /**
         * Encodes the hosts selection as an RFC 5731 attribute value.
         *
         * @return lower-case XML attribute value
         */
        public String wireValue() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Normalizes the domain name and validates required command data.
     *
     * @throws IllegalArgumentException if the profile is null or the domain name is invalid
     */
    public DomainInfo {
        if (profileId == null) throw new IllegalArgumentException("profileId is required");
        name = domainName(name);
        hosts = hosts == null ? Hosts.ALL : hosts;
        authInfo = authInfo == null ? "" : authInfo;
    }

    @Override
    public String toString() {
        return "DomainInfo[profileId="
                + profileId
                + ", name="
                + name
                + ", hosts="
                + hosts
                + ", authInfo=***]";
    }

    private static String domainName(String value) {
        return DomainNames.normalize(value, "domain name");
    }

    /** Collects the parameters of a DomainInfo command. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private Hosts hosts = Hosts.ALL;
        private String authInfo;

        /**
         * Starts a command bound to the supplied profile.
         *
         * @param profileId profile identifier required when building the command
         */
        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        /**
         * Sets the domain name; normalization occurs at build time.
         *
         * @param value Unicode or ASCII domain name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Selects which host associations to request.
         *
         * @param value host selection; null defaults to ALL at build time
         * @return this builder
         */
        public Builder hosts(Hosts value) {
            hosts = value;
            return this;
        }

        /**
         * Sets optional authorization information for the query.
         *
         * @param value authorization value; null or empty omits it
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Creates the validated command from the collected parameters.
         *
         * @return immutable command
         * @throws IllegalArgumentException if required data is missing or invalid
         */
        public DomainInfo build() {
            return new DomainInfo(profileId, name, hosts, authInfo);
        }
    }
}
