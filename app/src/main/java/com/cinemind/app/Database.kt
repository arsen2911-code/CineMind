package com.cinemind.app

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName="movies", indices=[Index(value=["key"],unique=true),Index(value=["external"],unique=true)])
data class Movie(@PrimaryKey(autoGenerate=true) val id:Long, val key:String, val title:String, val year:Int, val director:String, val tags:String, val story:String, val external:Int?, val score:Double?, val poster:String?, val minutes:Int?)

@Entity(tableName="movie_translations", primaryKeys=["mid","lang"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE)])
data class Translation(val mid:Long, val lang:String, val title:String)

@Entity(tableName="genres", primaryKeys=["name"])
data class Genre(val name:String)

@Entity(tableName="movie_genres", primaryKeys=["mid","genre"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE),
        ForeignKey(entity=Genre::class,parentColumns=["name"],childColumns=["genre"],onDelete=ForeignKey.CASCADE)], indices=[Index(value=["genre"])])
data class MovieGenre(val mid:Long, val genre:String)

@Entity(tableName="actors", primaryKeys=["name"])
data class Actor(val name:String)

@Entity(tableName="movie_actors", primaryKeys=["mid","actor"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE),
        ForeignKey(entity=Actor::class,parentColumns=["name"],childColumns=["actor"],onDelete=ForeignKey.CASCADE)], indices=[Index(value=["actor"])])
data class MovieActor(val mid:Long, val actor:String)

@Entity(tableName="user_movies", primaryKeys=["mid"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE)])
data class Flags(val mid:Long, val favourite:Boolean, val pending:Boolean)

@Entity(tableName="watch_entries", primaryKeys=["mid","stamp"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE)], indices=[Index(value=["stamp"])])
data class Watch(val mid:Long, val stamp:Long)

@Entity(tableName="reviews", primaryKeys=["mid"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE)])
data class Review(val mid:Long, val stars:Double, val parts:String, val body:String, val spoiler:Boolean)

@Entity(tableName="collections", primaryKeys=["name"])
data class Shelf(val name:String)

@Entity(tableName="collection_movies", primaryKeys=["mid","shelf"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE),
        ForeignKey(entity=Shelf::class,parentColumns=["name"],childColumns=["shelf"],onDelete=ForeignKey.CASCADE)], indices=[Index(value=["shelf"])])
data class Member(val mid:Long, val shelf:String)

@Entity(tableName="movie_embeddings", primaryKeys=["mid"],
    foreignKeys=[ForeignKey(entity=Movie::class,parentColumns=["id"],childColumns=["mid"],onDelete=ForeignKey.CASCADE)])
data class Embedding(val mid:Long, val revision:String, val fingerprint:String, val bytes:ByteArray)

@Entity(tableName="metadata", primaryKeys=["name"])
data class Meta(val name:String, val value:String)

@Dao
interface CinemaDao {
    @Query("SELECT * FROM movies") fun readMovie():List<Movie>
    @Insert fun insert(row:Movie):Long
    @Update fun update(row:Movie)
    @Query("SELECT * FROM movie_translations") fun readTranslation():List<Translation>
    @Upsert fun put(row:Translation)
    @Query("SELECT * FROM genres") fun readGenre():List<Genre>
    @Upsert fun put(row:Genre)
    @Query("SELECT * FROM movie_genres") fun readMovieGenre():List<MovieGenre>
    @Upsert fun put(row:MovieGenre)
    @Query("SELECT * FROM actors") fun readActor():List<Actor>
    @Upsert fun put(row:Actor)
    @Query("SELECT * FROM movie_actors") fun readMovieActor():List<MovieActor>
    @Upsert fun put(row:MovieActor)
    @Query("SELECT * FROM user_movies") fun readFlags():List<Flags>
    @Upsert fun put(row:Flags)
    @Query("SELECT * FROM watch_entries") fun readWatch():List<Watch>
    @Upsert fun put(row:Watch)
    @Query("SELECT * FROM reviews") fun readReview():List<Review>
    @Upsert fun put(row:Review)
    @Query("SELECT * FROM collections") fun readShelf():List<Shelf>
    @Upsert fun put(row:Shelf)
    @Query("SELECT * FROM collection_movies") fun readMember():List<Member>
    @Upsert fun put(row:Member)
    @Query("SELECT * FROM movie_embeddings") fun readEmbedding():List<Embedding>
    @Upsert fun put(row:Embedding)
    @Query("SELECT * FROM metadata") fun readMeta():List<Meta>
    @Upsert fun put(row:Meta)
    @Query("SELECT * FROM movies WHERE id=:id") fun find(id:Long):Movie?
    @Query("SELECT * FROM movies WHERE `key`=:key OR external=:ext LIMIT 1") fun duplicate(key:String,ext:Int?):Movie?
    @Query("DELETE FROM movies WHERE id=:id") fun deleteMovie(id:Long)
    @Query("DELETE FROM watch_entries WHERE mid=:id AND stamp=:stamp") fun unwatch(id:Long,stamp:Long)
    @Query("DELETE FROM reviews WHERE mid=:id") fun deleteReview(id:Long)
    @Query("DELETE FROM collections WHERE name=:name") fun dropShelf(name:String)
    @Query("DELETE FROM collection_movies WHERE mid=:id AND shelf=:name") fun unlink(id:Long,name:String)
    @Query("DELETE FROM movie_genres WHERE mid=:id") fun clearGenres(id:Long)
    @Query("DELETE FROM movie_actors WHERE mid=:id") fun clearActors(id:Long)
    @Query("DELETE FROM movie_translations WHERE mid=:id") fun clearTranslations(id:Long)
    @Query("DELETE FROM movie_embeddings WHERE mid=:id") fun invalidate(id:Long)
    @Query("DELETE FROM movie_embeddings") fun reset()
    @Query("SELECT value FROM metadata WHERE name=:key") fun meta(key:String):String?
    @Query("SELECT value FROM metadata WHERE name='change'") fun changes():Flow<String?>
}
@Database(entities=[Movie::class,Translation::class,Genre::class,MovieGenre::class,Actor::class,MovieActor::class,Flags::class,Watch::class,Review::class,Shelf::class,Member::class,Embedding::class,Meta::class],version=2,exportSchema=true)
abstract class CinemaDb:RoomDatabase() {
 abstract fun dao():CinemaDao
 companion object {
    val MIGRATION=object:Migration(1,2) {
        override fun migrate(db:SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS movie_embeddings (mid INTEGER NOT NULL, revision TEXT NOT NULL, fingerprint TEXT NOT NULL, bytes BLOB NOT NULL, PRIMARY KEY(mid), FOREIGN KEY(mid) REFERENCES movies(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        }
    }
 }
}
