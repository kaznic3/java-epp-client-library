@import kz.newt.eppclient.EppTemplateModels.HostUpdateCommand
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.HostAddress
@import kz.newt.eppclient.command.HostStatus
@param HostUpdateCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><update><host:update xmlns:host="${EppXml.HOST_URI}">
    <host:name>${EppXml.escape(model.host().name())}</host:name>
    @if(model.host().hasAdditions())
        <host:add>
        @for(HostAddress address : model.host().addedAddresses())
            <host:addr ip="${address.version().value()}">${EppXml.escape(address.value())}</host:addr>
        @endfor
        @for(HostStatus status : model.host().addedStatuses())
            <host:status s="${status.value()}"/>
        @endfor
        </host:add>
    @endif
    @if(model.host().hasRemovals())
        <host:rem>
        @for(HostAddress address : model.host().removedAddresses())
            <host:addr ip="${address.version().value()}">${EppXml.escape(address.value())}</host:addr>
        @endfor
        @for(HostStatus status : model.host().removedStatuses())
            <host:status s="${status.value()}"/>
        @endfor
        </host:rem>
    @endif
    @if(model.host().newName() != null)
        <host:chg><host:name>${EppXml.escape(model.host().newName())}</host:name></host:chg>
    @endif
</host:update></update><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
