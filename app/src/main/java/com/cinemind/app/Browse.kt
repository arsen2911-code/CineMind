package com.cinemind.app

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import com.cinemind.app.databinding.*
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.*

class Browse:Fragment(R.layout.browse) {
    override fun onViewCreated(view:View,state:Bundle?) {
        val b=BrowseBinding.bind(view)
        val m=vm
        val client=m.app.tmdb
        var remote=listOf<Entry>()
        var pending:Job?=null
        var importing=false
        fun open(id:Long) {
            if(id>0){ screen.open(id); return }
            if(client==null || importing) return
            importing=true
            screen.toast(R.string.loading)
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val (film,extra)=client.movie((-id).toInt())
                    val local=withContext(Dispatchers.IO) { m.repo.importMovie(film,extra) }
                    if(isResumed && !isHidden) screen.open(local)
                } catch(e:CancellationException){ throw e }
                catch(_:Exception){ if(isAdded) screen.toast(R.string.error) }
                finally { importing=false }
            }
        }
        val cards=CardAdapter(click=::open)
        val rows=CompactAdapter(::open)
        b.grid.layoutManager=GridLayoutManager(context,2)
        b.grid.adapter=cards
        b.compact.adapter=rows
        val sorts=listOf(R.string.title,R.string.year,R.string.score,R.string.rating)
        fun refresh() {
            val q=m.query.trim()
            val local=m.state.value?.entries.orEmpty()
            val ids=local.mapNotNull { it.film.external }.toSet()
            val data=(local.filter { it.matches(q) }+remote.filterNot { it.film.external in ids })
                .distinctBy { it.film.key }.filter {
                (m.genre.isEmpty() || m.genre in it.film.genres) && it.film.year>=m.minYear && (it.film.score?:0.0)>=m.minScore
            }
            val results=when(m.sort) {
                1->data.sortedByDescending { it.film.year }
                2->data.sortedByDescending { it.film.score?:0.0 }
                3->data.sortedByDescending { it.review?.stars?:0.0 }
                else->data.sortedBy { it.film.local(view.lang()) }
            }
            rows.items=results
            rows.notifyDataSetChanged()
            cards.submitList(results)
            b.empty.isVisible=results.isEmpty() && m.state.value!=null
            b.grid.isVisible=!m.compact
            b.compact.isVisible=m.compact
        }
        fun filters(){
            val sheet=BottomSheetDialog(requireContext())
            val box=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),0,dp(20),dp(24)) }
            with(box){
                heading(R.string.sort)
                fun options(key:Int,values:List<String>,index:Int):Spinner {
                    label(getString(key),14,R.color.gold)
                    return Spinner(context).also {
                        it.adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,values)
                        it.setSelection(index)
                        addView(it,-1,dp(52))
                    }
                }
                val sort=options(R.string.sort,sorts.map { getString(it) },m.sort)
                val years=listOf(0,1970,1980,1990,2000,2010,2020,2024)
                val year=options(R.string.since,years.map { if(it==0) getString(R.string.all) else it.toString() },years.indexOf(m.minYear))
                val rating=options(R.string.score,(0..9).map { if(it==0) getString(R.string.all) else "★ $it+" },m.minScore)
                primary(R.string.apply_filters) {
                    m.sort=sort.selectedItemPosition
                    m.minYear=years[year.selectedItemPosition]
                    m.minScore=rating.selectedItemPosition
                    sheet.dismiss()
                    refresh()
                }
            }
            sheet.setContentView(ScrollView(requireContext()).apply { addView(box) })
            sheet.show()
        }
        val header=b.controls.bar(R.string.explore)
        header.icon(R.drawable.plus,R.string.add){ screen.editor() }
        header.icon(R.drawable.tune,R.string.filter){ filters() }
        val switch=header.icon(if(m.compact) R.drawable.grid else R.drawable.rows,R.string.compact){}
        switch.setOnClickListener {
            m.compact=!m.compact
            switch.setImageResource(if(m.compact) R.drawable.grid else R.drawable.rows)
            switch.contentDescription=getString(if(m.compact) R.string.cards else R.string.compact)
            refresh()
        }
        fun chips(){
            val last=b.chips.getChildAt(0)?.scrollX?:0
            b.chips.removeAllViews()
            b.chips.strip {
                (listOf("")+m.state.value?.entries.orEmpty().flatMap { it.film.genres }.distinct().sortedBy { genre(it,lang()) }).forEach { g->
                    chip(if(g=="") getString(R.string.all) else genre(g,lang()),m.genre==g){ m.genre=g; chips(); refresh() }
                }
            }
            b.chips.post { b.chips.getChildAt(0)?.scrollTo(last,0) }
        }
        fun search(q:String){
            pending?.cancel()
            remote=emptyList()
            refresh()
            if(client==null || q.length<2) return
            pending=viewLifecycleOwner.lifecycleScope.launch {
                delay(420)
                try { remote=client.search(q,view.lang()); refresh() }
                catch(e:CancellationException){ throw e }
                catch(_:Exception){ if(isResumed) screen.toast(R.string.offline) }
            }
        }
        b.query.setText(m.query)
        b.query.doAfterTextChanged { m.query=it.toString(); search(m.query.trim()) }
        search(m.query.trim())
        viewLifecycleOwner.lifecycleScope.launch { m.state.collect { chips(); refresh() } }
    }
}
