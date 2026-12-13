package com.cinemind.app

import kotlin.math.*

data class Film(
 val id:Long=0,val title:String,val year:Int,val director:String="",
 val actors:List<String> = emptyList(),val genres:List<String> = emptyList(),
 val tags:List<String> = emptyList(),val story:String="",val external:Int?=null,
 val score:Double?=null,val poster:String?=null,val minutes:Int?=null,
 val translations:Map<String,String> = emptyMap()
) {
 val key get()=title.lowercase().filter(Char::isLetterOrDigit).let { if(it=="se7en") "seven" else it }+"/"+year
 val document get()=listOf(title,year,director,actors.sorted(),genres.sorted(),tags,story,translations.toSortedMap().values).joinToString(" • ")
 fun validate(){
    require(title.isNotBlank() && year in 1888..2100 && (score==null || score in 0.0..10.0))
    require((actors+genres+tags).none { it.isBlank() })
 }
}
data class Opinion(val stars:Double,val parts:List<Double?>,val body:String,val spoiler:Boolean) {
 fun validate()=require(parts.size==7 && (parts+stars).filterNotNull().all { it in 1.0..10.0 && it*2%1==0.0 })
}
data class Entry(val film:Film,val favourite:Boolean=false,val pending:Boolean=false,
 val dates:List<Long> = emptyList(),val review:Opinion?=null,val lists:List<String> = emptyList(),
 @Transient val vector:FloatArray?=null,@Transient val extra:Extra?=null) {
 val affinity get()=((review?.stars?.let { (it-5.5)/4.5 } ?: if(dates.isEmpty()) 0.0 else .24)
   +(if(favourite) .5 else 0.0)+(dates.size-1).coerceIn(0,3)*.06).coerceIn(-1.0,1.0)
}
data class Pick(val entry:Entry,val value:Double,val evidence:List<String>)
object Engine {
 fun cosine(a:FloatArray,b:FloatArray):Double? {
    if(a.size!=b.size || a.isEmpty()) return null
    var xx=0.0
    var xy=0.0
    var yy=0.0
    for(i in a.indices){
        val x=a[i].toDouble()
        val y=b[i].toDouble()
        xx+=x*x
        xy+=x*y
        yy+=y*y
    }
    return (xy/sqrt(xx*yy)).takeIf { it.isFinite() }?.coerceIn(-1.0,1.0)
 }
 fun profile(history:List<Entry>):FloatArray? {
    val n=history.firstNotNullOfOrNull { it.vector?.size }?:return null
    val sum=FloatArray(n)
    history.forEach { h-> h.vector?.takeIf { it.size==n }?.let { v->
        for(i in sum.indices) sum[i]+=v[i]*h.affinity.toFloat()
    } }
    return sum.takeIf { cosine(it,it)!=null }
 }
 fun rank(all:List<Entry>,anchor:Entry?=null,query:FloatArray?=null,interests:Set<String> = emptySet()):List<Pick>{
    val history=anchor?.let { listOf(it) }?:all.filter { it.affinity!=0.0 }
    val ref=query?:anchor?.vector?:profile(history)
    val seen=HashSet<Long>()
    val freq=HashMap<String,Int>()
    all.forEach { e-> e.film.genres.forEach { freq[it]=(freq[it]?:0)+1 } }
    val out=ArrayList<Pick>()
    for(e in all){
        val f=e.film
        if(!seen.add(f.id) || f.id==anchor?.film?.id) continue
        if(query==null && anchor==null && (e.dates.isNotEmpty()||e.review!=null||e.favourite)) continue
        val sim=if(ref!=null && e.vector!=null) cosine(ref,e.vector) else null
        if(query!=null){
            if(sim!=null) out.add(Pick(e,sim,emptyList()))
            continue
        }
        var total=0.0
        var weight=0.0
        val reasons=linkedSetOf<String>()
        fun add(w:Double,x:Double?){ if(x!=null){ total+=w*x; weight+=w } }
        fun strength(h:Entry)=if(anchor!=null) 1.0 else h.affinity
        fun match(w:Double,get:(Film)->List<String>){
            val a=get(f).map { it.lowercase() }.toSet()
            if(a.isEmpty()) return
            var num=0.0
            var den=0.0
            for(h in history){
                val b=get(h.film).map { it.lowercase() }.toSet()
                if(b.isEmpty()) continue
                val common=a intersect b
                num+=strength(h)*common.size/(a union b).size
                den+=abs(strength(h))
                if(strength(h)>0 && common.isNotEmpty()) reasons.add(h.film.title+" · "+common.joinToString())
            }
            if(den>0) add(w,num/den)
        }
        add(.4,sim)
        match(.20){it.genres}
        if(anchor==null && interests.isNotEmpty() && f.genres.isNotEmpty()){
            val overlap=f.genres.intersect(interests)
            val hint=overlap.size.toDouble()/f.genres.size
            if(history.none { it.film.genres.isNotEmpty() }) add(.20,hint)
            else {
                val prior=history.filter { it.film.genres.isNotEmpty() }
                val avg=prior.sumOf { h ->
                    val a=h.film.genres.toSet()
                    h.affinity*(a intersect f.genres.toSet()).size/(a union f.genres.toSet()).size
                }/prior.sumOf { abs(it.affinity) }
                total+=.05*(hint-avg)
            }
        }
        match(.15){listOf(it.director).filter(String::isNotBlank)}
        match(.10){it.tags}
        add(.10,f.score?.div(10))
        if(history.isNotEmpty()) add(.05,history.sumOf { exp(-abs(it.film.year-f.year)/12.0)*strength(it) }/history.sumOf { abs(strength(it)) })
        out.add(Pick(e,if(weight>0) total/weight else f.genres.sumOf { 1.0/(freq[it]?:1) },reasons.take(2)))
    }
    return out.sortedByDescending { it.value }
 }
}
