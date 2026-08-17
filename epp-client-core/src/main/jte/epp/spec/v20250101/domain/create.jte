@import kz.newt.eppclient.EppTemplateModels.DomainCreateCommand
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.DomainContact
@import kz.newt.eppclient.command.DnsSecDsData
@import kz.newt.eppclient.command.DnsSecKeyData
@param DomainCreateCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><create>
    <domain:create xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name>${EppXml.escape(model.domain().name())}</domain:name>
        @if(model.domain().period() != null)
            <domain:period unit="${model.domain().period().unit().value()}">${model.domain().period().value()}</domain:period>
        @endif
        @if(!model.domain().nameServers().isEmpty())
            <domain:ns>
                @for(String nameServer : model.domain().nameServers())
                    <domain:hostObj>${EppXml.escape(nameServer)}</domain:hostObj>
                @endfor
            </domain:ns>
        @endif
        <domain:registrant>${EppXml.escape(model.domain().registrant())}</domain:registrant>
        @for(DomainContact contact : model.domain().contacts())
            <domain:contact type="${contact.type().value()}">${EppXml.escape(contact.id())}</domain:contact>
        @endfor
        <domain:authInfo><domain:pw>${EppXml.escape(model.domain().authInfo())}</domain:pw></domain:authInfo>
    </domain:create>
</create>
@if(model.domain().hasExtensions())
    <extension>
        @if(model.domain().serverLocation() != null)
            <srvloc:create xmlns:srvloc="${model.namespaces().uri(EppXml.SERVER_LOCATION_EXTENSION_URI)}">
                <srvloc:street>${EppXml.escape(model.domain().serverLocation().street())}</srvloc:street>
                <srvloc:city>${EppXml.escape(model.domain().serverLocation().city())}</srvloc:city>
                <srvloc:sp>${EppXml.escape(model.domain().serverLocation().province())}</srvloc:sp>
            </srvloc:create>
        @endif
        @if(model.domain().registrationPurpose() != null)
            <kz-law-ext:create xmlns:kz-law-ext="${model.namespaces().uri(EppXml.KZ_LAW_EXTENSION_1_URI)}">
                <kz-law-ext:registration-purpose>${EppXml.escape(model.domain().registrationPurpose())}</kz-law-ext:registration-purpose>
            </kz-law-ext:create>
        @endif
        @if(model.domain().dnsSec() != null)
            <secDNS:create xmlns:secDNS="${model.namespaces().uri(EppXml.DNSSEC_EXTENSION_URI)}">
                @if(model.domain().dnsSec().maxSignatureLifetime() != null)
                    <secDNS:maxSigLife>${model.domain().dnsSec().maxSignatureLifetime()}</secDNS:maxSigLife>
                @endif
                @for(DnsSecDsData ds : model.domain().dnsSec().dsData())
                    <secDNS:dsData><secDNS:keyTag>${ds.keyTag()}</secDNS:keyTag><secDNS:alg>${ds.algorithm()}</secDNS:alg><secDNS:digestType>${ds.digestType()}</secDNS:digestType><secDNS:digest>${ds.digest()}</secDNS:digest>
                        @if(ds.keyData() != null)
                            <secDNS:keyData><secDNS:flags>${ds.keyData().flags()}</secDNS:flags><secDNS:protocol>${ds.keyData().protocol()}</secDNS:protocol><secDNS:alg>${ds.keyData().algorithm()}</secDNS:alg><secDNS:pubKey>${ds.keyData().publicKey()}</secDNS:pubKey></secDNS:keyData>
                        @endif
                    </secDNS:dsData>
                @endfor
                @for(DnsSecKeyData key : model.domain().dnsSec().keyData())
                    <secDNS:keyData><secDNS:flags>${key.flags()}</secDNS:flags><secDNS:protocol>${key.protocol()}</secDNS:protocol><secDNS:alg>${key.algorithm()}</secDNS:alg><secDNS:pubKey>${key.publicKey()}</secDNS:pubKey></secDNS:keyData>
                @endfor
            </secDNS:create>
        @endif
    </extension>
@endif
<clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
