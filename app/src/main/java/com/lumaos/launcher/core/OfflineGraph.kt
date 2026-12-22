package com.lumaos.launcher.core

import java.util.PriorityQueue
import kotlin.math.*

/** Experimental directed graph. Producers must prevalidate access, geometry and road restrictions.
 * A transition allow-list is mandatory: unspecified turns are forbidden. No straight-line shortcuts. */
data class RoadEdge(val from:Int,val to:Int,val seconds:Double,val name:String,val toll:Boolean,val highway:Boolean,val mappedLimitKmh:Int?=null)
class OfflineGraph(val nodes:List<Coordinates>,val edges:List<RoadEdge>,val turns:Map<Int,Set<Int>>){
    init{
        require(nodes.size in 2..50000&&edges.size in 1..120000)
        require(edges.all{it.from in nodes.indices&&it.to in nodes.indices&&it.from!=it.to&&it.seconds.isFinite()&&it.seconds>0&&distance(nodes[it.from],nodes[it.to]) in 0.1..5000.0})
        require(turns.all{(a,next)->a in edges.indices&&next.all{b->b in edges.indices&&edges[a].to==edges[b].from}})
    }
    private val outgoing=edges.indices.groupBy{edges[it].from}
    private fun nearest(p:Coordinates):Int?=nodes.indices.minByOrNull{distance(p,nodes[it])}?.takeIf{distance(p,nodes[it])<=35.0}
    fun route(from:Coordinates,to:Destination,options:RouteOptions):DrivingRoute?{
        val start=nearest(from)?:return null;val end=nearest(to.point)?:return null
        if(start==end)return null
        fun allowed(i:Int)=(!options.avoidTolls||!edges[i].toll)&&(!options.avoidHighways||!edges[i].highway)
        data class Queue(val edge:Int,val cost:Double)
        val queue=PriorityQueue<Queue>(compareBy{it.cost})
        val best=DoubleArray(edges.size){Double.POSITIVE_INFINITY}
        val prev=IntArray(edges.size){-1}
        outgoing[start].orEmpty().filter(::allowed).forEach{i->best[i]=edges[i].seconds;queue.add(Queue(i,best[i]))}
        var finish=-1
        while(queue.isNotEmpty()){
            val q=queue.poll()?:break
            if(q.cost!=best[q.edge])continue
            if(edges[q.edge].to==end){finish=q.edge;break}
            for(n in turns[q.edge].orEmpty()){
                if(!allowed(n))continue
                val cost=q.cost+edges[n].seconds
                if(cost<best[n]){best[n]=cost;prev[n]=q.edge;queue.add(Queue(n,cost))}
            }
        }
        if(finish<0)return null
        val chain=mutableListOf<Int>();var i=finish
        while(i>=0){chain.add(i);i=prev[i]}
        chain.reverse()
        val points=buildList{add(nodes[start]);chain.forEach{add(nodes[edges[it].to])}}
        val steps=chain.mapIndexed{index,id->RouteStep(index,"Follow mapped road"+edges[id].name.takeIf{it.isNotBlank()}?.let{" · $it"}.orEmpty(),edges[id].seconds,edges[id].mappedLimitKmh,roadName=roadText(edges[id].name))}+RouteStep(points.lastIndex,"Destination nearby",0.0)
        val meters=points.zipWithNext().sumOf{(a,b)->distance(a,b)}
        return DrivingRoute(to,points,steps,meters,best[finish],"Offline graph (experimental)")
    }
}
