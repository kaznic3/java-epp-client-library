package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;

/** Ссылка домена на административный, технический или платёжный контакт. */
public record DomainContact(DomainContactType type, String id) {
    public DomainContact {
        type = Objects.requireNonNull(type, "domain contact type");
        id = required(id, "domain contact ID");
    }
}
