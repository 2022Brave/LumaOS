package com.lumaos.launcher.core

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class DestinationDeliveryPhase {
    IDLE, SENDING, AWAITING_RECEIPT, RECEIVED, REJECTED, SENT_WITHOUT_RECEIPT, NOT_CONFIRMED;
    val pending get()=this==SENDING||this==AWAITING_RECEIPT
}
internal data class DestinationDeliveryStatus(
    val id:String?=null,
    val phase:DestinationDeliveryPhase=DestinationDeliveryPhase.IDLE,
    val expectsReceipt:Boolean=false
)

private val destinationIdPattern=Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
internal fun validDestinationReceiptId(id:String)=id.length==36&&destinationIdPattern.matches(id)

/** One outstanding explicit send. State carries an opaque ID only, never destination text. */
internal class DestinationDeliveryTracker {
    private val current=MutableStateFlow(DestinationDeliveryStatus())
    val state=current.asStateFlow()

    @Synchronized fun begin(expectsReceipt:Boolean):String? {
        if(current.value.phase.pending)return null
        val id=UUID.randomUUID().toString()
        current.value=DestinationDeliveryStatus(id,DestinationDeliveryPhase.SENDING,expectsReceipt)
        return id
    }

    @Synchronized fun written(id:String) {
        val s=current.value
        if(s.id!=id||s.phase!=DestinationDeliveryPhase.SENDING)return
        current.value=s.copy(phase=if(s.expectsReceipt)DestinationDeliveryPhase.AWAITING_RECEIPT else DestinationDeliveryPhase.SENT_WITHOUT_RECEIPT)
    }

    @Synchronized fun receipt(id:String,accepted:Boolean) {
        val s=current.value
        if(s.id!=id||!s.expectsReceipt||!s.phase.pending)return
        current.value=s.copy(phase=if(accepted)DestinationDeliveryPhase.RECEIVED else DestinationDeliveryPhase.REJECTED)
    }

    @Synchronized fun uncertain(id:String) {
        val s=current.value
        if(s.id==id&&s.phase.pending)current.value=s.copy(phase=DestinationDeliveryPhase.NOT_CONFIRMED)
    }

    @Synchronized fun disconnect() {
        val s=current.value
        if(s.phase.pending)current.value=s.copy(phase=DestinationDeliveryPhase.NOT_CONFIRMED)
    }
}

/** Service lifetime, bounded by 64 opaque IDs. Replays report the original outcome
 * without reopening an already reviewed/dismissed destination or retaining its text. */
internal class DestinationReceiptCache {
    private val answers=LinkedHashMap<String,Boolean>()
    @Synchronized fun accept(id:String,offer:()->Boolean):Boolean {
        require(validDestinationReceiptId(id))
        answers[id]?.let{return it}
        val result=offer()
        if(answers.size>=64)answers.remove(answers.keys.first())
        answers[id]=result
        return result
    }
}
