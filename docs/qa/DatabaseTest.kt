package com.cinemind.app
import androidx.room.Room
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class DatabaseTest {
 private val context=InstrumentationRegistry.getInstrumentation().targetContext
 private val db=Room.inMemoryDatabaseBuilder(context,CinemaDb::class.java).allowMainThreadQueries().build()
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
 @Test fun activity(){
   val a=org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
   try {
    val act=a.get()
    kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { act.vm.repo.seed(); act.vm.state.value=act.vm.repo.snapshot() }
    for(k in listOf("intro","home","ai","library","profile","settings","model","details")){
      act.screenForTest(k)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
   } finally { a.pause().stop().destroy() }
 }
 private fun MainActivity.screenForTest(k:String){
   supportFragmentManager.beginTransaction().replace(R.id.primary,Page.make(k,1L)).commitNow()
 }
}
