@import kz.newt.eppclient.EppTemplateModels.PollAckCommand
@import kz.newt.eppclient.EppXml
@param PollAckCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><poll op="ack" msgID="${EppXml.escape(model.poll().messageId())}"/><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
