@import kz.newt.eppclient.EppTemplateModels.ContactCreate2026Command
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.ContactDisclosureField
@import kz.newt.eppclient.command.PostalInfo
@param ContactCreate2026Command model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command>
        <create>
            <contact:create xmlns:contact="${EppXml.CONTACT_URI}">
                <contact:id>${EppXml.escape(model.contact().id())}</contact:id>
                @for(PostalInfo postal : model.contact().postalInfos())
                    <contact:postalInfo type="${postal.type().value()}">
                        <contact:name>${EppXml.escape(postal.name())}</contact:name>
                        <contact:org>${EppXml.escape(postal.organization())}</contact:org>
                        <contact:addr>
                            @for(String street : postal.streets())
                                <contact:street>${EppXml.escape(street)}</contact:street>
                            @endfor
                            <contact:city>${EppXml.escape(postal.city())}</contact:city>
                            <contact:sp>${EppXml.escape(postal.province())}</contact:sp>
                            <contact:pc>${EppXml.escape(postal.postalCode())}</contact:pc>
                            <contact:cc>${EppXml.escape(postal.country())}</contact:cc>
                        </contact:addr>
                    </contact:postalInfo>
                @endfor
                @if(model.contact().voicePhone() != null)
                    @if(model.contact().voicePhone().extension() == null)
                        <contact:voice>${EppXml.escape(model.contact().voicePhone().number())}</contact:voice>
                    @else
                        <contact:voice x="${EppXml.escape(model.contact().voicePhone().extension())}">${EppXml.escape(model.contact().voicePhone().number())}</contact:voice>
                    @endif
                @endif
                @if(model.contact().faxPhone() != null)
                    @if(model.contact().faxPhone().extension() == null)
                        <contact:fax>${EppXml.escape(model.contact().faxPhone().number())}</contact:fax>
                    @else
                        <contact:fax x="${EppXml.escape(model.contact().faxPhone().extension())}">${EppXml.escape(model.contact().faxPhone().number())}</contact:fax>
                    @endif
                @endif
                <contact:email>${EppXml.escape(model.contact().email())}</contact:email>
                <contact:authInfo>
                    @if(model.contact().authInfoData().roid() == null)
                        <contact:pw>${EppXml.escape(model.contact().authInfo())}</contact:pw>
                    @else
                        <contact:pw roid="${EppXml.escape(model.contact().authInfoData().roid())}">${EppXml.escape(model.contact().authInfo())}</contact:pw>
                    @endif
                </contact:authInfo>
                @if(model.contact().disclosure() != null)
                    <contact:disclose flag="${model.contact().disclosure().allow() ? "1" : "0"}">
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.NAME_INTERNATIONAL))
                            <contact:name type="int"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.NAME_LOCALIZED))
                            <contact:name type="loc"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.ORGANIZATION_INTERNATIONAL))
                            <contact:org type="int"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.ORGANIZATION_LOCALIZED))
                            <contact:org type="loc"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.ADDRESS_INTERNATIONAL))
                            <contact:addr type="int"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.ADDRESS_LOCALIZED))
                            <contact:addr type="loc"/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.VOICE))
                            <contact:voice/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.FAX))
                            <contact:fax/>
                        @endif
                        @if(model.contact().disclosure().fields().contains(ContactDisclosureField.EMAIL))
                            <contact:email/>
                        @endif
                    </contact:disclose>
                @endif
            </contact:create>
        </create>
        @if(model.contact().hasResidenceDetails())
            <extension>
                <contact-ext:create xmlns:contact-ext="${model.namespaces().uri(EppXml.CONTACT_EXTENSION_URI)}">
                    <contact-ext:residenceDetails country="${EppXml.escape(model.contact().residenceCountry())}">
                        <contact-ext:externalIdType>${EppXml.escape(model.contact().residenceIdType())}</contact-ext:externalIdType>
                        <contact-ext:externalIdValue>${EppXml.escape(model.contact().residenceIdValue())}</contact-ext:externalIdValue>
                    </contact-ext:residenceDetails>
                </contact-ext:create>
            </extension>
        @endif
        <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
    </command>
</epp>
