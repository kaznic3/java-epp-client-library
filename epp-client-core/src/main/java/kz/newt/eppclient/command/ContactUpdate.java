package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.contactId;
import static kz.newt.eppclient.command.EppValidation.optional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponses;

/** Базовая RFC 5733 модель {@code contact:update} для профилей KazNIC. */
public abstract non-sealed class ContactUpdate implements EppCommand<EppResponses.ContactUpdate> {
    private final EppSpecification specification;
    private final String id;
    private final List<PostalInfo> postalInfos;
    private final ContactPhone voice;
    private final ContactPhone fax;
    private final String email;
    private final ContactAuthInfo newAuthInfo;
    private final ContactDisclosure disclosure;
    private final Set<ContactStatus> addedStatuses;
    private final Set<ContactStatus> removedStatuses;
    private final List<ContactStatusChange> addedStatusChanges;
    private final List<ContactStatusChange> removedStatusChanges;
    private final boolean clearVoice;
    private final boolean clearFax;
    private final boolean clearAuthInfo;

    protected ContactUpdate(Builder<?> builder, boolean extensionChanges) {
        specification = builder.specification();
        id = contactId(builder.id);
        postalInfos = validatedPostalInfos(builder.postalInfos);
        voice = builder.voice;
        fax = builder.fax;
        email = EppValidation.email(builder.email, false);
        newAuthInfo = builder.newAuthInfo;
        disclosure = builder.disclosure;
        clearVoice = builder.clearVoice;
        clearFax = builder.clearFax;
        clearAuthInfo = builder.clearAuthInfo;
        rejectSetAndClear(voice, clearVoice, "phone");
        rejectSetAndClear(fax, clearFax, "fax");
        rejectSetAndClear(newAuthInfo, clearAuthInfo, "contact authInfo");
        EnumSet<ContactStatus> both = EnumSet.noneOf(ContactStatus.class);
        both.addAll(builder.addStatusChanges.keySet());
        both.retainAll(builder.removeStatusChanges.keySet());
        if (!both.isEmpty()) {
            throw new IllegalArgumentException(
                    "Status cannot be added and removed at the same time: " + both);
        }
        EnumSet<ContactStatus> added = EnumSet.noneOf(ContactStatus.class);
        added.addAll(builder.addStatusChanges.keySet());
        EnumSet<ContactStatus> removed = EnumSet.noneOf(ContactStatus.class);
        removed.addAll(builder.removeStatusChanges.keySet());
        addedStatuses = Collections.unmodifiableSet(added);
        removedStatuses = Collections.unmodifiableSet(removed);
        addedStatusChanges = List.copyOf(builder.addStatusChanges.values());
        removedStatusChanges = List.copyOf(builder.removeStatusChanges.values());
        if (!hasChgChanges()
                && addedStatuses.isEmpty()
                && removedStatuses.isEmpty()
                && !extensionChanges) {
            throw new IllegalArgumentException("Enter at least one value to update");
        }
    }

    @Override
    public final String operation() {
        return "contact:update";
    }

    public final String id() {
        return id;
    }

    /** Первый изменяемый блок либо {@code null}; сохранён для совместимости. */
    public final PostalInfo postalInfo() {
        return postalInfos.isEmpty() ? null : postalInfos.getFirst();
    }

    public final List<PostalInfo> postalInfos() {
        return postalInfos;
    }

    public final boolean hasPostalChanges() {
        return !postalInfos.isEmpty();
    }

    public final boolean hasChgChanges() {
        return hasPostalChanges()
                || voice != null
                || fax != null
                || email != null
                || newAuthInfo != null
                || disclosure != null
                || clearVoice
                || clearFax
                || clearAuthInfo;
    }

    public final Set<ContactStatus> addedStatuses() {
        return addedStatuses;
    }

    public final Set<ContactStatus> removedStatuses() {
        return removedStatuses;
    }

    public final List<ContactStatusChange> addedStatusChanges() {
        return addedStatusChanges;
    }

    public final List<ContactStatusChange> removedStatusChanges() {
        return removedStatusChanges;
    }

    public final String voice() {
        return voice == null ? null : voice.number();
    }

    public final ContactPhone voicePhone() {
        return voice;
    }

    public final String fax() {
        return fax == null ? null : fax.number();
    }

    public final ContactPhone faxPhone() {
        return fax;
    }

    public final String email() {
        return email;
    }

    public final String newAuthInfo() {
        return newAuthInfo == null ? null : newAuthInfo.password();
    }

    public final ContactAuthInfo newAuthInfoData() {
        return newAuthInfo;
    }

    public final ContactDisclosure disclosure() {
        return disclosure;
    }

    public final boolean clearVoice() {
        return clearVoice;
    }

    public final boolean clearFax() {
        return clearFax;
    }

    public final boolean clearAuthInfo() {
        return clearAuthInfo;
    }

    private static List<PostalInfo> validatedPostalInfos(List<PostalInfo> values) {
        if (values.size() > 2) {
            throw new IllegalArgumentException("Contact update accepts at most two postal blocks");
        }
        EnumSet<ContactPostalType> types = EnumSet.noneOf(ContactPostalType.class);
        for (PostalInfo value : values) {
            Objects.requireNonNull(value, "postal info");
            if (!types.add(value.type())) {
                throw new IllegalArgumentException(
                        "Duplicate contact postal type: " + value.type().value());
            }
        }
        return List.copyOf(values);
    }

    private static void rejectSetAndClear(Object value, boolean clear, String name) {
        if (value != null && clear) {
            throw new IllegalArgumentException(
                    name + " cannot be set and cleared at the same time");
        }
    }

    @Override
    public final EppSpecification specification() {
        return specification;
    }

    public abstract static class Builder<B extends Builder<B>> extends EppCommandBuilder<B> {
        private String id;
        private final List<PostalInfo> postalInfos = new ArrayList<>();
        private ContactPhone voice;
        private ContactPhone fax;
        private String email;
        private ContactAuthInfo newAuthInfo;
        private ContactDisclosure disclosure;
        private final EnumMap<ContactStatus, ContactStatusChange> addStatusChanges =
                new EnumMap<>(ContactStatus.class);
        private final EnumMap<ContactStatus, ContactStatusChange> removeStatusChanges =
                new EnumMap<>(ContactStatus.class);
        private boolean clearVoice;
        private boolean clearFax;
        private boolean clearAuthInfo;

        protected Builder(EppSpecification specification) {
            super(specification);
        }

        public final B id(String value) {
            id = value;
            return self();
        }

        /** Заменяет список изменяемых почтовых блоков одним полным блоком. */
        public final B postalInfo(PostalInfo value) {
            postalInfos.clear();
            if (value != null) postalInfos.add(value);
            return self();
        }

        public final B addPostalInfo(PostalInfo value) {
            postalInfos.add(Objects.requireNonNull(value, "postal info"));
            return self();
        }

        public final B voice(String value) {
            voice = optional(value) == null ? null : new ContactPhone(value);
            return self();
        }

        public final B voice(String number, String extension) {
            voice = new ContactPhone(number, extension);
            return self();
        }

        public final B voice(ContactPhone value) {
            voice = value;
            return self();
        }

        public final B fax(String value) {
            fax = optional(value) == null ? null : new ContactPhone(value);
            return self();
        }

        public final B fax(String number, String extension) {
            fax = new ContactPhone(number, extension);
            return self();
        }

        public final B fax(ContactPhone value) {
            fax = value;
            return self();
        }

        public final B email(String value) {
            email = value;
            return self();
        }

        public final B newAuthInfo(String value) {
            newAuthInfo = optional(value) == null ? null : new ContactAuthInfo(value);
            return self();
        }

        public final B newAuthInfo(String password, String roid) {
            newAuthInfo = new ContactAuthInfo(password, roid);
            return self();
        }

        public final B newAuthInfo(ContactAuthInfo value) {
            newAuthInfo = value;
            return self();
        }

        public final B disclosure(ContactDisclosure value) {
            disclosure = value;
            return self();
        }

        public final B clearVoice() {
            clearVoice = true;
            return self();
        }

        public final B clearFax() {
            clearFax = true;
            return self();
        }

        public final B clearAuthInfo() {
            clearAuthInfo = true;
            return self();
        }

        public final B addStatus(ContactStatus status) {
            return addStatus(new ContactStatusChange(status));
        }

        public final B addStatus(ContactStatus status, String reason, String language) {
            return addStatus(new ContactStatusChange(status, reason, language));
        }

        public final B addStatus(ContactStatusChange change) {
            Objects.requireNonNull(change, "status change");
            addStatusChanges.put(change.status(), change);
            return self();
        }

        public final B removeStatus(ContactStatus status) {
            return removeStatus(new ContactStatusChange(status));
        }

        public final B removeStatus(ContactStatus status, String reason, String language) {
            return removeStatus(new ContactStatusChange(status, reason, language));
        }

        public final B removeStatus(ContactStatusChange change) {
            Objects.requireNonNull(change, "status change");
            removeStatusChanges.put(change.status(), change);
            return self();
        }

        public abstract ContactUpdate build();
    }
}
