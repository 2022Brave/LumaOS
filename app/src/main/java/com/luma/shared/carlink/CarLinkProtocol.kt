package com.luma.shared.carlink

import java.io.*
import kotlin.math.roundToLong

/** Versioned, bounded, read-only protocol. No arbitrary ECU commands or account data. */
object CarLinkProtocol {
    const val UUID = "e0201943-893b-4f91-9138-a326955d42a1"
    const val VERSION = 1
    const val MAX_FRAME = 32768
    const val MAX_PAYMENTS = 200
    const val MAX_READINGS = 96
    private const val MAGIC = 0x4C554D41
    sealed interface Message
    data class Hello(val code:String):Message
    data object Ready:Message
    data class Request(val fuel:FuelBatch?):Message
    data class Reply(val saved:Boolean,val obd:ObdSnapshot):Message

    fun write(out:DataOutputStream,message:Message){
        val buffer=ByteArrayOutputStream()
        DataOutputStream(buffer).use{d->
            d.writeInt(MAGIC);d.writeByte(VERSION)
            when(message){
                is Hello->{require(message.code.matches(Regex("[0-9]{6}")));d.writeByte(1);d.writeUTF(message.code)}
                Ready->d.writeByte(2)
                is Request->{d.writeByte(3);d.writeBoolean(message.fuel!=null);message.fuel?.let{writeFuel(d,it)}}
                is Reply->{d.writeByte(4);d.writeBoolean(message.saved);writeObd(d,message.obd)}
            }
        }
        val bytes=buffer.toByteArray();require(bytes.size in 6..MAX_FRAME)
        out.writeInt(bytes.size);out.write(bytes);out.flush()
    }
    fun read(input:DataInputStream):Message{
        val size=input.readInt();require(size in 6..MAX_FRAME)
        val bytes=ByteArray(size);input.readFully(bytes)
        return DataInputStream(ByteArrayInputStream(bytes)).use{d->
            require(d.readInt()==MAGIC&&d.readUnsignedByte()==VERSION)
            val m=when(d.readUnsignedByte()){
                1->Hello(d.readUTF().also{require(it.matches(Regex("[0-9]{6}")))})
                2->Ready
                3->Request(if(d.readBoolean())readFuel(d)else null)
                4->Reply(d.readBoolean(),readObd(d))
                else->error("Unknown car-link message")
            }
            require(d.available()==0);m
        }
    }
    fun writeFuel(d:DataOutputStream,b:FuelBatch){
        require(b.valid());d.writeInt(b.totalCount);d.writeInt(b.payments.size)
        b.payments.forEach{p->d.writeUTF(p.id);d.writeLong(p.atMs);d.writeLong(p.grossMinor);d.writeLong(p.netMinor)}
    }
    fun readFuel(d:DataInputStream):FuelBatch{
        val total=d.readInt();val n=d.readInt();require(n in 0..MAX_PAYMENTS&&total in n..1_000_000)
        return FuelBatch(total,List(n){FuelPayment(d.readUTF(),d.readLong(),d.readLong(),d.readLong())}).also{require(it.valid())}
    }
    private fun writeObd(d:DataOutputStream,s:ObdSnapshot){
        require(s.valid());d.writeBoolean(s.connected);d.writeBoolean(s.relayed)
        d.writeInt(s.supported.size);s.supported.forEach(d::writeByte)
        d.writeInt(s.readings.size);s.readings.forEach{r->d.writeByte(r.pid);d.writeFloat(r.value);d.writeInt(r.ageMs)}
    }
    private fun readObd(d:DataInputStream):ObdSnapshot{
        val connected=d.readBoolean();val relayed=d.readBoolean()
        val n=d.readInt();require(n in 0..MAX_READINGS);val supported=List(n){d.readUnsignedByte()}
        require(supported.distinct().size==n)
        val m=d.readInt();require(m in 0..MAX_READINGS)
        return ObdSnapshot(connected,relayed,supported.toSet(),List(m){CarReading(d.readUnsignedByte(),d.readFloat(),d.readInt())}).also{require(it.valid())}
    }
}

