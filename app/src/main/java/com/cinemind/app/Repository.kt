package com.cinemind.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.Callable

fun String.hash256()=MessageDigest.getInstance("SHA-256").digest(toByteArray()).joinToString("") { "%02x".format(it) }
fun String.csv()=split(",").map(String::trim).filter(String::isNotEmpty).distinct()
fun parseFilm(line:String):Film {
    val p=line.split('|')
    require(p.size==7)
    return Film(title=p[1],year=p[2].toInt(),director=p[0],actors=listOf(p[3]),
        genres=p[4].split(" "),tags=p[5].split(" "),story=p[6])
}
data class Catalog(val entries:List<Entry> = emptyList(),val shelves:List<String> = emptyList(),val revision:String="")
data class Backup(val format:Int,val entries:List<Entry>,val shelves:List<String>)

class Repository(val context:Context,val db:CinemaDb=Room.databaseBuilder(context,CinemaDb::class.java,"cinema.db")
    .addMigrations(CinemaDb.MIGRATION).build()) {
    private val dao=db.dao()
    private val gson=Gson()
    fun <T> write(block:CinemaDao.()->T):T = db.runInTransaction(Callable {
        val result=dao.block()
        dao.put(Meta("change",System.nanoTime().toString()))
        result
    })
    fun seed()=write {
        Guide.load(context)
        if(meta("seed")==null) {
            context.assets.open("films.psv").bufferedReader().useLines { lines ->
                lines.filter(String::isNotBlank).forEach {
                    val f=parseFilm(it)
                    if(duplicate(f.key,null)==null) saveFilm(f)
                }
            }
            put(Meta("seed","1"))
        }
    }
        .also { upgrade() }
    private fun upgrade()=write {
        if(meta("art2")==null) {
            val old=readMovie()
            val translated=readTranslation().map { it.mid to it.lang }.toSet()
            val existing=old.mapNotNull { it.external }.toMutableSet()
            old.forEach { row->
                val info=Guide.info(Film(title=row.title,year=row.year))
                if(info!=null && row.external==null && row.story==info.story && existing.add(info.id)) {
                    update(row.copy(external=info.id,score=row.score?:info.score,poster=row.poster?:info.poster,minutes=row.minutes?:info.minutes))
                    if((row.id to "ru") !in translated) put(Translation(row.id,"ru",info.ru))
                    if((row.id to "original") !in translated) put(Translation(row.id,"original",info.original))
                }
            }
            put(Meta("art2","1"))
        }
    }
    fun enrich(id:Int,details:Extra)=write { put(Meta("tmdb$id",gson.toJson(details))) }
    fun importMovie(f:Film,details:Extra)=write {
        val id=duplicate(f.key,f.external)?.id?:saveFilm(f)
        put(Meta("tmdb"+f.external,gson.toJson(details)))
        id
    }
    private fun CinemaDao.saveFilm(f:Film):Long {
        f.validate()
        require(f.id==0L || find(f.id)!=null)
        require(duplicate(f.key,f.external)?.let { it.id==f.id }!=false)
        val row=Movie(f.id,f.key,f.title,f.year,f.director,f.tags.joinToString(","),f.story,
            f.external,f.score,f.poster,f.minutes)
        val id=if(f.id==0L) insert(row) else { update(row); f.id }
        clearActors(id)
        clearGenres(id)
        clearTranslations(id)
        invalidate(id)
        f.genres.forEach { put(Genre(it)); put(MovieGenre(id,it)) }
        f.actors.forEach { put(Actor(it)); put(MovieActor(id,it)) }
        f.translations.forEach { (lang,title)->put(Translation(id,lang,title)) }
        return id
    }
    fun save(f:Film)=write { saveFilm(f) }
    fun snapshot():Catalog=db.runInTransaction(Callable {
        Guide.load(context)
        with(dao) {
            val actors=readMovieActor().groupBy({it.mid},{it.actor})
            val genres=readMovieGenre().groupBy({it.mid},{it.genre})
            val languages=readTranslation().groupBy { it.mid }
            val flags=readFlags().associateBy { it.mid }
            val dates=readWatch().groupBy({it.mid},{it.stamp})
            val reviews=readReview().associateBy { it.mid }
            val lists=readMember().groupBy({it.mid},{it.shelf})
            val revision=meta("revision").orEmpty()
            val cache=readMeta().associate { it.name to it.value }
            val vectors=readEmbedding().associateBy { it.mid }
            val entries=readMovie().map { m ->
                val id=m.id
                val item=Film(id,m.title,m.year,m.director,actors[id].orEmpty(),genres[id].orEmpty(),
                    m.tags.csv(),m.story,m.external,m.score,m.poster,m.minutes,
                    languages[id].orEmpty().associate { it.lang to it.title })
                val extra=m.external?.let { cache["tmdb$it"] }?.let { gson.fromJson(it,Extra::class.java) }
                val f=if(extra==null) item else item.copy(translations=extra.titles+item.translations)
                val r=reviews[id]?.let { Opinion(it.stars,it.parts.split(",").map(String::toDoubleOrNull),it.body,it.spoiler) }
                val vector=vectors[id]?.takeIf { it.revision==revision && it.fingerprint==f.document.hash256() }?.let {
                    val buf=ByteBuffer.wrap(it.bytes)
                    FloatArray(it.bytes.size/4) { buf.float }
                }
                Entry(f,flags[id]?.favourite==true,flags[id]?.pending==true,dates[id].orEmpty().sortedDescending(),r,lists[id].orEmpty(),vector,extra)
            }
            Catalog(entries,readShelf().map { it.name }.sorted(),revision)
        }
    })
    val catalog=dao.changes().map { snapshot() }.flowOn(Dispatchers.IO)
    private fun CinemaDao.opinion(id:Long,r:Opinion) {
        r.validate()
        put(Review(id,r.stars,r.parts.joinToString(","){ it?.toString()?:"-" },r.body,r.spoiler))
    }
    fun review(id:Long,r:Opinion)=write { opinion(id,r) }
    fun export(uri:Uri) {
        val data=snapshot()
        requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use {
            gson.toJson(Backup(1,data.entries,data.shelves),it)
        }
    }
    fun restore(uri:Uri):Pair<Int,Int> {
        val backup=requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
            gson.fromJson(it,Backup::class.java)
        }
        require(backup.format==1 && backup.entries.size<=50000)
        return write {
            var added=0
            var skipped=0
            val current=snapshot().entries.associateBy { it.film.id }
            val visited=HashSet<Long>()
            backup.shelves.forEach { require(it.isNotBlank()); put(Shelf(it)) }
            for(e in backup.entries) {
                val f=e.film
                f.validate()
                val old=duplicate(f.key,f.external)
                val id=old?.id ?: saveFilm(f.copy(id=0))
                val before=current[id]
                if(!visited.add(id) || old!=null && (before==null || before.favourite || before.pending || before.review!=null ||
                        before.dates.isNotEmpty() || before.lists.isNotEmpty())) { skipped++; continue }
                put(Flags(id,e.favourite,e.pending))
                e.review?.let { opinion(id,it) }
                e.dates.forEach { put(Watch(id,it)) }
                e.lists.forEach { put(Shelf(it)); put(Member(id,it)) }
                added++
            }
            added to skipped
        }
    }
}
