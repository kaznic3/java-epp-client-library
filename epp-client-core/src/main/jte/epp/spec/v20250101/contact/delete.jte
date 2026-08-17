@import kz.newt.eppclient.EppTemplateModels.ContactDeleteCommand
@import kz.newt.eppclient.EppXml
@param ContactDeleteCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command>
        <delete>
            <contact:delete xmlns:contact="${EppXml.CONTACT_URI}">
                <contact:id>${EppXml.escape(model.contact().id())}</contact:id>
            </contact:delete>
        </delete>
        <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
    </command>
</epp>
