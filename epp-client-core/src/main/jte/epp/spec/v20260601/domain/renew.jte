@import kz.newt.eppclient.EppTemplateModels.DomainRenewCommand
@import kz.newt.eppclient.EppXml
@param DomainRenewCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><renew>
    <domain:renew xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name>${EppXml.escape(model.domain().name())}</domain:name>
        <domain:curExpDate>${model.domain().currentExpirationDate().toString()}</domain:curExpDate>
        @if(model.domain().period() != null)
            <domain:period unit="${model.domain().period().unit().value()}">${model.domain().period().value()}</domain:period>
        @endif
    </domain:renew>
</renew><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
