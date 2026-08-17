@import kz.newt.eppclient.EppTemplateModels.HostCheckCommand
@import kz.newt.eppclient.EppXml
@param HostCheckCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><check><host:check xmlns:host="${EppXml.HOST_URI}">
    @for(String name : model.host().names())
        <host:name>${EppXml.escape(name)}</host:name>
    @endfor
</host:check></check><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
