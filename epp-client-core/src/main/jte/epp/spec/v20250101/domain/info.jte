@import kz.newt.eppclient.EppTemplateModels.DomainInfoCommand
@import kz.newt.eppclient.EppXml
@param DomainInfoCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><info>
    <domain:info xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name hosts="${model.domain().hosts().value()}">${EppXml.escape(model.domain().name())}</domain:name>
        @if(model.domain().authInfo() != null)
            <domain:authInfo><domain:pw>${EppXml.escape(model.domain().authInfo())}</domain:pw></domain:authInfo>
        @endif
    </domain:info>
</info><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
