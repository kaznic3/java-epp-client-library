@import kz.newt.eppclient.EppTemplateModels.ContactCheckCommand
@import kz.newt.eppclient.EppXml
@param ContactCheckCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><check>
    <contact:check xmlns:contact="${EppXml.CONTACT_URI}">
        @for(String id : model.contact().ids())
            <contact:id>${EppXml.escape(id)}</contact:id>
        @endfor
    </contact:check>
</check><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
