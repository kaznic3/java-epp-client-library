@import kz.newt.eppclient.EppTemplateModels.HostCreateCommand
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.HostAddress
@param HostCreateCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><create><host:create xmlns:host="${EppXml.HOST_URI}">
    <host:name>${EppXml.escape(model.host().name())}</host:name>
    @for(HostAddress address : model.host().addresses())
        <host:addr ip="${address.version().value()}">${EppXml.escape(address.value())}</host:addr>
    @endfor
</host:create></create><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
