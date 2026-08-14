@import kz.newt.eppclient.EppTemplateModels.HostDeleteCommand
@import kz.newt.eppclient.EppXml
@param HostDeleteCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><delete><host:delete xmlns:host="${EppXml.HOST_URI}">
    <host:name>${EppXml.escape(model.host().name())}</host:name>
</host:delete></delete><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
