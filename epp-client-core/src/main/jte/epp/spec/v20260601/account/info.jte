@import kz.newt.eppclient.EppTemplateModels.AccountInfoCommand
@import kz.newt.eppclient.EppXml
@import kz.newt.eppclient.command.AccountField
@param AccountInfoCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><info>
    <account:info xmlns:account="${EppXml.escape(model.namespaceUri())}">
        @if(model.account().fields().contains(AccountField.BALANCE))
            <account:balance/>
        @endif
        @if(model.account().fields().contains(AccountField.CREDIT_LIMIT))
            <account:creditLimit/>
        @endif
        @if(model.account().fields().contains(AccountField.LOCKED_AMOUNT))
            <account:lockedAmount/>
        @endif
        @if(model.account().fields().contains(AccountField.LOCKED_DOMAINS))
            <account:lockedDomains/>
        @endif
    </account:info>
</info><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
