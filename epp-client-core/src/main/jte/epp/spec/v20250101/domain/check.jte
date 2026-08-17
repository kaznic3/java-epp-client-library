@import kz.newt.eppclient.EppTemplateModels.DomainCheckCommand
@import kz.newt.eppclient.EppXml
@param DomainCheckCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command><check><domain:check xmlns:domain="${EppXml.DOMAIN_URI}">
        @for(String name : model.domain().names())
            <domain:name>${EppXml.escape(name)}</domain:name>
        @endfor
    </domain:check></check><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command>
</epp>
