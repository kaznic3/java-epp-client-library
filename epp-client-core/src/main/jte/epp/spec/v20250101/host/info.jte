@import kz.newt.eppclient.EppTemplateModels.HostInfoCommand
@import kz.newt.eppclient.EppXml
@param HostInfoCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><info><host:info xmlns:host="${EppXml.HOST_URI}">
    <host:name>${EppXml.escape(model.host().name())}</host:name>
</host:info></info><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
