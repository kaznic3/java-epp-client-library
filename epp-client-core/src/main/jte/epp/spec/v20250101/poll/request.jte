@import kz.newt.eppclient.EppTemplateModels.PollCommand
@import kz.newt.eppclient.EppXml
@param PollCommand model
<?xml version="1.0" encoding="UTF-8"?>
<epp xmlns="urn:ietf:params:xml:ns:epp-1.0"><command><poll op="req"/><clTRID>${EppXml.escape(model.transactionId())}</clTRID></command></epp>
