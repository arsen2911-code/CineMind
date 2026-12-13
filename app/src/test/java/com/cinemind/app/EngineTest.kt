package com.cinemind.app
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
 private fun sample(id:Long,g:String="Drama",stars:Double?=null)=Entry(
    Film(id,"Movie $id",2000,genres=listOf(g)),review=stars?.let { Opinion(it,List(7){null},"",false) })
 @Test fun unitCosine(){
    val x=floatArrayOf(1f,2f)
    assertEquals(1.0,Engine.cosine(x,x)!!,1e-6)
    assertEquals(-1.0,Engine.cosine(x,floatArrayOf(-1f,-2f))!!,1e-6)
 }
 @Test fun invalidVectors(){
    assertNull(Engine.cosine(floatArrayOf(1f),floatArrayOf(0f)))
    assertNull(Engine.cosine(floatArrayOf(1f),floatArrayOf(1f,0f)))
 }
 @Test fun negativeSignal(){
    val data=listOf(sample(1,stars=1.0),sample(2),sample(3,"Comedy"))
    assertEquals(3L,Engine.rank(data).first().entry.film.id)
 }
 @Test fun positiveSignal(){
    val data=listOf(sample(1,stars=10.0),sample(3,"Comedy"),sample(2))
    assertEquals(2L,Engine.rank(data).first().entry.film.id)
 }
 @Test fun coldStartAndDuplicates(){ assertEquals(2,Engine.rank(listOf(sample(1),sample(1),sample(2))).size) }
 @Test fun excludesSeen(){ assertTrue(Engine.rank(listOf(sample(1).copy(dates=listOf(1L)))).isEmpty()) }
 @Test fun semanticOrdering(){
    val data=listOf(sample(1).copy(vector=floatArrayOf(0f,1f)),sample(2).copy(vector=floatArrayOf(1f,0f)),sample(3))
    val result=Engine.rank(data,query=floatArrayOf(1f,0f))
    assertEquals(listOf(2L,1L),result.map { it.entry.film.id })
 }
 @Test fun profileDirection(){
    val p=Engine.profile(listOf(sample(1,stars=10.0).copy(vector=floatArrayOf(1f,0f)),
        sample(2,stars=1.0).copy(vector=floatArrayOf(0f,1f))))
    assertArrayEquals(floatArrayOf(1f,-1f),p!!,1e-6f)
 }
 @Test fun halfStars(){ Opinion(8.5,List(7){null},"",true).validate() }
 @Test(expected=IllegalArgumentException::class) fun invalidScale(){ Opinion(8.2,List(7){null},"",true).validate() }
 @Test fun identity(){ assertEquals(Film(title="Se7en",year=1995).key,Film(title="Seven",year=1995).key) }
 @Test fun catalogue(){
    val films=java.io.File("src/main/assets/films.psv").readLines().map(::parseFilm)
    films.forEach { it.validate() }
    assertEquals(150,films.distinctBy { it.key }.size)
    assertEquals(150,films.distinctBy { it.story }.size)
 }

 @Test fun explicitInterestsWithNoHistory(){
    val all=listOf(sample(1,"Comedy"),sample(2,"Drama"))
    assertEquals(2L,Engine.rank(all,interests=setOf("Drama")).first().entry.film.id)
 }
 @Test fun multilingualNormalisation(){
    assertEquals("непрощенный", "Непрощённый".foldSearch())
    assertEquals("әғқңөұүһі","Ә Ғ Қ Ң Ө Ұ Ү Һ І".foldSearch())
    assertEquals("Фантастика",genre("Sci-Fi","ru"))
    assertEquals("Ғылыми фантастика",genre("Sci-Fi","kk"))
 }
}
