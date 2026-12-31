package com.lumaos.launcher.core
import kotlin.math.*

data class RouteStep(val pointIndex:Int,val instruction:String,val seconds:Double,val mappedLimitKmh:Int?=null,val roadName:String?=null,val roadRef:String?=null,val manoeuvre:ManoeuvreGlyph?=null)
data class DrivingRoute(val destination:Destination,val points:List<Coordinates>,val steps:List<RouteStep>,val distanceM:Double,val durationS:Double,val source:String){
    init{
        require(points.size in 2..300000 && steps.isNotEmpty())
        require(distanceM.isFinite() && distanceM>0 && durationS.isFinite() && durationS>=0)
        require(steps.first().pointIndex==0 && steps.all{it.pointIndex in points.indices && it.seconds.isFinite() && it.seconds>=0})
        require(steps.zipWithNext().all{(a,b)->a.pointIndex<=b.pointIndex})
    }
    val cumulative:List<Double> = buildList {var d=0.0;add(d);for(i in 1 until points.size){d+=distance(points[i-1],points[i]);add(d)}}
    val lengthM=cumulative.last()
    init{require(lengthM.isFinite()&&lengthM>0.1)}
}
fun distance(a:Coordinates,b:Coordinates):Double{
    val dLat=Math.toRadians(b.lat-a.lat);val dLon=Math.toRadians(b.lon-a.lon)
    val h=sin(dLat/2).pow(2)+cos(Math.toRadians(a.lat))*cos(Math.toRadians(b.lat))*sin(dLon/2).pow(2)
    return 12742000.0*asin(sqrt(h.coerceIn(0.0,1.0)))
}
fun decodePolyline6(encoded:String):List<Coordinates>{
    var index=0;var lat=0L;var lon=0L
    fun next():Long{
        var value=0L;var shift=0
        while(true){
            require(index<encoded.length && shift<=35)
            val v=encoded[index++].code-63;require(v in 0..63)
            value=value or ((v and 31).toLong() shl shift)
            if(v<32)return if((value and 1L)!=0L) (value shr 1).inv() else value shr 1
            shift+=5
        }
    }
    return buildList{while(index<encoded.length){require(size<300000);lat+=next();lon+=next();add(Coordinates(lat/1e6,lon/1e6))}}
}
data class Progress(val alongM:Double=0.0,val nextInstruction:String="",val turnDistanceM:Double?=null,
                    val remainingM:Double?=null,val remainingS:Double?=null,val offRoute:Boolean=false,val arrived:Boolean=false,val gpsLost:Boolean=true,val stepIndex:Int?=null,val mappedLimitKmh:Int?=null,val roadName:String?=null,val roadRef:String?=null,val matchAmbiguous:Boolean=false,val nextManoeuvre:ManoeuvreGlyph?=null)
