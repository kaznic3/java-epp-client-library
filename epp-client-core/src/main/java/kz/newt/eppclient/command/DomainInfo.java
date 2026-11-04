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
 * @param authInfo domain authorization information; lets a non-sponsoring registrar read full data,
 *     empty when not sent
 */
@EppOperation("domain:info")
public record DomainInfo(ProfileId profileId, String name, Hosts hosts, String authInfo)
        implements EppCommand<DomainInfoResult> {
    /** Which name server and subordinate host data the server should return. */
    public enum Hosts {
        ALL,
        DEL,
        SUB,
        NONE;

        public String wireValue() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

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

    public static final class Builder {
        private final ProfileId profileId;
        private String name;
        private Hosts hosts = Hosts.ALL;
        private String authInfo;

        public Builder(ProfileId profileId) {
            this.profileId = profileId;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder hosts(Hosts value) {
            hosts = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public DomainInfo build() {
            return new DomainInfo(profileId, name, hosts, authInfo);
        }
    }
}
