package com.cinemind.app

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.viewModels
import androidx.appcompat.app.*
import androidx.core.view.isVisible
import androidx.fragment.app.*
import androidx.lifecycle.*
import com.cinemind.app.databinding.*
import kotlinx.coroutines.launch

open class TracedActivity:AppCompatActivity() {
    override fun onStart(){ super.onStart(); Log.d("CineMind",localClassName+" start") }
    override fun onStop(){ Log.d("CineMind",localClassName+" stop"); super.onStop() }
}
class MainActivity:TracedActivity() {
    val vm:CinemaVM by viewModels { CinemaVM.factory(application as Cinema) }
    private lateinit var b:MainBinding
    private val wide get()=resources.configuration.smallestScreenWidthDp>=600
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        b=MainBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.insets()
        b.nav.isVisible=false
        syncNavigation()
        supportFragmentManager.addOnBackStackChangedListener { syncNavigation() }
        b.nav.setOnItemReselectedListener { if(supportFragmentManager.backStackEntryCount>0) tab(it.itemId) }
        b.nav.setOnItemSelectedListener { item -> tab(item.itemId); true }
        if(state==null) supportFragmentManager.commitNow { add(R.id.primary,Page.make("splash")) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.messages.collect { toast(it) } }
                launch { vm.settings.collect { pref ->
                    if(pref==null) return@collect
                    AppCompatDelegate.setDefaultNightMode(pref[THEME]?:2)
                    val ready=pref[NAME]!=null
                    syncNavigation()
                    val current=(supportFragmentManager.fragments.lastOrNull { it.id==R.id.primary && !it.isHidden } as? Page)?.kind
                    if(!ready && current!="intro") show(Page.make("intro"),false)
                    else if(ready && current in listOf("intro","splash")) tab(R.id.home)
                } }
            }
        }
    }
    private fun syncNavigation(){
        val depth=supportFragmentManager.backStackEntryCount
        b.detail.isVisible=wide && supportFragmentManager.findFragmentById(R.id.detail)!=null
        b.nav.isVisible=vm.settings.value?.get(NAME)!=null && (depth==0 || b.detail.isVisible)
    }
    fun explore(){ b.nav.selectedItemId=R.id.explore }
    private fun tab(id:Int) {
        val fm=supportFragmentManager
        if(fm.isStateSaved) return
        fm.popBackStackImmediate(null,FragmentManager.POP_BACK_STACK_INCLUSIVE)
        val tag="tab$id"
        val target=fm.findFragmentByTag(tag)
        fm.commitNow {
            setReorderingAllowed(true)
            setCustomAnimations(android.R.anim.fade_in,android.R.anim.fade_out)
            fm.fragments.filter { it.id==R.id.primary && it!=target && !it.isHidden }.forEach {
                if(it.tag==null) remove(it) else { hide(it); setMaxLifecycle(it,Lifecycle.State.STARTED) }
            }
            if(target!=null) { show(target); setMaxLifecycle(target,Lifecycle.State.RESUMED) }
            else add(R.id.primary,when(id){
                R.id.explore->Browse()
                R.id.library->Page.make("library")
                R.id.ai->Page.make("ai")
                R.id.profile->Page.make("profile")
                else->Page.make("home")
            },tag)
        }
        syncNavigation()
    }
    fun show(fragment:Fragment,back:Boolean=true,detail:Boolean=false) {
        val fm=supportFragmentManager
        if(fm.isStateSaved) return
        val pane=if(wide && detail) R.id.detail else R.id.primary
        val current=fm.fragments.lastOrNull { it.id==pane && !it.isHidden }
        if(fragment is Page && current is Page && current.kind==fragment.kind && current.movieId==fragment.movieId) return
        fm.commit {
            setReorderingAllowed(true)
            setCustomAnimations(android.R.anim.fade_in,android.R.anim.fade_out,android.R.anim.fade_in,android.R.anim.fade_out)
            if(!back || pane==R.id.detail) replace(pane,fragment)
            else {
                current?.let { hide(it); setMaxLifecycle(it,Lifecycle.State.STARTED) }
                add(pane,fragment)
            }
            if(back) addToBackStack(null)
        }
    }
    fun open(id:Long)=show(Page.make("details",id),detail=true)
    fun editor(id:Long=0,review:Boolean=false) {
        startActivity(Intent(this,EditorActivity::class.java).putExtra("id",id).putExtra("review",review))
    }
}
val Fragment.screen get()=requireActivity() as MainActivity
val Fragment.vm get()=screen.vm
