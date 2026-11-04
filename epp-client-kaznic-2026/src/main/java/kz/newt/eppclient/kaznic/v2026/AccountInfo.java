package kz.newt.eppclient.kaznic.v2026;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.EppOperation;
import kz.newt.eppclient.profile.ProfileId;

/**
 * KazNIC account-1.0 {@code <info><account:info>}: registrar balance, credit limit, locked amount
 * and the domains the amount is locked for. With no items the server returns balance, credit limit
 * and locked amount.
 *
 * @param profileId KazNIC profile used to encode the request.
 * @param items Account information items requested from the registry.
 */
@EppOperation("account:info")
public record AccountInfo(ProfileId profileId, Set<Item> items)
        implements EppCommand<AccountInfoResult> {
    public enum Item {
        BALANCE("balance"),
        CREDIT_LIMIT("creditLimit"),
        LOCKED_AMOUNT("lockedAmount"),
        LOCKED_DOMAINS("lockedDomains");

        private final String element;

        Item(String element) {
            this.element = element;
        }

        public String element() {
            return element;
        }
    }

    public AccountInfo {
        Objects.requireNonNull(profileId, "profileId");
        items = items == null || items.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(items));
    }

    public static final class Builder {
        private final ProfileId profileId;
        private final Set<Item> items = EnumSet.noneOf(Item.class);

        public Builder(ProfileId profileId) {
            this.profileId = Objects.requireNonNull(profileId, "profileId");
        }

        public Builder item(Item value) {
            items.add(Objects.requireNonNull(value, "item"));
            return this;
        }

        /** Requests every element including the list of locked domains. */
        public Builder all() {
            items.addAll(EnumSet.allOf(Item.class));
            return this;
        }

        public AccountInfo build() {
            return new AccountInfo(profileId, items);
        }
    }
}
