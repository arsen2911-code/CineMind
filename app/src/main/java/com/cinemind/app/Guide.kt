package com.cinemind.app

import android.content.Context
import com.google.gson.Gson

data class Info(val title:String,val year:Int,val id:Int,val ru:String,val original:String,
    val story:String,val russian:String,val kazakh:String,val poster:String,val wide:String?,
    val minutes:Int,val score:Double?,val cast:List<String>,val votes:Int)
data class Extra(val wide:String?,val photos:Map<String,String>,val trailer:String?,
                 val stories:Map<String,String>,val titles:Map<String,String>,val cast:List<String>)

private class Dictionary:HashMap<String,String>()
object Guide {
    private var index=emptyMap<String,Info>()
    private var names=emptyMap<String,String>()
    private var faces=emptyMap<String,String>()
    @Synchronized fun load(c:Context) {
        if(index.isNotEmpty()) return
        val gson=Gson()
        fun <T> read(file:String,type:Class<T>):T=c.assets.open("$file.json").bufferedReader().use { gson.fromJson(it,type) }

        names=read("people",Dictionary::class.java)
        faces=read("faces",Dictionary::class.java)
        index=read("cinema",Array<Info>::class.java).associateBy { it.title+"/"+it.year }
    }
    fun person(s:String,lang:String)=if(lang=="ru" || lang=="kk") names[s]?:s else s
    fun portrait(s:String)=faces[s]
    fun info(f:Film)=index[f.title+"/"+f.year]?.takeIf { f.external==null || it.id==f.external }
}
val Film.info get()=Guide.info(this)
val Film.original get()=translations["original"]?.ifBlank { title }?:info?.original?:title
fun Film.local(lang:String)=translations[lang]?.takeIf { it.isNotBlank() }
    ?:when(lang) { "ru"->info?.ru?:title; "kk"->original; else->title }
fun Entry.synopsis(lang:String):String {
    val data=film.info
    if(data!=null && data.story==film.story) return when(lang) {
        "ru"->data.russian
        "kk"->data.kazakh
        else->film.story
    }
    if(extra?.stories?.get("en")==film.story) return extra?.stories?.get(lang)?:film.story
    return film.story
}
val Entry.wide get()=extra?.wide?:film.info?.wide
fun Entry.cast():List<String> {
    val base=film.info
    return if(base!=null && film.actors==base.cast.take(1)) extra?.cast?.ifEmpty { base.cast }?:base.cast else film.actors
}
fun String.foldSearch()=lowercase().replace('ё','е').filter(Char::isLetterOrDigit)
fun Entry.matches(q:String):Boolean {
    if(q.isBlank()) return true
    val needle=q.foldSearch()
    return needle.isNotEmpty() && (listOf(film.title,film.original,film.local("ru"),film.local("kk"),film.document,
        synopsis("ru"),synopsis("kk"))+cast()+ (cast()+film.director).map { Guide.person(it,"ru") }+
        film.genres.flatMap { listOf(genre(it,"ru"),genre(it,"kk")) }).any { needle in it.foldSearch() }
}
val genres="Action|Adventure|Animation|Comedy|Crime|Documentary|Drama|Family|Fantasy|History|Horror|Music|Mystery|Romance|Sci-Fi|TV Movie|Thriller|War|Western|Sport".split("|")
private val ru="Боевик|Приключения|Анимация|Комедия|Криминал|Документальное|Драма|Семейный|Фэнтези|История|Ужасы|Музыка|Детектив|Мелодрама|Фантастика|Телефильм|Триллер|Военный|Вестерн|Спорт".split("|")
private val kk="Экшн|Шытырман оқиға|Анимация|Комедия|Қылмыс|Деректі фильм|Драма|Отбасылық|Фэнтези|Тарихи|Қорқынышты фильм|Музыка|Детектив|Махаббат|Ғылыми фантастика|Телефильм|Триллер|Соғыс|Вестерн|Спорт".split("|")
fun genre(value:String,lang:String)=when(lang) { "ru"->ru; "kk"->kk; else->genres }.getOrNull(genres.indexOf(value))?:value
