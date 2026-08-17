@import kz.newt.eppclient.EppTemplateModels.DomainRestoreCommand
@import kz.newt.eppclient.EppXml
@param DomainRestoreCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><update>
    <domain:update xmlns:domain="${EppXml.DOMAIN_URI}">
        <domain:name>${EppXml.escape(model.domain().name())}</domain:name><domain:chg/>
    </domain:update>
</update><extension>
    <rgp:update xmlns:rgp="${model.namespaces().uri(EppXml.RGP_EXTENSION_URI)}">
        <rgp:restore op="${model.domain().restoreOperation().value()}">
            @if(model.domain().report() != null)
                <rgp:report>
                    <rgp:preData>${EppXml.escape(model.domain().report().preDeleteData())}</rgp:preData>
                    <rgp:postData>${EppXml.escape(model.domain().report().postRestoreData())}</rgp:postData>
                    <rgp:delTime>${model.domain().report().deletionTime().toString()}</rgp:delTime>
                    <rgp:resTime>${model.domain().report().restoreTime().toString()}</rgp:resTime>
                    <rgp:resReason>${EppXml.escape(model.domain().report().restoreReason())}</rgp:resReason>
                    <rgp:statement>${EppXml.escape(model.domain().report().firstStatement())}</rgp:statement>
                    <rgp:statement>${EppXml.escape(model.domain().report().secondStatement())}</rgp:statement>
                    @if(model.domain().report().other() != null)
                        <rgp:other>${EppXml.escape(model.domain().report().other())}</rgp:other>
                    @endif
                </rgp:report>
            @endif
        </rgp:restore>
    </rgp:update>
</extension><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
