@import kz.newt.eppclient.EppTemplateModels.DomainTransferCommand
@import kz.newt.eppclient.EppXml
@param DomainTransferCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command>
    <transfer op="${model.domain().transferOperation().value()}"><domain:transfer xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name>${EppXml.escape(model.domain().name())}</domain:name>
        @if(model.domain().period() != null)
            <domain:period unit="${model.domain().period().unit().value()}">${model.domain().period().value()}</domain:period>
        @endif
        @if(model.domain().authInfo() != null)
            <domain:authInfo><domain:pw>${EppXml.escape(model.domain().authInfo())}</domain:pw></domain:authInfo>
        @endif
    </domain:transfer></transfer>
    <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
</command></epp>
