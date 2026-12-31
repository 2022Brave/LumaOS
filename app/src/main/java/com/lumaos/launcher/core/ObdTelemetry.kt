package com.lumaos.launcher.core

/** Read-only SAE J1979 mode 01 decoding. Unadvertised and malformed responses are not values. */
data class ObdParameter(val pid:Int,val name:String,val unit:String,val bytes:Int,val decode:(Int,Int)->Float)
val obdParameters=listOf(
    ObdParameter(0x0C,"Engine speed","rpm",2){a,b->(a*256+b)/4f},
    ObdParameter(0x0D,"Vehicle speed","km/h",1){a,_->a.toFloat()},
    ObdParameter(0x05,"Coolant temperature","°C",1){a,_->a-40f},
    ObdParameter(0x04,"Engine load","%",1){a,_->a*100f/255f},
    ObdParameter(0x11,"Throttle position","%",1){a,_->a*100f/255f},
    ObdParameter(0x0F,"Intake air temperature","°C",1){a,_->a-40f},
    ObdParameter(0x0B,"Manifold pressure","kPa",1){a,_->a.toFloat()},
    ObdParameter(0x33,"Barometric pressure","kPa",1){a,_->a.toFloat()},
    ObdParameter(0x42,"Control module voltage","V",2){a,b->(a*256+b)/1000f},
    ObdParameter(0x2F,"Fuel level","%",1){a,_->a*100f/255f},
    ObdParameter(0x10,"Mass air flow","g/s",2){a,b->(a*256+b)/100f},
    ObdParameter(0x06,"Short-term fuel trim 1","%",1){a,_->(a-128)*100f/128f},
    ObdParameter(0x07,"Long-term fuel trim 1","%",1){a,_->(a-128)*100f/128f},
    ObdParameter(0x0E,"Ignition advance","°",1){a,_->a/2f-64f},
    ObdParameter(0x46,"Ambient air temperature","°C",1){a,_->a-40f},
    ObdParameter(0x5C,"Engine oil temperature","°C",1){a,_->a-40f},
    ObdParameter(0x5E,"Engine fuel rate","L/h",2){a,b->(a*256+b)/20f},
    ObdParameter(0x0A,"Fuel pressure","kPa",1){a,_->a*3f},
    ObdParameter(0x1F,"Engine runtime","s",2){a,b->(a*256+b).toFloat()},
    ObdParameter(0x21,"Distance with MIL on","km",2){a,b->(a*256+b).toFloat()},
    ObdParameter(0x23,"Fuel rail pressure","kPa",2){a,b->(a*256+b)*10f},
    ObdParameter(0x31,"Distance since codes cleared","km",2){a,b->(a*256+b).toFloat()},
    ObdParameter(0x3C,"Catalyst temperature B1S1","°C",2){a,b->(a*256+b)/10f-40f},
    ObdParameter(0x45,"Relative throttle","%",1){a,_->a*100f/255f},
    ObdParameter(0x49,"Accelerator pedal D","%",1){a,_->a*100f/255f},
    ObdParameter(0x4A,"Accelerator pedal E","%",1){a,_->a*100f/255f},
    ObdParameter(0x52,"Ethanol fuel percentage","%",1){a,_->a*100f/255f},
    ObdParameter(0x5B,"Hybrid battery remaining life","%",1){a,_->a*100f/255f},
    ObdParameter(0x08,"Short-term fuel trim 2","%",1){a,_->(a-128)*100f/128f},
    ObdParameter(0x09,"Long-term fuel trim 2","%",1){a,_->(a-128)*100f/128f},
    ObdParameter(0x2C,"Commanded EGR","%",1){a,_->a*100f/255f},
    ObdParameter(0x2D,"EGR error","%",1){a,_->(a-128)*100f/128f},
    ObdParameter(0x2E,"Commanded evaporative purge","%",1){a,_->a*100f/255f},
    ObdParameter(0x30,"Warm-ups since codes cleared","count",1){a,_->a.toFloat()},
    ObdParameter(0x43,"Absolute load","%",2){a,b->(a*256+b)*100f/255f},
    ObdParameter(0x44,"Commanded equivalence ratio","ratio",2){a,b->(a*256+b)/32768f},
    ObdParameter(0x4C,"Commanded throttle actuator","%",1){a,_->a*100f/255f},
    ObdParameter(0x4D,"Time with MIL on","min",2){a,b->(a*256+b).toFloat()},
    ObdParameter(0x4E,"Time since codes cleared","min",2){a,b->(a*256+b).toFloat()},
    ObdParameter(0x59,"Absolute fuel rail pressure","kPa",2){a,b->(a*256+b)*10f},
    ObdParameter(0x5A,"Relative accelerator pedal","%",1){a,_->a*100f/255f},
    ObdParameter(0x61,"Driver demand torque","%",1){a,_->a-125f},
    ObdParameter(0x62,"Actual engine torque","%",1){a,_->a-125f},
    ObdParameter(0x63,"Reference engine torque","Nm",2){a,b->(a*256+b).toFloat()}
)
/** ELM327 headers are disabled. Accept an exact positive service/PID boundary; ignore echo and NO DATA. */
private fun obdPayloads(raw:String,pid:Int,minBytes:Int):List<List<Int>> {
    if(raw.length>32768||pid !in 0..255||minBytes !in 1..8)return emptyList()
    val expect="41%02X".format(java.util.Locale.ROOT,pid)
    return raw.lineSequence().map{line->line.trim().uppercase(java.util.Locale.ROOT).replace(" ","").replace("\t","").removeSuffix(">")}
        .filter{it.startsWith(expect)&&it.length>=4+minBytes*2&&it.length%2==0&&it.all{c->c in '0'..'9'||c in 'A'..'F'}}
        .map{line->(4 until 4+minBytes*2 step 2).map{line.substring(it,it+2).toInt(16)}}
        .distinct().toList()
}
// With headers disabled the responding ECUs cannot be reliably distinguished.
// Accept a reading only if all valid payloads agree; never pick an arbitrary ECU.
fun obdPayload(raw:String,pid:Int,minBytes:Int):List<Int>?=obdPayloads(raw,pid,minBytes).singleOrNull()
fun obdSupported(raw:String,base:Int):Set<Int>?{
    if(base !in 0..224||base%32!=0)return null
    val masks=obdPayloads(raw,base,4)
    if(masks.isEmpty())return null
    return buildSet{for(data in masks)for(bit in 0 until 32){
        val pid=base+bit+1
        if(pid<=255&&data[bit/8] and (0x80 shr (bit%8)) !=0)add(pid)
    }}
}
fun obdValue(raw:String,parameter:ObdParameter):Float?{
    val d=obdPayload(raw,parameter.pid,parameter.bytes)?:return null
    return parameter.decode(d[0],d.getOrElse(1){0}).takeIf{it.isFinite()}
}
data class ObdReading(val value:Float,val observedMs:Long)
fun freshObd(reading:ObdReading?,nowMs:Long,maxAgeMs:Long=12000L):Float?=
    reading?.takeIf{it.value.isFinite()&&it.observedMs in 0L..nowMs&&nowMs-it.observedMs<=maxAgeMs}?.value