/** INR paise; confirmed purchases only, with linked refunds already deducted. */
data class FuelPayment(val id:String,val atMs:Long,val grossMinor:Long,val netMinor:Long){
    fun valid()=id.matches(Regex("[A-Za-z0-9_-]{1,80}"))&&atMs in 1..4102444800000L&&
        grossMinor in 1..100_000_000L&&netMinor in 0..grossMinor
}
data class FuelBatch(val totalCount:Int,val payments:List<FuelPayment>){
    fun valid()=totalCount in payments.size..1_000_000&&payments.size<=CarLinkProtocol.MAX_PAYMENTS&&
        payments.all{it.valid()}&&payments.distinctBy{it.id}.size==payments.size
    val truncated get()=totalCount>payments.size
}
data class CarReading(val pid:Int,val value:Float,val ageMs:Int){
    fun valid()=pid in 1..255&&value.isFinite()&&value in -100000f..1_000_000f&&ageMs in 0..30000&&
        when(pid){0x0D->value in 0f..255f;0x5E->value in 0f..3276.75f;0x0C->value in 0f..16383.75f;0x2F->value in 0f..100f;else->true}
}
data class ObdSnapshot(val connected:Boolean,val relayed:Boolean,val supported:Set<Int>,val readings:List<CarReading>){
    fun valid()=supported.size<=CarLinkProtocol.MAX_READINGS&&supported.all{it in 1..255}&&
        readings.size<=CarLinkProtocol.MAX_READINGS&&readings.distinctBy{it.pid}.size==readings.size&&
        readings.all{it.pid in supported&&it.valid()}&&(connected||readings.isEmpty())
    fun value(pid:Int,extraAgeMs:Long=0,maxAgeMs:Long=8000):Float?{
        if(!connected||extraAgeMs !in 0..30000)return null
        return readings.firstOrNull{it.pid==pid&&it.valid()&&it.ageMs+extraAgeMs<=maxAgeMs}?.value
    }
}
data class TripTotals(val durationMs:Long=0,val speedCoverageMs:Long=0,val fuelCoverageMs:Long=0,
    val commonCoverageMs:Long=0,val distanceKm:Double=0.0,val fuelLitres:Double=0.0,
    val commonKm:Double=0.0,val commonLitres:Double=0.0){
    fun economy():Double?=if(commonCoverageMs>=1000&&commonLitres>0.0001)commonKm/commonLitres else null
    fun costMinor(priceMinor:Long?):Long?=if(priceMinor!=null&&priceMinor in 1..100000&&fuelCoverageMs>0)
        (fuelLitres*priceMinor).roundToLong() else null
}
/** Integrate only adjacent fresh observations; no extrapolation across missing data or disconnection.
 * Coverage exposes partial measurements. Fuel cost is an estimate, never a new ledger transaction. */
class CarTripAccumulator(private val startedAt:Long){
    private data class Sample(val at:Long,val speed:Float?,val rate:Float?)
    private var previous:Sample?=null
    private var previousSource:Boolean?=null
    private var totals=TripTotals()
    fun observe(s:ObdSnapshot,at:Long,roundTripMs:Long){
        if(at<startedAt||previous?.let{at<=it.at}==true)return
        if(!s.connected||!s.valid()){breakContinuity();return}
        if(previousSource!=null&&previousSource!=s.relayed)breakContinuity()
        previousSource=s.relayed
        val extra=roundTripMs.takeIf{it in 0..3000}?:30001
        val current=Sample(at,s.value(0x0D,extra,5000),s.value(0x5E,extra,5000))
        val p=previous;previous=current
        if(p==null)return
        val dt=at-p.at;if(dt !in 1..3500)return
        val km=if(p.speed!=null&&current.speed!=null)(p.speed.toDouble()+current.speed)*dt/7200000.0 else null
        val litres=if(p.rate!=null&&current.rate!=null)(p.rate.toDouble()+current.rate)*dt/7200000.0 else null
        totals=totals.copy(
            speedCoverageMs=totals.speedCoverageMs+if(km!=null)dt else 0,
            fuelCoverageMs=totals.fuelCoverageMs+if(litres!=null)dt else 0,
            commonCoverageMs=totals.commonCoverageMs+if(km!=null&&litres!=null)dt else 0,
            distanceKm=totals.distanceKm+(km?:0.0),fuelLitres=totals.fuelLitres+(litres?:0.0),
            commonKm=totals.commonKm+if(km!=null&&litres!=null)km else 0.0,
            commonLitres=totals.commonLitres+if(km!=null&&litres!=null)litres else 0.0)
    }
    fun breakContinuity(){previous=null;previousSource=null}
    fun snapshot(now:Long)=totals.copy(durationMs=(now-startedAt).coerceAtLeast(0))
}
