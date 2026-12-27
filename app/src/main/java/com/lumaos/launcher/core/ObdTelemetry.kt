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
    ObdParameter(0x5E,"Engine fuel rate","L/h",2){a,b->(a*256+b)/20f}
)
/** ELM327 headers are disabled. Accept an exact positive service/PID boundary; ignore echo and NO DATA. */
fun obdPayload(raw:String,pid:Int,minBytes:Int):List<Int>? {
    val expect="41%02X".format(java.util.Locale.ROOT,pid)
    return raw.lineSequence().map{line->line.trim().uppercase(java.util.Locale.ROOT).replace(" ","").replace("\t","").removeSuffix(">")}
        .filter{it.startsWith(expect)&&it.length>=4+minBytes*2&&it.length%2==0&&it.all{c->c in '0'..'9'||c in 'A'..'F'}}
        .mapNotNull{line->(4 until line.length step 2).map{line.substring(it,it+2).toInt(16)}.takeIf{it.size>=minBytes}}
        .firstOrNull()
}
fun obdSupported(raw:String,base:Int):Set<Int>?{
    val data=obdPayload(raw,base,4)?:return null
    return (0 until 32).filter{data[it/8] and (0x80 shr (it%8)) !=0}.map{base+it+1}.toSet()
}
fun obdValue(raw:String,parameter:ObdParameter):Float?{
    val d=obdPayload(raw,parameter.pid,parameter.bytes)?:return null
    return parameter.decode(d[0],d.getOrElse(1){0}).takeIf{it.isFinite()}
}
data class ObdReading(val value:Float,val observedMs:Long)
fun freshObd(reading:ObdReading?,nowMs:Long,maxAgeMs:Long=12000L):Float?=reading?.takeIf{nowMs>=it.observedMs&&nowMs-it.observedMs<=maxAgeMs}?.value
