package kz.kaznic.eppclient.profile.v1;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.EppOperation;

/**
 * .KZ registry account-1.0 {@code <info><account:info>}: registrar balance, credit limit, locked
 * amount and the domains the amount is locked for. With no items the server returns balance, credit
 * limit and locked amount.
 *
 * @param profile .KZ profile used to encode the request.
 * @param items Account information items requested from the registry.
 */
@EppOperation("account:info")
public record AccountInfo(kz.kaznic.eppclient.profile.Profile profile, Set<Item> items)
        implements EppCommand<AccountInfoResult> {
    /** Element of account:info that the request asks for. */
    public enum Item {
        /** Current balance. */
        BALANCE("balance"),
        /** Credit allowed beyond the balance. */
        CREDIT_LIMIT("creditLimit"),
        /** Total amount held for operations still being executed. */
        LOCKED_AMOUNT("lockedAmount"),
        /** Per-domain breakdown of the locked amount; returned only when requested. */
        LOCKED_DOMAINS("lockedDomains");

        private final String element;

        Item(String element) {
            this.element = element;
        }

        /**
         * Returns the local name of the request element.
         *
         * @return element name in the account namespace
         */
        public String element() {
            return element;
        }
    }

    /**
     * Copies the requested items; an empty or null set asks for the server defaults.
     *
     * @throws NullPointerException if the profile is null
     */
    public AccountInfo {
        Objects.requireNonNull(profile, "profile");
        items = items == null || items.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(items));
    }

    /** Collects the requested items; without items the server returns its default set. */
    public static final class Builder {
        private final kz.kaznic.eppclient.profile.Profile profile;
        private final Set<Item> items = EnumSet.noneOf(Item.class);

        /**
         * Starts an account request for a profile.
         *
         * @param profile non-null profile used to encode the command
         * @throws NullPointerException if profile is null
         */
        public Builder(kz.kaznic.eppclient.profile.Profile profile) {
            this.profile = Objects.requireNonNull(profile, "profile");
        }

        /**
         * Adds one requested item.
         *
         * @param value non-null item
         * @return this builder
         * @throws NullPointerException if value is null
         */
        public Builder item(Item value) {
            items.add(Objects.requireNonNull(value, "item"));
            return this;
        }

        /**
         * Requests every element including the list of locked domains.
         *
         * @return this builder
         */
        public Builder all() {
            items.addAll(EnumSet.allOf(Item.class));
            return this;
        }

        /**
         * Creates the account:info command.
         *
         * @return immutable command with a snapshot of the items
         */
        public AccountInfo build() {
            return new AccountInfo(profile, items);
        }
    }
}
