@import kz.newt.eppclient.EppTemplateModels.DomainDeleteCommand
@import kz.newt.eppclient.EppXml
@param DomainDeleteCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><delete>
    <domain:delete xmlns:domain="${EppXml.DOMAIN_URI}"><domain:name>${EppXml.escape(model.domain().name())}</domain:name></domain:delete>
</delete><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