/** ELM adapter setup and SAE Mode 01 only: reject ECU writes, clears, resets and arbitrary user commands. */
fun readOnlyElmCommand(command:String)=command in setOf("ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0")||Regex("^01[0-9A-F]{2}$").matches(command)
fun looksLikeElmAdapter(name:String)=listOf("obd","elm327","veepeak","vlinker","v-link","viecar","vgate","carista").any{name.contains(it,true)}
val fastObdPids=setOf(0x0C,0x0D,0x5E)
fun obdMaxAge(pid:Int)=if(pid in fastObdPids)8000L else 30000L

enum class ObdReadingStatus { LIVE, STALE, UNAVAILABLE, NOT_SUPPORTED, DISCONNECTED }
fun obdReadingStatus(pid:Int,supported:Set<Int>,reading:ObdReading?,nowMs:Long,connected:Boolean):ObdReadingStatus=when{
    !connected->ObdReadingStatus.DISCONNECTED
    pid !in supported->ObdReadingStatus.NOT_SUPPORTED
    reading==null||!reading.value.isFinite()||reading.observedMs !in 0L..nowMs->ObdReadingStatus.UNAVAILABLE
    freshObd(reading,nowMs,obdMaxAge(pid))!=null->ObdReadingStatus.LIVE
    else->ObdReadingStatus.STALE
}
data class ObdHealth(val advertised:Int,val live:Int,val stale:Int,val unavailable:Int,val newestLiveAgeMs:Long?)
fun obdHealth(supported:Set<Int>,readings:Map<Int,ObdReading>,nowMs:Long,connected:Boolean):ObdHealth{
    val known=obdParameters.filter{it.pid in supported}
    if(!connected)return ObdHealth(known.size,0,0,known.size,null)
    var live=0;var stale=0;var unavailable=0;var newest:Long?=null
    for(p in known){
        val r=readings[p.pid]
        when(obdReadingStatus(p.pid,supported,r,nowMs,true)){
            ObdReadingStatus.LIVE->{live++;val age=nowMs-r!!.observedMs;newest=minOf(newest?:age,age)}
            ObdReadingStatus.STALE->stale++
            else->unavailable++
        }
    }
    return ObdHealth(known.size,live,stale,unavailable,newest)
}

/** Relay age is relative to the sender's monotonic time; never compare clocks across devices. */
fun relayObdReading(pid:Int,value:Float,age:Long,now:Long):ObdReading?{
    val p=obdParameters.firstOrNull{it.pid==pid}?:return null
    val a=p.decode(0,0);val b=p.decode(255,255)
    if(!value.isFinite()||value !in minOf(a,b)..maxOf(a,b)||age !in 0..obdMaxAge(pid)||now<age)return null
    return ObdReading(value,now-age)
}
