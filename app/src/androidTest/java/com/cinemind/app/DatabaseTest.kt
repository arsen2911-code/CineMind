package com.cinemind.app
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
 private val context=InstrumentationRegistry.getInstrumentation().targetContext
 private val db=Room.inMemoryDatabaseBuilder(context,CinemaDb::class.java).build()
 private val repo=Repository(context,db)
 @After fun close()=db.close()
 @Test fun seedIsIdempotent(){
    repo.seed()
    repo.seed()
    assertEquals(150,repo.snapshot().entries.size)
 }
 @Test fun historySurvivesEdits(){
    val film=Film(title="Example",year=2001)
    val id=repo.save(film)
    repo.write { put(Watch(id,1)); put(Watch(id,2)); put(Flags(id,true,false)) }
    repo.review(id,Opinion(7.5,List(7){null},"ӘҒҚҢӨҰҮҺІ",true))
    repo.save(film.copy(id=id,year=2002))
    val entry=repo.snapshot().entries.single()
    assertEquals(listOf(2L,1L),entry.dates)
    assertTrue(entry.favourite)
    assertEquals("ӘҒҚҢӨҰҮҺІ",entry.review?.body)
    repo.write { deleteMovie(id) }
    assertTrue(db.dao().readReview().isEmpty())
    assertTrue(db.dao().readWatch().isEmpty())
 }
 @Test fun rollback(){
    runCatching { repo.write<Unit> { put(Shelf("Test")); error("rollback") } }
    assertTrue(repo.snapshot().shelves.isEmpty())
 }
 @Test fun modelSmokeWhenInstalled(){
    val real=(context.applicationContext as Cinema).repo
    val manager=ModelManager(real)
    val c=real.snapshot()
    Assume.assumeTrue(manager.available(c))
    Encoder(context,manager.file(c.revision)).use {
        val a=it.encode("memory and time")
        assertTrue(a.size>1)
        assertEquals(1.0,Engine.cosine(a,a)!!,0.001)
    }
 }

 @Test fun translatedSeedAndDiscovery(){
    repo.seed()
    val all=repo.snapshot().entries
    assertEquals(150,all.mapNotNull { it.film.external }.distinct().size)
    assertEquals(150,all.mapNotNull { it.film.poster }.distinct().size)
    val arrival=all.single { it.film.title=="Arrival" }
    assertEquals("Прибытие",arrival.film.local("ru"))
    assertTrue(arrival.matches("ПРИБЫТИЕ"))
    assertTrue(arrival.matches("arrival"))
    assertTrue(arrival.matches("Вильнев"))
    assertTrue(all.all { it.synopsis("kk").isNotBlank() && it.synopsis("ru").isNotBlank() })
    assertTrue(all.all { it.synopsis("kk")!=it.film.story && it.synopsis("ru")!=it.film.story })
 }
 @Test fun upgradePreservesDiary(){
    val f=context.assets.open("films.psv").bufferedReader().use { parseFilm(it.readLine()) }
    val id=repo.save(f)
    repo.write {
        put(Meta("seed","1"))
        put(Watch(id,42L))
        put(Flags(id,true,false))
        put(Translation(id,"ru","Моё название"))
    }
    repo.review(id,Opinion(8.5,List(7){null},"Керемет",true))
    repo.seed()
    val e=repo.snapshot().entries.single()
    assertEquals(id,e.film.id)
    assertEquals("Моё название",e.film.local("ru"))
    assertEquals("Керемет",e.review?.body)
    assertTrue(e.favourite)
    assertEquals(listOf(42L),e.dates)
    assertNotNull(e.film.poster)
 }
}
