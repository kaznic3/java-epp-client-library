@import kz.newt.eppclient.EppTemplateModels.ContactUpdate2026Command
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.ContactDisclosureField
@import kz.newt.eppclient.command.ContactStatusChange
@import kz.newt.eppclient.command.PostalInfo
@param ContactUpdate2026Command model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command>
        <update>
            <contact:update xmlns:contact="${EppXml.CONTACT_URI}">
                <contact:id>${EppXml.escape(model.contact().id())}</contact:id>
                @if(!model.contact().addedStatuses().isEmpty())
                    <contact:add>
                        @for(ContactStatusChange change : model.contact().addedStatusChanges())
                            @if(change.reason() == null)
                                <contact:status s="${change.status().value()}"/>
                            @else
                                @if(change.language() == null)
                                    <contact:status s="${change.status().value()}">${EppXml.escape(change.reason())}</contact:status>
                                @else
                                    <contact:status s="${change.status().value()}" lang="${EppXml.escape(change.language())}">${EppXml.escape(change.reason())}</contact:status>
                                @endif
                            @endif
                        @endfor
                    </contact:add>
                @endif
                @if(!model.contact().removedStatuses().isEmpty())
                    <contact:rem>
                        @for(ContactStatusChange change : model.contact().removedStatusChanges())
                            @if(change.reason() == null)
                                <contact:status s="${change.status().value()}"/>
                            @else
                                @if(change.language() == null)
                                    <contact:status s="${change.status().value()}">${EppXml.escape(change.reason())}</contact:status>
                                @else
                                    <contact:status s="${change.status().value()}" lang="${EppXml.escape(change.language())}">${EppXml.escape(change.reason())}</contact:status>
                                @endif
                            @endif
                        @endfor
                    </contact:rem>
                @endif
                @if(model.contact().hasChgChanges())
                <contact:chg>
                    @if(model.contact().hasPostalChanges())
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
                    @endif
                    @if(model.contact().voicePhone() != null)
                        @if(model.contact().voicePhone().extension() == null)
                            <contact:voice>${EppXml.escape(model.contact().voicePhone().number())}</contact:voice>
                        @else
                            <contact:voice x="${EppXml.escape(model.contact().voicePhone().extension())}">${EppXml.escape(model.contact().voicePhone().number())}</contact:voice>
                        @endif
                    @endif
                    @if(model.contact().clearVoice())
                        <contact:voice/>
                    @endif
                    @if(model.contact().faxPhone() != null)
                        @if(model.contact().faxPhone().extension() == null)
                            <contact:fax>${EppXml.escape(model.contact().faxPhone().number())}</contact:fax>
                        @else
                            <contact:fax x="${EppXml.escape(model.contact().faxPhone().extension())}">${EppXml.escape(model.contact().faxPhone().number())}</contact:fax>
                        @endif
                    @endif
                    @if(model.contact().clearFax())
                        <contact:fax/>
                    @endif
                    @if(model.contact().email() != null)
                        <contact:email>${EppXml.escape(model.contact().email())}</contact:email>
                    @endif
                    @if(model.contact().newAuthInfo() != null)
                        <contact:authInfo>
                            @if(model.contact().newAuthInfoData().roid() == null)
                                <contact:pw>${EppXml.escape(model.contact().newAuthInfo())}</contact:pw>
                            @else
                                <contact:pw roid="${EppXml.escape(model.contact().newAuthInfoData().roid())}">${EppXml.escape(model.contact().newAuthInfo())}</contact:pw>
                            @endif
                        </contact:authInfo>
                    @endif
                    @if(model.contact().clearAuthInfo())
                        <contact:authInfo><contact:pw/></contact:authInfo>
                    @endif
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
                </contact:chg>
                @endif
            </contact:update>
        </update>
        @if(model.contact().hasResidenceDetails())
            <extension>
                <contact-ext:update xmlns:contact-ext="${model.namespaces().uri(EppXml.CONTACT_EXTENSION_URI)}">
                    <contact-ext:residenceDetails country="${EppXml.escape(model.contact().residenceCountry())}">
                        <contact-ext:externalIdType>${EppXml.escape(model.contact().residenceIdType())}</contact-ext:externalIdType>
                        <contact-ext:externalIdValue>${EppXml.escape(model.contact().residenceIdValue())}</contact-ext:externalIdValue>
                    </contact-ext:residenceDetails>
                </contact-ext:update>
            </extension>
        @endif
        <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
    </command>
</epp>