private data class Match(val along:Double,val cross:Double,val ambiguous:Boolean=false,val headingError:Double?=null)
class RouteTracker(private val route:DrivingRoute,initialForwardM:Double=70.0){
    // A route preview may have been calculated from an earlier position. Bound first acquisition;
    // never allow an unrestricted search of the entire route or jump to a distant loop.
    private val initialWindow=initialForwardM.takeIf{it.isFinite()}?.coerceIn(70.0,220.0)?:70.0
    private var along=0.0
    private var lastTime:Long?=null
    private var lastObservedStopped=false
    private var lastMatchedTime:Long?=null
    private data class TurnLeap(val step:Int,val along:Double?,val time:Long)
    private var turnLeap:TurnLeap?=null
    private var recoveryCandidate:Match?=null
    private var recoveryCandidateTime:Long?=null
    private var offSince:Long?=null
    private var offCount=0
    private var lastDepartureEvidenceAt:Long?=null
    private fun resetDepartureEvidence(){offSince=null;offCount=0;lastDepartureEvidenceAt=null}
    private var arrivalSince:Long?=null
    private var arrivalCount=0
    private var done=false
    private var progress=Progress()
    private val stepStarts=route.steps.map{route.cumulative[it.pointIndex]}
    private val suffixSeconds=DoubleArray(route.steps.size+1).also{a->for(i in route.steps.lastIndex downTo 0){val end=stepStarts.getOrNull(i+1)?:route.lengthM;a[i]=a[i+1]+if(end>stepStarts[i])route.steps[i].seconds else 0.0}}
    private fun upperBound(value:Double):Int{var lo=0;var hi=stepStarts.size;while(lo<hi){val mid=(lo+hi)/2;if(stepStarts[mid]<=value)lo=mid+1 else hi=mid};return lo}
    // GPS precision is not road identity: a near parallel road can look close to
    // the route. Require a tighter match for accurate fixes and hold guidance
    // in the uncertain band before accumulating clear departure evidence.
    // Very precise fixes can reveal lateral separation from a neighboring road.
    // Use a confidence band rather than identifying a specific parallel road.
    private fun matchTolerance(fix:Fix):Double=if(fix.accuracyM<=5f)10.0+4.0*(fix.accuracyM-3f).coerceAtLeast(0f) else (fix.accuracyM*1.5).coerceIn(18.0,42.0)
    private fun departureTolerance(fix:Fix):Double=max(18.0,matchTolerance(fix)+max(5.0,fix.accuracyM*.5))
    private fun nearest(fix:Fix, maxForward:Double):Match?{
        var best:Match?=null
        var score=Double.MAX_VALUE
        // The search is bounded by route distance, not by all nearby map roads.
        // Keep competing projections to detect loops and overlapping route branches.
        val candidates=mutableListOf<Pair<Match,Double>>()
        val lo=(along-35).coerceAtLeast(0.0);val hi=along+maxForward
        val heading=vehicleMarkerHeading(fix)
        val scale=111195.0*cos(Math.toRadians(fix.point.lat))
        val begin=route.cumulative.binarySearch(lo).let{if(it>=0)it else -it-2}.coerceIn(0,route.points.lastIndex-1)
        for(i in begin until route.points.lastIndex){
            if(route.cumulative[i]>hi)break
            if(route.cumulative[i+1]<lo)continue
            val a=route.points[i];val b=route.points[i+1]
            val ax=wrappedLongitudeDelta(fix.point.lon,a.lon)*scale;val ay=(a.lat-fix.point.lat)*111195.0
            val dx=wrappedLongitudeDelta(a.lon,b.lon)*scale;val dy=(b.lat-a.lat)*111195.0
            val len=route.cumulative[i+1]-route.cumulative[i]
            if(len<0.01)continue
            val low=((lo-route.cumulative[i])/len).coerceIn(0.0,1.0)
            val high=((hi-route.cumulative[i])/len).coerceIn(0.0,1.0)
            val t=(-(ax*dx+ay*dy)/(dx*dx+dy*dy).coerceAtLeast(1e-9)).coerceIn(low,high)
            val error=heading?.let{angularDifference(it,Math.toDegrees(atan2(dx,dy)))}
            val m=Match(route.cumulative[i]+len*t,hypot(ax+dx*t,ay+dy*t),headingError=error)
            // Strong contrary heading is rejected while moving, even directly on the route.
            if(error!=null && error>125)continue
            val cost=m.cross+abs(m.along-along)*0.025+(error?:0.0)/180.0*28
            if(m.cross<=matchTolerance(fix))candidates.add(m to cost)
            if(cost<score){score=cost;best=m}
        }
        val selected=best?:return null
        // Precise fixes can reveal competing branches at short, tightly spaced junctions.
        // Keep a wider separation threshold when GPS accuracy is weak to avoid mistaking
        // adjacent points along one continuous segment for distinct branches.
        val branchSeparation=max(35.0,fix.accuracyM.toDouble()*2.0).coerceAtMost(65.0)
        val ambiguous=candidates.any{(other,cost)->
            abs(other.along-selected.along)>=branchSeparation&&
                other.cross<=selected.cross+max(4.0,fix.accuracyM*.4)&&cost<=score+6.0
        }
        return selected.copy(ambiguous=ambiguous)
    }
    // Keep the last position for rejoining, but never carry a turn into an unconfirmed fix.
    private fun unmatched(gpsLost:Boolean,offRoute:Boolean,ambiguous:Boolean,preserveTurnLeap:Boolean=false):Progress{
        if(!preserveTurnLeap)turnLeap=null
        return Progress(alongM=progress.alongM,gpsLost=gpsLost,offRoute=offRoute,matchAmbiguous=ambiguous)
    }

