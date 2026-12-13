package com.cinemind.app

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

val Context.prefs by preferencesDataStore("options")
val NAME=stringPreferencesKey("name")
val THEME=intPreferencesKey("theme")
val INTERESTS=stringSetPreferencesKey("genres")
class Cinema:Application(),coil.ImageLoaderFactory {
    override fun onCreate(){
        super.onCreate()
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(2)
    }
    override fun newImageLoader()=coil.ImageLoader.Builder(this)
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(.12).build() }
        .diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("art")).maxSizeBytes(120L*1024*1024).build() }
        .build()
    val repo by lazy { Repository(this) }
    val models by lazy { ModelManager(repo) }
    val tmdb by lazy { BuildConfig.TMDB_TOKEN.takeIf { it.isNotBlank() }?.let { Tmdb(it) } }
}
class CinemaVM(val app:Cinema):ViewModel() {
    val repo=app.repo
    val models=app.models
    val state=MutableStateFlow<Catalog?>(null)
    val settings:StateFlow<Preferences?> = app.prefs.data.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    val messages=MutableSharedFlow<Int>(extraBufferCapacity=8)
    var query=""
    var genre=""
    var compact=false
    var sort=0
    var library=0
    var libSort=0
    var minYear=0
    var minScore=0
    var shuffleId=0L
    val interests get()=settings.value?.get(INTERESTS).orEmpty()
    var shelf=""
    var indexing:Job?=null
    val ai=MutableStateFlow<List<Pick>?>(null)
    var phrase=""
    init {
        work {
            repo.seed()
            repo.catalog.collect { data ->
                state.value=if(models.available(data)) data else data.copy(entries=data.entries.map { it.copy(vector=null) })
                if(models.available(data) && data.entries.any { it.vector==null } && indexing?.isActive!=true) index()
            }
        }
    }
    @Synchronized fun index(force:Boolean=false) {
        indexing?.cancel()
        indexing=work { models.index(force); if(models.available(repo.snapshot())) models.index() }
    }
    fun work(block:suspend ()->Unit)=viewModelScope.launch(Dispatchers.IO) {
        try { block() }
        catch(e:CancellationException) { throw e }
        catch(e:Throwable) {
            Log.e("CineMind",e.javaClass.simpleName)
            messages.emit(if(e is IllegalArgumentException || e is android.database.sqlite.SQLiteConstraintException) R.string.invalid else R.string.error)
        }
    }
    companion object {
        fun factory(app:Cinema)=object:ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T:ViewModel> create(modelClass:Class<T>):T=CinemaVM(app) as T
        }
    }
}
