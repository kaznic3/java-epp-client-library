@import kz.newt.eppclient.EppTemplateModels.DomainUpdate2026Command
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.DomainContact
@import kz.newt.eppclient.command.DomainStatus
@import kz.newt.eppclient.command.DomainDigitalSignature
@import kz.newt.eppclient.command.DnsSecDsData
@import kz.newt.eppclient.command.DnsSecKeyData
@param DomainUpdate2026Command model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><update>
    <domain:update xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name>${EppXml.escape(model.domain().name())}</domain:name>
        @if(model.domain().hasAdditions())
            <domain:add>
                @if(!model.domain().addedNameServers().isEmpty())
                    <domain:ns>@for(String ns : model.domain().addedNameServers())<domain:hostObj>${EppXml.escape(ns)}</domain:hostObj>@endfor</domain:ns>
                @endif
                @for(DomainContact contact : model.domain().addedContacts())
                    <domain:contact type="${contact.type().value()}">${EppXml.escape(contact.id())}</domain:contact>
                @endfor
                @for(DomainStatus status : model.domain().addedStatuses())
                    <domain:status s="${status.value()}"/>
                @endfor
            </domain:add>
        @endif
        @if(model.domain().hasRemovals())
            <domain:rem>
                @if(!model.domain().removedNameServers().isEmpty())
                    <domain:ns>@for(String ns : model.domain().removedNameServers())<domain:hostObj>${EppXml.escape(ns)}</domain:hostObj>@endfor</domain:ns>
                @endif
                @for(DomainContact contact : model.domain().removedContacts())
                    <domain:contact type="${contact.type().value()}">${EppXml.escape(contact.id())}</domain:contact>
                @endfor
                @for(DomainStatus status : model.domain().removedStatuses())
                    <domain:status s="${status.value()}"/>
                @endfor
            </domain:rem>
        @endif
        @if(model.domain().hasChanges())
            <domain:chg>
                @if(model.domain().registrant() != null)
                    <domain:registrant>${EppXml.escape(model.domain().registrant())}</domain:registrant>
                @endif
                @if(model.domain().newAuthInfo() != null)
                    <domain:authInfo><domain:pw>${EppXml.escape(model.domain().newAuthInfo())}</domain:pw></domain:authInfo>
                @endif
                @if(model.domain().clearAuthInfo())
                    <domain:authInfo><domain:null/></domain:authInfo>
                @endif
            </domain:chg>
        @endif
    </domain:update>
</update>
@if(model.domain().hasExtensions() || model.domain().hasKzLawChanges())
    <extension>
        @if(model.domain().serverLocation() != null)
            <srvloc:update xmlns:srvloc="${model.namespaces().uri(EppXml.SERVER_LOCATION_EXTENSION_URI)}">
                <srvloc:street>${EppXml.escape(model.domain().serverLocation().street())}</srvloc:street>
                <srvloc:city>${EppXml.escape(model.domain().serverLocation().city())}</srvloc:city>
                <srvloc:sp>${EppXml.escape(model.domain().serverLocation().province())}</srvloc:sp>
            </srvloc:update>
        @endif
        @if(model.domain().hasKzLawChanges())
            <kz-law-ext:update xmlns:kz-law-ext="${model.namespaces().uri(EppXml.KZ_LAW_EXTENSION_2_URI)}">
                @if(model.domain().registrationPurpose() != null)
                    <kz-law-ext:registration-purpose>${EppXml.escape(model.domain().registrationPurpose())}</kz-law-ext:registration-purpose>
                @endif
                @if(!model.domain().digitalSignatures().isEmpty())
                    <kz-law-ext:digitalSignatures>
                        @for(DomainDigitalSignature signature : model.domain().digitalSignatures())
                            <kz-law-ext:digitalSignature actionType="${DomainDigitalSignature.ACTION_TYPE}">
                                <kz-law-ext:signatureValue docSpecAlg="${DomainDigitalSignature.DOCUMENT_SPECIFICATION}" signerRole="${signature.signerRole()}">${EppXml.escape(signature.value())}</kz-law-ext:signatureValue>
                            </kz-law-ext:digitalSignature>
                        @endfor
                    </kz-law-ext:digitalSignatures>
                @endif
            </kz-law-ext:update>
        @endif
        @if(model.domain().dnsSec() != null)
            <secDNS:update xmlns:secDNS="${model.namespaces().uri(EppXml.DNSSEC_EXTENSION_URI)}" urgent="${model.domain().dnsSec().urgent()}">
                @if(model.domain().dnsSec().hasRemovals())
                    <secDNS:rem>
                    @if(model.domain().dnsSec().removeAll())
                        <secDNS:all>true</secDNS:all>
                    @endif
                    @for(DnsSecDsData ds : model.domain().dnsSec().removedDsData())
                        <secDNS:dsData><secDNS:keyTag>${ds.keyTag()}</secDNS:keyTag><secDNS:alg>${ds.algorithm()}</secDNS:alg><secDNS:digestType>${ds.digestType()}</secDNS:digestType><secDNS:digest>${ds.digest()}</secDNS:digest></secDNS:dsData>
                    @endfor
                    @for(DnsSecKeyData key : model.domain().dnsSec().removedKeyData())
                        <secDNS:keyData><secDNS:flags>${key.flags()}</secDNS:flags><secDNS:protocol>${key.protocol()}</secDNS:protocol><secDNS:alg>${key.algorithm()}</secDNS:alg><secDNS:pubKey>${key.publicKey()}</secDNS:pubKey></secDNS:keyData>
                    @endfor
                    </secDNS:rem>
                @endif
                @if(model.domain().dnsSec().hasAdditions())
                    <secDNS:add>
                    @for(DnsSecDsData ds : model.domain().dnsSec().addedDsData())
                        <secDNS:dsData><secDNS:keyTag>${ds.keyTag()}</secDNS:keyTag><secDNS:alg>${ds.algorithm()}</secDNS:alg><secDNS:digestType>${ds.digestType()}</secDNS:digestType><secDNS:digest>${ds.digest()}</secDNS:digest>@if(ds.keyData() != null)<secDNS:keyData><secDNS:flags>${ds.keyData().flags()}</secDNS:flags><secDNS:protocol>${ds.keyData().protocol()}</secDNS:protocol><secDNS:alg>${ds.keyData().algorithm()}</secDNS:alg><secDNS:pubKey>${ds.keyData().publicKey()}</secDNS:pubKey></secDNS:keyData>@endif</secDNS:dsData>
                    @endfor
                    @for(DnsSecKeyData key : model.domain().dnsSec().addedKeyData())
                        <secDNS:keyData><secDNS:flags>${key.flags()}</secDNS:flags><secDNS:protocol>${key.protocol()}</secDNS:protocol><secDNS:alg>${key.algorithm()}</secDNS:alg><secDNS:pubKey>${key.publicKey()}</secDNS:pubKey></secDNS:keyData>
                    @endfor
                    </secDNS:add>
                @endif
                @if(model.domain().dnsSec().maxSignatureLifetime() != null)
                    <secDNS:chg><secDNS:maxSigLife>${model.domain().dnsSec().maxSignatureLifetime()}</secDNS:maxSigLife></secDNS:chg>
                @endif
            </secDNS:update>
        @endif
    </extension>
@endif
<clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
