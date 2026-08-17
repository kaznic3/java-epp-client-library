@import kz.newt.eppclient.EppTemplateModels.ContactInfoCommand
@import kz.newt.eppclient.EppXml
@param ContactInfoCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command>
        <info>
            <contact:info xmlns:contact="${EppXml.CONTACT_URI}">
                <contact:id>${EppXml.escape(model.contact().id())}</contact:id>
                @if(model.contact().authInfo() != null)
                    <contact:authInfo>
                        @if(model.contact().authInfoData().roid() == null)
                            <contact:pw>${EppXml.escape(model.contact().authInfo())}</contact:pw>
                        @else
                            <contact:pw roid="${EppXml.escape(model.contact().authInfoData().roid())}">${EppXml.escape(model.contact().authInfo())}</contact:pw>
                        @endif
                    </contact:authInfo>
                @endif
            </contact:info>
        </info>
        <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
    </command>
</epp>
