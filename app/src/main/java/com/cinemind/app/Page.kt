package com.cinemind.app

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import coil.load
import android.os.Bundle
import android.view.*
import android.graphics.Typeface
import androidx.core.view.*
import androidx.recyclerview.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.tabs.TabLayout
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.*
import androidx.datastore.preferences.core.edit
import androidx.fragment.app.*
import androidx.lifecycle.*
import com.cinemind.app.databinding.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

class Page:Fragment(R.layout.page) {
    val kind get()=requireArguments().getString("kind")!!
    val movieId get()=requireArguments().getLong("movie")
    private lateinit var m:CinemaVM
    private val install=registerForActivityResult(OpenDocument()) { uri ->
        if(uri!=null) m.work { m.models.install(uri); m.index(); m.messages.emit(R.string.done) }
    }
    override fun onViewCreated(view:View,state:Bundle?) {
        m=vm
        val b=PageBinding.bind(view)
        val box=b.content
        if(kind=="intro" || kind=="splash") {
            with(box) {
                gravity=Gravity.CENTER
                addView(ImageView(context).apply { setImageResource(R.drawable.logo) },dp(108),dp(108))
                label("CineMind",42,R.color.gold)
                if(kind=="intro") {
                    label(getString(R.string.intro))
                    val name=field(R.string.name)
                    primary(R.string.start) {
                        val value=name.text.toString().trim()
                        if(value.isEmpty()) context.toast(R.string.name)
                        else m.work { m.app.prefs.edit { it[NAME]=value } }
                    }
                } else label(getString(R.string.loading))
            }
            return
        }
        if(kind=="profile") {
            box.bar(R.string.profile).icon(R.drawable.tune,R.string.settings){ screen.show(make("settings")) }
            lateinit var avatar:TextView
            lateinit var name:TextView
            box.row {
                avatar=label("",26,R.color.gold).apply {
                    gravity=Gravity.CENTER
                    background=android.graphics.drawable.GradientDrawable().apply {
                        shape=android.graphics.drawable.GradientDrawable.OVAL
                        setColor(context.getColor(R.color.lift))
                    }
                    setPadding(0,0,0,0)
                    updateLayoutParams { width=dp(68); height=dp(68) }
                }
                stack { name=label("",24); setPadding(dp(12),0,0,0) }
                icon(R.drawable.edit,R.string.edit){ screen.ask(R.string.name,name.text.toString()) { value -> m.work { m.app.prefs.edit { it[NAME]=value } } } }
            }
            val child=FragmentContainerView(requireContext()).apply { id=R.id.stats_panel }
            box.addView(child,-1,-2)
            if(childFragmentManager.findFragmentById(child.id)==null) childFragmentManager.commit { add(child.id,Stats()) }
            viewLifecycleOwner.lifecycleScope.launch {
                m.settings.collect { name.text=it?.get(NAME); avatar.text=name.text.toString().take(1).uppercase() }
            }
            return
        }
        if(kind=="settings") {
            viewLifecycleOwner.lifecycleScope.launch {
                m.settings.filterNotNull().map { it[THEME] }.distinctUntilChanged().collect {
                    box.removeAllViews()
                    box.settings()
                }
            }
            return
        }
        if(kind=="details") {
            val api=m.app.tmdb
            if(api!=null) m.work {
                val item=m.state.filterNotNull().first().entries.find { it.film.id==movieId }
                val id=item?.film?.external
                if(id!=null && item?.extra==null) {
                    try { m.repo.enrich(id,api.movie(id).second) } catch(_:java.io.IOException) { }
                }
            }
        }
        fun draw(c:Catalog) {
            val y=b.root.scrollY
            box.removeAllViews()
            with(box) {
                when(kind) {
                    "home"->home(c)
                    "library"->library(c) { draw(c) }
                    "details"->c.entries.find { it.film.id==movieId }?.let { details(it,c) } ?: bar(R.string.empty){ back() }
                    "ai"->discovery(c)
                    "model"->manager(c)
                }
            }
            b.root.post { b.root.scrollTo(0,y) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    kotlinx.coroutines.flow.combine(m.state,m.settings) { c,p -> c to p?.get(INTERESTS) }
                        .distinctUntilChangedBy { (c,p)-> Triple(c?.entries?.map { it.copy(vector=null) },c?.shelves,p) to
                            (if(kind=="ai" || kind=="model" || kind=="home" || kind=="details") c?.entries?.count { it.vector!=null } else null) }
                        .collect { (c,_) -> if(c!=null) draw(c) }
                }
                if(kind=="ai") launch { m.ai.collect { m.state.value?.let(::draw) } }
                if(kind=="model") launch { m.models.progress.collect { m.state.value?.let(::draw) } }
            }
        }
    }
    private fun back()=screen.onBackPressedDispatcher.onBackPressed()
    private fun LinearLayout.home(c:Catalog) {
        row {
            stack { label("CineMind.",30,R.color.gold).setTypeface(Typeface.SERIF,Typeface.BOLD) }
            icon(R.drawable.explore,R.string.search){ screen.explore() }
        }
        val all=c.entries
        if(all.isEmpty()) { primary(R.string.add){screen.editor()}; return }
        val day=all.sortedBy { it.film.id }[Math.floorMod(LocalDate.now().toEpochDay().toInt(),all.size)]
        banner(day,R.string.today,screen::open)
        summary(all)
        rail(R.string.picks,Engine.rank(all,interests=m.interests).take(12).map { it.entry },screen::open)
        rail(R.string.recent,all.filter { it.dates.isNotEmpty() }.sortedByDescending { it.dates.first() }.take(10),screen::open)
        rail(R.string.popular,all.sortedByDescending { it.film.info?.votes?:0 }.take(12),screen::open)
        val waiting=all.filter { it.pending }
        if(waiting.isNotEmpty()){
            val pick=waiting.find { it.film.id==m.shuffleId }?:waiting.random().also { m.shuffleId=it.film.id }
            banner(pick,R.string.random,screen::open)
        }
        rail(R.string.cosmos,all.filter { "Sci-Fi" in it.film.genres && it.film.tags.any { tag->tag in listOf("space","time","science","language","memory") } },screen::open)
        rail(R.string.noir,all.filter { "Crime" in it.film.genres && "Thriller" in it.film.genres }.take(12),screen::open)
    }
    private fun LinearLayout.library(c:Catalog,refresh:()->Unit) {
        val tabs=listOf(R.string.watchlist,R.string.watched,R.string.fav,R.string.reviews,R.string.sets)
        bar(R.string.library).icon(R.drawable.sort,R.string.sort){
            context.choose(R.string.sort,listOf(R.string.recent,R.string.title,R.string.year,R.string.rating).map { getString(it) }){ m.libSort=it; refresh() }
        }
        val selector=TabLayout(context)
        selector.tabMode=TabLayout.MODE_SCROLLABLE
        selector.setTabTextColors(context.getColor(R.color.muted),context.getColor(R.color.gold))
        selector.setSelectedTabIndicatorColor(context.getColor(R.color.gold))
        tabs.forEachIndexed { i,id->selector.addTab(selector.newTab().setText(id),i==m.library) }
        addView(selector,-1,-2)
        selector.addOnTabSelectedListener(object:TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab:TabLayout.Tab){ m.library=tab.position; post { if(isAdded) refresh() } }
            override fun onTabUnselected(tab:TabLayout.Tab){}
            override fun onTabReselected(tab:TabLayout.Tab){}
        })
        if(m.library==4){
            if(m.shelf !in c.shelves) m.shelf=c.shelves.firstOrNull().orEmpty()
            strip {
                c.shelves.forEach { name->
                    val cover=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL }
                    addView(cover,-2,-2)
                    cover.row { c.entries.filter { name in it.lists }.take(3).forEach { poster(it.film,40) } }
                    cover.label(name,15,if(name==m.shelf) R.color.gold else R.color.ink).minHeight=dp(48)
                    cover.setOnClickListener { m.shelf=name; refresh() }
                }
            }
            strip {
                btn(R.string.newset) { context.ask(R.string.newset){ name -> m.shelf=name; m.work { m.repo.write { put(Shelf(name)) } } } }
                val selected=m.shelf
                if(selected.isNotEmpty()) btn(R.string.delete) { context.confirm { m.work { m.repo.write { dropShelf(selected) } } } }
            }
        }
        val list=c.entries.filter { when(m.library) {
            0->it.pending
            1->it.dates.isNotEmpty()
            2->it.favourite
            3->it.review!=null
            else->m.shelf in it.lists
        } }
        val sorted=when(m.libSort){
            1->list.sortedBy { it.film.local(lang()) }
            2->list.sortedByDescending { it.film.year }
            3->list.sortedByDescending { it.review?.stars }
            else->list.sortedByDescending { it.dates.firstOrNull() }
        }
        label(getString(tabs[m.library])+"   ·   "+sorted.size,14,R.color.muted)
        if(list.isEmpty()) {
            label(getString(R.string.empty))
            btn(R.string.explore){ screen.explore() }
        }
        if(m.library==3) sorted.forEach { e->
            row { poster(e.film,60); stack { label(e.film.local(lang()),18) } }.setOnClickListener { screen.open(e.film.id) }
            opinion(requireNotNull(e.review))
        } else {
            val grid=RecyclerView(context)
            grid.layoutManager=GridLayoutManager(context,2)
            grid.isNestedScrollingEnabled=false
            grid.adapter=CardAdapter(hold={ options(it,c) },click=screen::open).apply { submitList(sorted) }
            addView(grid,-1,-2)
        }
        if(m.library==1) history(sorted)
    }
    private fun LinearLayout.opinion(r:Opinion) {
        label("★  ${r.stars} / 10",22,R.color.gold)
        val keys=listOf(R.string.c1,R.string.c2,R.string.c3,R.string.c4,R.string.c5,R.string.c6,R.string.c7)
        r.parts.forEachIndexed { i,s -> if(s!=null) label(getString(keys[i])+"   "+s,14) }
        if(r.spoiler) btn(R.string.spoiler){ androidx.appcompat.app.AlertDialog.Builder(context).setMessage(r.body).setPositiveButton(android.R.string.ok,null).show() }
        else if(r.body.isNotBlank()) label(r.body)
    }
    private fun options(e:Entry,c:Catalog) {
        val key=e.film.id
        screen.choose(R.string.actions,listOf(R.string.sets,R.string.edit,R.string.delete).map { getString(it) }) { which->
            when(which){
                0->{
            screen.choose(R.string.sets,c.shelves.map { (if(it in e.lists) "✓ " else "+ ")+it }+getString(R.string.newset)) { i ->
                if(i==c.shelves.size) screen.ask(R.string.newset) { name -> m.work { m.repo.write { put(Shelf(name)); put(Member(key,name)) } } }
                else {
                    val name=c.shelves[i]
                    m.work { m.repo.write { if(name in e.lists) unlink(key,name) else put(Member(key,name)) } }
                }
            }
        }
                1->screen.editor(key)
                2->screen.confirm { m.work {
                    m.repo.write { deleteMovie(key) }
                    withContext(Dispatchers.Main) { if(isResumed && kind=="details") back() }
                } }
            }
        }
    }
    private fun LinearLayout.details(e:Entry,c:Catalog) {
        val f=e.film
        val key=f.id
        val top=bar(R.string.movie){ back() }
        top.icon(R.drawable.dots,R.string.actions){ options(e,c) }
        top.icon(R.drawable.share,R.string.share){
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT,f.local(lang())+" ("+f.year+") · "+Guide.person(f.director,lang())+
                (f.external?.let { " https://www.themoviedb.org/movie/$it" }?:"")),null))
        }
        banner(e)
        row {
            setPadding(0,dp(12),0,dp(8))
            poster(f,94)
            stack {
                label(f.local(lang()),24)
                if(f.original!=f.local(lang())) label(f.original,13,R.color.muted)
                label(listOfNotNull(f.year.toString(),f.minutes?.let { "$it "+getString(R.string.minute_unit) }).joinToString(" · "),14)
                label(f.genres.joinToString(" · "){ genre(it,lang()) },14,R.color.muted)
            }
        }
        if(f.director.isNotBlank()) label(getString(R.string.director)+"   "+Guide.person(f.director,lang()),15)
        label(listOfNotNull(f.score?.let { "TMDB  ★ %.1f".format(it) },getString(R.string.rating)+"  "+(e.review?.stars?:"—")).joinToString("     "),15,R.color.gold)
        primary(R.string.watchlist) {
            m.work { m.repo.write { put(Flags(key,e.favourite,!e.pending)) } }
        }.apply { setIconResource(if(e.pending) R.drawable.check else R.drawable.plus) }
        row {
            gravity=Gravity.CENTER
            icon(R.drawable.check,R.string.log,e.dates.isNotEmpty()) {
            val now=LocalDate.now()
            DatePickerDialog(context,{ _,y,month,d ->
                val date=LocalDate.of(y,month+1,d)
                val stamp=date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                m.work { m.repo.write { put(Watch(key,stamp)); put(Flags(key,e.favourite,false)) } }
            },now.year,now.monthValue-1,now.dayOfMonth).apply { datePicker.maxDate=System.currentTimeMillis() }.show()
        }
            icon(R.drawable.heart,R.string.fav,e.favourite) { m.work { m.repo.write { put(Flags(key,!e.favourite,e.pending)) } } }
            icon(R.drawable.star,R.string.rate,e.review!=null){ screen.editor(key,true) }
            icon(R.drawable.play,R.string.trailer) {
                context.link(e.extra?.trailer?.let { "https://www.youtube.com/watch?v="+Uri.encode(it) }
                    ?:"https://www.youtube.com/results?search_query="+Uri.encode(f.title+" "+f.year+" trailer"))
            }
        }
        if(e.synopsis(lang()).isNotBlank()) { heading(R.string.story); label(e.synopsis(lang())) }
        if(e.cast().isNotEmpty()){
            heading(R.string.actors)
            strip {
                e.cast().forEach { actor->
                    val cell=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL }
                    addView(cell,dp(106),-2)
                    val portrait=ImageView(context)
                    cell.addView(portrait,dp(82),dp(82))
                    portrait.art(e.extra?.photos?.get(actor)?:Guide.portrait(actor),size="w185")
                    cell.label(Guide.person(actor,lang()),13).gravity=Gravity.CENTER
                }
            }
        }
        e.review?.let { heading(R.string.body); opinion(it) }
        if(e.dates.isNotEmpty()) heading(R.string.history)
        e.dates.forEach { stamp ->
            button(dateText(stamp)+"   ×") { context.confirm { m.work { m.repo.write { unwatch(key,stamp) } } } }
        }
        rail(R.string.similar,Engine.rank(c.entries,e).take(10).map { it.entry },screen::open)
    }
    private fun LinearLayout.discovery(c:Catalog) {
        bar(R.string.ai).icon(R.drawable.tune,R.string.model){ screen.show(make("model")) }
        val ready=m.models.available(c) && c.entries.any { it.vector!=null }
        if(!ready) label(getString(R.string.metadata),14,R.color.muted)
        else if(c.entries.any { it.vector==null }) label(getString(R.string.partial),14,R.color.muted)
        val input=field(R.string.semantic,m.phrase)
        input.doAfterTextChanged { m.phrase=it.toString() }
        fun search(text:String,hint:String?=null){
            if(text.isBlank()) return
            input.setText(text)
            if(ready){
                context.toast(R.string.loading)
                m.work { val hits=m.models.search(text); if(m.phrase==text) m.ai.value=hits.take(12) }
            } else {
                val results=c.entries.filter { if(hint!=null) hint in it.film.genres || hint in it.film.tags else it.matches(text) }
                m.ai.value=results.map { Pick(it,0.0,emptyList()) }
            }
        }
        strip {
            listOf(R.string.dark_mood to "Thriller",R.string.twist to "Mystery",R.string.thought to "Sci-Fi",R.string.moving to "Drama").forEach { (title,g)->
                chip(getString(title)){ search(getString(title),g) }
            }
        }
        strip {
            btn(R.string.go){ search(input.text.toString().trim()) }
            btn(R.string.similar){
                val all=c.entries.sortedBy { it.film.local(lang()) }
                context.choose(R.string.choice,all.map { it.film.local(lang())+" · "+it.film.year }) {
                    m.phrase=all[it].film.local(lang())
                    m.ai.value=Engine.rank(all,all[it]).take(12)
                }
            }
            icon(R.drawable.close,R.string.reset){ input.setText(""); m.ai.value=null }
        }
        m.ai.value?.let { hits->
            if(hits.isEmpty()) label(getString(R.string.nothing))
            rail(R.string.results,hits.mapNotNull { p->c.entries.find { it.film.id==p.entry.film.id } },screen::open)
        }
        val picks=Engine.rank(c.entries,interests=m.interests).take(10)
        rail(R.string.picks,picks.map { it.entry },screen::open)
        picks.take(4).forEach { p->
            val f=p.entry.film
            val matches=c.entries.filter { it.affinity>0 }.mapNotNull { other->
                val a=other.film
                val shared=(a.genres intersect f.genres.toSet()).map { genre(it,lang()) }+
                    listOfNotNull(f.director.takeIf { it.isNotBlank() && it==a.director }?.let { Guide.person(it,lang()) })
                if(shared.isEmpty()) null else shared to a
            }.maxByOrNull { it.first.size }
            val why=matches?.let { it.second.local(lang())+"  ·  "+it.first.joinToString() }
                ?:f.genres.filter { it in m.interests }.joinToString { genre(it,lang()) }.ifBlank { f.score?.let { "TMDB  ★ %.1f".format(it) }.orEmpty() }
            if(why.isNotBlank()) label(f.local(lang())+"  ←  "+why,14,R.color.muted).apply {
                minHeight=dp(48)
                setOnClickListener { screen.open(f.id) }
            }
        }
        dna(c.entries)
    }
    private fun LinearLayout.manager(c:Catalog) {
        bar(R.string.ai){ back() }
        heading(R.string.model)
        val ready=m.models.available(c)
        label(getString(if(ready) R.string.enabled else R.string.metadata))
        val status=m.models.progress.value
        if(ready || status.isNotEmpty()){
            val n=c.entries.count { it.vector!=null }
            val progress=ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal)
            progress.max=c.entries.size.coerceAtLeast(1)
            progress.progress=n
            progress.isIndeterminate=status.startsWith("+")
            addView(progress,-1,dp(12))
            label(if(status.isEmpty()) "$n / "+c.entries.size else status,14,R.color.gold)
            if(ready) label((m.models.file(c.revision).length()/1048576).toString()+" "+getString(R.string.mb),14,R.color.muted)
        }
        if(!EDGE_ENABLED){ label(getString(R.string.lite)); return }
        label(getString(R.string.guide),15,R.color.muted)
        btn(R.string.license){ context.link("https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm") }
        if(status.isEmpty()) primary(R.string.install){ install.launch(arrayOf("*/*")) }
        if(ready) {
            strip {
                if(status.isEmpty()) btn(R.string.rebuild){ m.index(true) }
                else btn(R.string.stop){ m.indexing?.cancel() }
                btn(R.string.delete){ context.confirm { m.indexing?.cancel(); m.work { m.models.remove(); m.ai.value=null } } }
            }
        }
    }
    private fun LinearLayout.settings() {
        bar(R.string.settings){ back() }
        fun section(key:Int) {
            label(getString(key).uppercase(),13,R.color.gold).apply { letterSpacing=.055f; setPadding(0,dp(24),0,dp(8)) }
        }
        fun option(symbol:Int,title:Int,detail:String,action:()->Unit) {
            val b=OptionBinding.inflate(layoutInflater,this,true)
            b.symbol.setImageResource(symbol)
            b.symbol.setColorFilter(context.getColor(if(symbol==R.drawable.ai) R.color.gold else R.color.muted))
            b.keyText.setText(title)
            b.sub.text=detail
            b.root.setOnClickListener { action() }
            addView(View(context).apply { setBackgroundColor(context.getColor(R.color.line)) },-1,1)
        }
        fun select(title:Int,choices:List<String>,selected:Int,action:(Int)->Unit){
            AlertDialog.Builder(context).setTitle(title).setSingleChoiceItems(choices.toTypedArray(),selected){ d,i->d.dismiss(); action(i) }.show()
        }
        section(R.string.personal)
        val themes=listOf(-1,1,2)
        val titles=listOf(R.string.system,R.string.light,R.string.dark).map { getString(it) }
        val active=themes.indexOf(m.settings.value?.get(THEME)?:2).coerceAtLeast(0)
        option(R.drawable.moon,R.string.theme,titles[active]){
            select(R.string.theme,titles,active){ i->
                m.work {
                    m.app.prefs.edit { it[THEME]=themes[i] }
                }
            }
        }
        val languages=listOf("","kk","ru","en")
        val labels=listOf(getString(R.string.system),"Қазақша","Русский","English")
        val current=languages.indexOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(",").substringBefore("-")).coerceAtLeast(0)
        option(R.drawable.globe,R.string.language,labels[current]){
            select(R.string.language,labels,current){ AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languages[it])) }
        }
        option(R.drawable.tune,R.string.preferences,getString(R.string.interests)){
            val selected=m.interests.toMutableSet()
            AlertDialog.Builder(context).setTitle(R.string.preferences)
                .setMultiChoiceItems(genres.map { genre(it,lang()) }.toTypedArray(),BooleanArray(genres.size){ genres[it] in selected }){ _,i,on->
                    if(on) selected.add(genres[i]) else selected.remove(genres[i])
                }.setPositiveButton(R.string.save){ _,_-> m.work { m.app.prefs.edit { it[INTERESTS]=selected.toSet() } } }
                .setNegativeButton(android.R.string.cancel,null).show()
        }
        section(R.string.intelligence)
        option(R.drawable.ai,R.string.model,getString(R.string.manage)){ screen.show(make("model")) }
        section(R.string.information)
        option(R.drawable.info,R.string.about,getString(R.string.version)+" "+BuildConfig.VERSION_NAME){
            val badge=ImageView(context).apply {
                contentDescription="TMDB"
                setPadding(0,dp(8),0,dp(8))
                adjustViewBounds=true
                maxHeight=dp(60)
                load("https://thumb.wikimedia.org/wikipedia/commons/thumb/8/89/Tmdb.new.logo.svg/330px-Tmdb.new.logo.svg.png")
            }
            AlertDialog.Builder(context).setTitle(R.string.about).setView(badge)
                .setMessage("This product uses the TMDB API but is not endorsed or certified by TMDB.")
                .setPositiveButton("TMDB"){ _,_-> context.link("https://www.themoviedb.org/") }.setNegativeButton(android.R.string.ok,null).show()
        }
        label("CineMind.",30,R.color.gold).apply { gravity=Gravity.CENTER; setTypeface(Typeface.DEFAULT,Typeface.BOLD) }
        label("Cinema. Curated for you.",14,R.color.muted).gravity=Gravity.CENTER
    }
    companion object {
        fun make(kind:String,id:Long=0)=Page().apply { arguments=bundleOf("kind" to kind,"movie" to id) }
    }
}
fun LinearLayout.summary(all:List<Entry>) {
    val scores=all.mapNotNull { it.review?.stars }
    val mean=if(scores.isEmpty()) "—" else String.format(Locale.getDefault(),"%.1f",scores.average())
    label(context.getString(R.string.count)+"  "+all.sumOf { it.dates.size }+"    ·    "+context.getString(R.string.mean)+"  "+mean,15,R.color.gold)
}
fun LinearLayout.dna(all:List<Entry>) {
    heading(R.string.dna)
    val liked=all.filter { it.affinity>0 }
    if(liked.isEmpty()) { label(context.getString(R.string.intro)); return }
    fun top(key:Int,feature:(Film)->List<String>) {
        val grouped=liked.flatMap { e -> feature(e.film).filter { it.isNotBlank() }.map { it to e.affinity } }
            .groupBy({it.first},{it.second}).entries.sortedByDescending { it.value.sum() }.take(3)
        if(grouped.isNotEmpty()) {
            label(context.getString(key),14,R.color.gold)
            label(grouped.joinToString("  ·  ") { it.key+" ×"+it.value.size })
        }
    }
    top(R.string.favorite_genres){it.genres.map { g->genre(g,lang()) }}
    top(R.string.favorite_directors){listOf(Guide.person(it.director,lang()))}
    top(R.string.year){listOf((it.year/10*10).toString()+"–"+(it.year/10*10+9))}
}
fun dateText(stamp:Long):String=Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm"))
fun LinearLayout.history(all:List<Entry>){
    val dates=all.flatMap { e->e.dates.map { it to e.film } }.sortedByDescending { it.first }
    if(dates.isEmpty()) return
    heading(R.string.history)
    dates.forEach { (stamp,f)->
        label(dateText(stamp)+"   ·   "+f.local(lang()),14).apply {
            minHeight=dp(48)
            setOnClickListener { (context as? MainActivity)?.open(f.id) }
        }
    }
}
class Stats:Fragment(R.layout.stats) {
    override fun onViewCreated(view:View,state:Bundle?) {
        val box=view as LinearLayout
        viewLifecycleOwner.lifecycleScope.launch {
            vm.state.collect { c-> if(c!=null) with(box) {
                removeAllViews()
                heading(R.string.stats)
                summary(c.entries)
                val watched=c.entries.filter { it.dates.isNotEmpty() }
                val minutes=watched.sumOf { (it.film.minutes?:0)*it.dates.size }
                label(getString(R.string.watched)+" · "+watched.size)
                label(getString(R.string.duration)+" · "+minutes/60+" "+getString(R.string.hour_unit)+" "+minutes%60+" "+getString(R.string.minute_unit)+
                    if(watched.any { it.film.minutes==null }) " +" else "")
                label(getString(R.string.reviews)+" · "+c.entries.count { it.review!=null })
                heading(R.string.activity_chart)
                val counts=watched.flatMap { it.dates }.groupingBy { YearMonth.from(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) }.eachCount()
                val months=(5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }
                val max=months.maxOf { counts[it]?:0 }.coerceAtLeast(1)
                row {
                    gravity=Gravity.BOTTOM
                    months.forEach { month->
                        val n=counts[month]?:0
                        stack {
                            gravity=Gravity.CENTER
                            label(n.toString(),13).gravity=Gravity.CENTER
                            addView(View(context).apply { setBackgroundColor(context.getColor(if(n>0) R.color.gold else R.color.line)) },dp(20),dp(3+76*n/max))
                            label(month.format(DateTimeFormatter.ofPattern("MMM",resources.configuration.locales[0])),12,R.color.muted).gravity=Gravity.CENTER
                        }
                    }
                }
                dna(c.entries)
                history(c.entries)
            } }
        }
    }
}