    fun update(fix:Fix?,now:Long):Progress{
        if(done)return progress
        if(fix==null||!fix.usable(now)){
            resetDepartureEvidence();arrivalSince=null;arrivalCount=0
            lastObservedStopped=false
            recoveryCandidate=null;recoveryCandidateTime=null
            progress=unmatched(gpsLost=true,offRoute=false,ambiguous=false)
            return progress
        }
        val t=fix.receivedAtMs;val prev=lastTime
        if(prev!=null&&t<=prev)return progress
        val dt=if(prev==null)1.0 else ((t-prev)/1000.0).coerceIn(0.1,10.0)
        if(prev!=null&&t-prev>10000){resetDepartureEvidence();arrivalSince=null;arrivalCount=0;turnLeap=null}
        val stopped=fix.speedKmh?.let{it.isFinite()&&it in 0f..0.5f}==true
        val continuouslyStopped=stopped&&lastObservedStopped&&prev!=null&&t-prev<=10000L
        lastObservedStopped=stopped
        lastTime=t
        val speed=fix.speedKmh?.takeIf{it.isFinite()&&it>=0f}?.div(3.6)?:0.0
        val sinceMatch=lastMatchedTime?.let{((t-it)/1000.0).coerceIn(dt,60.0)}?:dt
        // Expand after a genuine gap, using time since the last accepted projection, not
        // the time since a rejected fix. Bound expansion and keep heading/cross-track tests.
        val normal=max(70.0,dt*max(18.0,speed+12)+fix.accuracyM*2)
        val recovery=if(lastMatchedTime!=null&&sinceMatch>10.0)min(500.0,sinceMatch*max(8.0,speed+4)+fix.accuracyM*2)else normal
        val forward=if(lastMatchedTime==null)max(normal,initialWindow) else max(normal,recovery)
        var match=nearest(fix,forward)
        val acceptable=matchTolerance(fix)
        // After a genuine prolonged outage, a moving car may be beyond the usual
        // recovery window. Require precise position AND reliable course, and confirm
        // a consistent nearby projection on a second distinct measurement before jumping.
        if((match==null||match.cross>acceptable)&&lastMatchedTime!=null&&sinceMatch>=15.0&&fix.accuracyM<=15f&&reliableHeading(fix)!=null){
            val elapsed=((t-lastMatchedTime!!)/1000.0).coerceIn(15.0,90.0)
            val extended=min(1400.0,elapsed*max(12.0,speed+8.0)+fix.accuracyM*2)
            val candidate=if(extended>forward)nearest(fix,extended)?.takeIf{!it.ambiguous&&it.cross<=max(12.0,fix.accuracyM.toDouble())&&it.along>along+forward} else null
            if(candidate!=null){
                val old=recoveryCandidate
                val gap=recoveryCandidateTime?.let{(t-it)/1000.0}
                if(old!=null&&gap!=null&&gap in 0.5..6.0&&candidate.along>=old.along-8.0&&candidate.along-old.along<=gap*max(18.0,speed+10)+25.0){
                    match=candidate
                }else{
                    recoveryCandidate=candidate;recoveryCandidateTime=t
                    resetDepartureEvidence();arrivalSince=null;arrivalCount=0
                    progress=unmatched(gpsLost=false,offRoute=false,ambiguous=false)
                    return progress
                }
            }
        }
        recoveryCandidate=null;recoveryCandidateTime=null
        if(match?.ambiguous==true&&match.cross<=acceptable){
            // A second nearby projection on a different part of this route is not
            // proof of departure. Hold the last confirmed progress; suppress voice,
            // road identity and ETA until a later measurement resolves the ambiguity.
            resetDepartureEvidence();arrivalSince=null;arrivalCount=0
            progress=unmatched(gpsLost=false,offRoute=false,ambiguous=true)
            return progress
        }
        // A moving fix clearly behind confirmed route progress is separate
        // evidence of reversal, even when it is still on the same road.
        val backwards=match!=null&&match.cross<=acceptable&&along-match.along>max(15.0,fix.accuracyM*2.0)&&
            fix.speedKmh?.let{it.isFinite()&&it>=5f}==true
        if(match!=null&&!backwards&&match.cross>acceptable&&match.cross<=departureTolerance(fix)){
            // Preserve recent clear-departure evidence through one short borderline
            // measurement. This is hysteresis only: the uncertain fix cannot add
            // evidence or independently assert off-route.
            val withinGrace=lastDepartureEvidenceAt?.let{t-it in 0L..4000L}==true
            if(!withinGrace)resetDepartureEvidence()
            arrivalSince=null;arrivalCount=0
            progress=unmatched(gpsLost=false,offRoute=false,ambiguous=true)
            return progress
        }
        if(match==null||match.cross>acceptable||backwards){
            arrivalSince=null;arrivalCount=0
            // Low-quality fixes may pause guidance but cannot independently trigger rerouting.
            if(fix.accuracyM>35f)resetDepartureEvidence()
            else {if(offSince==null){offSince=t;offCount=0};offCount++;lastDepartureEvidenceAt=t}
            progress=unmatched(gpsLost=false,offRoute=offCount>=3&&offSince?.let{t-it>=8000}==true,ambiguous=false)
            return progress
        }
        resetDepartureEvidence()
        // At a mapped turn, a nearby projection onto the outgoing leg is not
        // proof that the driver made the turn. Strong measured contrary course
        // holds guidance until the next observation establishes the outgoing leg.
        val pending=maxOf(upperBound(0.0),upperBound(along-5.0))
        val boundary=stepStarts.getOrNull(pending)
        val glyph=route.steps.getOrNull(pending)?.manoeuvre
        val isTurn=glyph!=null&&glyph !in setOf(ManoeuvreGlyph.UNKNOWN,ManoeuvreGlyph.STRAIGHT,ManoeuvreGlyph.ARRIVAL)
        val crossesTurn=lastMatchedTime!=null&&isTurn&&boundary!=null&&match.along>boundary+5.0&&along<=boundary+5.0
        if(crossesTurn&&(match.headingError?:0.0)>65.0){
            arrivalSince=null;arrivalCount=0
            progress=unmatched(gpsLost=false,offRoute=false,ambiguous=true)
            return progress
        }
        // A single physically implausible forward projection at a mapped turn
        // is not proof of taking the correct ramp. Hold until a distinct nearby
        // measurement corroborates the outgoing leg; never count duplicate fixes.
        val leapLimit=max(35.0,sinceMatch*max(12.0,speed+8.0)+fix.accuracyM*2.0)
        val candidate=turnLeap
        if(crossesTurn&&((sinceMatch<=6.0&&match.along-along>leapLimit)||candidate?.step==pending)){
            val gap=candidate?.let{(t-it.time)/1000.0}
            val candidateAlong=candidate?.along
            val confirmed=candidate?.step==pending&&candidateAlong!=null&&gap!=null&&gap in 0.5..6.0&&
                fix.accuracyM<=25f&&match.along>=candidateAlong-8.0&&
                match.along-candidateAlong<=gap*max(18.0,speed+10.0)+25.0
            if(!confirmed){
                // A weak fix cannot seed a candidate that a later single fix confirms.
                turnLeap=TurnLeap(pending,match.along.takeIf{fix.accuracyM<=25f},t)
                arrivalSince=null;arrivalCount=0
                progress=unmatched(gpsLost=false,offRoute=false,ambiguous=true,preserveTurnLeap=true)
                return progress
            }
        }
        turnLeap=null
        val stationary=fix.speedKmh?.let{it.isFinite()&&it in 0f..3f}==true
        val driftTolerance=(fix.accuracyM*2.0).coerceIn(8.0,22.0)
        // A pair of measured near-zero-speed samples cannot establish a sudden move
        // along the route. Do not promote a large GPS jump into a turn/arrival; a
        // subsequent moving measurement or genuine measurement gap can reacquire.
        if(lastMatchedTime!=null&&continuouslyStopped&&match.along-along>driftTolerance){
            arrivalSince=null;arrivalCount=0
            progress=unmatched(gpsLost=false,offRoute=false,ambiguous=true)
            return progress
        }
        val holdStationary=lastMatchedTime!=null&&stationary&&match.along-along in 0.0..driftTolerance
        lastMatchedTime=t
        if(!holdStationary)along=max(along,match.along).coerceAtMost(route.lengthM)
        val remaining=(route.lengthM-along).coerceAtLeast(0.0)
        // Do not confirm arrival using weak GPS accuracy, monotonic historical
        // progress alone, or a nearby parallel road outside the narrow end corridor.
        // A close road within GPS uncertainty is still not distinguishable.
        val arrivalNear=remaining<=35 && route.lengthM-match.along<=35 &&
            fix.accuracyM<=20f && match.cross<=12.0 &&
            distance(fix.point,route.destination.point)<=30.0 &&
            fix.speedKmh?.let{it.isFinite()&&it in 0f..12f}==true
        if(arrivalNear){if(arrivalSince==null){arrivalSince=t;arrivalCount=0};arrivalCount++}else{arrivalSince=null;arrivalCount=0}
        done=arrivalCount>=3&&arrivalSince!=null&&t-arrivalSince!!>=3000
        // Retain the current turn until the matched position is beyond it, rather than
        // advancing while still approaching. Never re-announce the departure step.
        val nextIndex=maxOf(upperBound(0.0),upperBound(along-5.0)).takeIf{it<route.steps.size}
        val next=nextIndex?.let{route.steps[it]}
        val active=(upperBound(along)-1).coerceAtLeast(0)
        val start=stepStarts[active]
        val end=stepStarts.getOrNull(active+1)?:route.lengthM
        val partial=if(end>start)route.steps[active].seconds*((end-max(along,start))/(end-start)).coerceIn(0.0,1.0)else 0.0
        val remainingSeconds=partial+suffixSeconds[active+1]
        // Use accepted projection, not monotonic ETA progress; suppress near junctions.
        val matchedStep=(upperBound(match.along)-1).coerceAtLeast(0)
        val matchedStart=stepStarts[matchedStep]
        val matchedEnd=stepStarts.getOrNull(matchedStep+1)?:route.lengthM
        val clearance=max(12.0,fix.accuracyM.toDouble()*1.5)
        val awayFromJunction=match.along-matchedStart>=clearance&&matchedEnd-match.along>=clearance
        val mappedLimit=route.steps[matchedStep].mappedLimitKmh?.takeIf{it in 5..200&&!done&&fix.accuracyM<=15f&&match.cross<=12.0&&awayFromJunction}
        val road=route.steps[matchedStep].takeIf{!done&&fix.accuracyM<=25f&&match.cross<=max(12.0,fix.accuracyM.toDouble())&&awayFromJunction}
        progress=Progress(along,if(done)"Arrived" else next?.instruction?:"Continue to destination",
            if(done)0.0 else next?.let{(route.cumulative[it.pointIndex]-along).coerceAtLeast(0.0)}?:remaining,
            if(done)0.0 else remaining/route.lengthM.coerceAtLeast(1.0)*route.distanceM,
            if(done)0.0 else remainingSeconds,arrived=done,gpsLost=false,stepIndex=nextIndex,mappedLimitKmh=mappedLimit,roadName=road?.roadName,roadRef=road?.roadRef,nextManoeuvre=if(done)ManoeuvreGlyph.ARRIVAL else next?.manoeuvre)
        return progress
    }
}

internal fun wrappedLongitudeDelta(from:Double,to:Double):Double=((to-from+540)%360)-180
fun angularDifference(a:Double,b:Double):Double=abs(((a-b)%360+540)%360-180)
