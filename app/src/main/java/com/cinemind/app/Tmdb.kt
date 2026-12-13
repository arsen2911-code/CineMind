package com.cinemind.app

import com.google.gson.JsonObject
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

interface Api {
    @GET("search/movie")
    suspend fun search(@Query("query") query:String,@Query("language") language:String):JsonObject
    @GET("movie/{id}?append_to_response=credits,videos,translations")
    suspend fun details(@Path("id") id:Int,@Query("language") language:String):JsonObject
}
private fun JsonObject.str(key:String)=get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
class Tmdb(token:String) {
    private val api=Retrofit.Builder().baseUrl("https://api.themoviedb.org/3/")
        .client(OkHttpClient.Builder().addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("Authorization","Bearer $token").build())
        }.build()).addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
    private val mapping=listOf(28,12,16,35,80,99,18,10751,14,36,27,10402,9648,10749,878,10770,53,10752,37).zip(genres).toMap()
    suspend fun search(q:String,lang:String)=api.search(q,lang).getAsJsonArray("results").mapNotNull {
        val o=it.asJsonObject
        val id=o["id"].asInt
        val year=o.str("release_date").take(4).toIntOrNull()?:return@mapNotNull null
        Entry(Film(id=-id.toLong(),title=o.str("title"),year=year,external=id,
            genres=o.getAsJsonArray("genre_ids").mapNotNull { mapping[it.asInt] },
            poster=o.str("poster_path").takeIf { it.startsWith("/") },score=o.str("vote_average").toDoubleOrNull()?.takeIf { it>0 },
            translations=mapOf("original" to o.str("original_title"),lang.take(2) to o.str("title"))))
    }
    suspend fun movie(id:Int):Pair<Film,Extra> {
        val o=api.details(id,"en-US")
        val credits=o.getAsJsonObject("credits")
        fun names(key:String)=credits.getAsJsonArray(key).map { it.asJsonObject }
        val people=names("cast").take(12)
        val cast=people.map { it.str("name") }
        val photos=people.associate { it.str("name") to it.str("profile_path") }.filterValues { it.startsWith("/") }
        val titles=mutableMapOf("original" to o.str("original_title"),"en" to o.str("title"))
        val stories=mutableMapOf("en" to o.str("overview"))
        o.getAsJsonObject("translations").getAsJsonArray("translations").forEach {
            val tr=it.asJsonObject
            val lang=tr.str("iso_639_1")
            if(lang=="ru" || lang=="kk"){
                val data=tr.getAsJsonObject("data")
                data.str("title").takeIf(String::isNotBlank)?.let { titles[lang]=it }
                data.str("overview").takeIf(String::isNotBlank)?.let { stories[lang]=it }
            }
        }
        val trailer=o.getAsJsonObject("videos").getAsJsonArray("results").map { it.asJsonObject }
            .filter { it.str("site")=="YouTube" && it.str("type")=="Trailer" }
            .maxByOrNull { it.str("official")=="true" }?.str("key")
        val f=Film(title=o.str("title"),year=o.str("release_date").take(4).toInt(),
            director=names("crew").firstOrNull { it.str("job")=="Director" }?.str("name").orEmpty(),
            actors=cast,genres=o.getAsJsonArray("genres").map { it.asJsonObject.str("name").replace("Science Fiction","Sci-Fi") },
            story=o.str("overview"),external=id,score=o.str("vote_average").toDoubleOrNull()?.takeIf { o.str("vote_count").toInt()>0 },
            minutes=o.str("runtime").toIntOrNull(),poster=o.str("poster_path").takeIf { it.startsWith("/") },translations=titles)
        return f to Extra(o.str("backdrop_path").takeIf { it.startsWith("/") },photos,trailer,stories,titles,cast)
    }
}
