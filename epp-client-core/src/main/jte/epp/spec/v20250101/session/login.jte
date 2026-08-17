@import kz.newt.eppclient.EppTemplateModels.Login
@import kz.newt.eppclient.EppXml
@param Login model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
    <command>
        <login>
            <clID>${EppXml.escape(model.settings().login())}</clID>
            <pw>${EppXml.escape(model.settings().password())}</pw>
            <options><version>1.0</version><lang>en</lang></options>
            <svcs>
                @for(String objectUri : model.objectUris())
                    <objURI>${EppXml.escape(objectUri)}</objURI>
                @endfor
                @if(!model.extensionUris().isEmpty())
                    <svcExtension>
                        @for(String extensionUri : model.extensionUris())
                            <extURI>${EppXml.escape(extensionUri)}</extURI>
                        @endfor
                    </svcExtension>
                @endif
            </svcs>
        </login>
        <clTRID>${EppXml.escape(model.transactionId())}</clTRID>
    </command>
</epp>
