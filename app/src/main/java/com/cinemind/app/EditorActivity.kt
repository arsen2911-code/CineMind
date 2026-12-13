package com.cinemind.app

import android.os.Bundle
import androidx.core.view.isVisible
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import android.widget.*
import android.text.InputType
import androidx.lifecycle.lifecycleScope
import com.cinemind.app.databinding.PageBinding
import kotlinx.coroutines.*

class EditorActivity:TracedActivity() {
    private val repo get()=(application as Cinema).repo
    private val movieId get()=intent.getLongExtra("id",0)
    private var draft:Bundle?=null
    private val fields=mutableListOf<EditText>()
    private val scores=mutableListOf<Spinner>()
    private var spoiler:MaterialSwitch?=null
    private var stars=7f
    private var expanded=false
    private var saving=false
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        draft=state
        val b=PageBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.insets()
        lifecycleScope.launch {
            val item=withContext(Dispatchers.IO) { repo.snapshot().entries.find { it.film.id==movieId } }
            if(item==null && movieId!=0L) { finish(); return@launch }
            with(b.content) {
                bar(if(intent.getBooleanExtra("review",false)) R.string.rating else if(item==null) R.string.add else R.string.edit){ finish() }
                if(intent.getBooleanExtra("review",false)) reviewForm(requireNotNull(item)) else filmForm(item)
            }
        }
    }
    override fun onSaveInstanceState(out:Bundle) {
        super.onSaveInstanceState(out)
        fields.forEach { out.putString("v"+it.id,it.text.toString()) }
        scores.forEachIndexed { i,s -> out.putInt("s$i",s.selectedItemPosition) }
        out.putFloat("stars",stars)
        out.putBoolean("expanded",expanded)
        out.putBoolean("spoiler",spoiler?.isChecked==true)
    }
    private fun LinearLayout.input(key:Int,s:String)=field(key,draft?.getString("v$key")?:s).also { fields.add(it) }
    private fun persist(block:()->Unit) {
        if(saving) return
        saving=true
        lifecycleScope.launch {
            try { withContext(Dispatchers.IO) { block() }; finish() }
            catch(_:Exception) { saving=false; toast(R.string.invalid) }
        }
    }
    private fun LinearLayout.filmForm(item:Entry?) {
        val old=item?.film
        label(context.getString(R.string.comma),14,R.color.muted)
        val f=old?:Film(title="",year=java.time.Year.now().value)
        val locale=lang()
        val shown=f.local(locale)
        val synopsis=item?.synopsis(locale)?:f.story
        val t=input(R.string.title,shown)
        val aliases=(f.actors+f.director).associateBy { Guide.person(it,locale) }
        val categories=(genres+f.genres).associateBy { genre(it,locale) }
        val y=input(R.string.year,f.year.toString()).apply { inputType=InputType.TYPE_CLASS_NUMBER }
        val d=input(R.string.director,Guide.person(f.director,locale))
        val a=input(R.string.actors,f.actors.joinToString { Guide.person(it,locale) })
        val g=input(R.string.filter,f.genres.joinToString { genre(it,locale) })
        val k=input(R.string.tags,f.tags.joinToString())
        val m=input(R.string.minutes,f.minutes?.toString().orEmpty())
        val desc=input(R.string.story,synopsis)
        primary(R.string.save) {
            val entered=t.text.toString().trim()
            val title=if(entered==shown) f.title else entered
            val duration=m.text.toString().toIntOrNull()
            if(m.text.isNotBlank() && (duration?:0)<=0) { toast(R.string.invalid); return@primary }
            val film=f.copy(title=title,year=y.text.toString().toIntOrNull()?:0,director=d.text.toString().trim().let { aliases[it]?:it },
                genres=g.text.toString().csv().map { categories[it]?:it },tags=k.text.toString().csv(),actors=a.text.toString().csv().map { aliases[it]?:it },
                minutes=duration,story=if(desc.text.toString()==synopsis) f.story else desc.text.toString(),translations=if(title==f.title) f.translations else emptyMap())
            persist { repo.save(film) }
        }
        if(old!=null) btn(R.string.delete) { confirm { persist { repo.write { deleteMovie(f.id) } } } }
    }
    private fun LinearLayout.reviewForm(e:Entry) {
        row {
            poster(e.film,80)
            stack {
                label(e.film.local(lang()),22)
                label(e.film.year.toString(),14,R.color.muted)
            }
        }
        val r=e.review
        stars=draft?.getFloat("stars")?:r?.stars?.toFloat()?:7f
        val number=label("★  $stars / 10",32,R.color.gold).apply { gravity=android.view.Gravity.CENTER }
        val slider=Slider(context).apply {
            valueFrom=1f
            valueTo=10f
            stepSize=.5f
            value=stars
            addOnChangeListener { _,v,_-> stars=v; number.text="★  $v / 10" }
        }
        addView(slider,-1,dp(56))
        val values=listOf("—")+(2..20).map { (it/2.0).toString() }
        val labels=listOf(R.string.c1,R.string.c2,R.string.c3,R.string.c4,R.string.c5,R.string.c6,R.string.c7)
        val criteria=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL }
        expanded=draft?.getBoolean("expanded")?:false
        criteria.isVisible=expanded
        btn(R.string.criteria){ expanded=!expanded; criteria.isVisible=expanded }
        addView(criteria,-1,-2)
        labels.forEachIndexed { i,key ->
            criteria.row {
                stack { label(context.getString(key),15) }
                val s=Spinner(context)
                s.adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,values)
                s.setSelection(draft?.getInt("s$i") ?: r?.parts?.get(i)?.let { (it*2).toInt()-1 } ?: 0)
                scores.add(s)
                addView(s,dp(112),dp(48))
            }
        }
        val body=input(R.string.body,r?.body.orEmpty()).apply {
            minLines=5
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity=android.view.Gravity.TOP
        }
        spoiler=MaterialSwitch(context).also {
            it.setText(R.string.spoiler)
            it.isChecked=draft?.getBoolean("spoiler")?:r?.spoiler?:false
            addView(it,-1,dp(56))
        }
        primary(R.string.save) {
            val parts=scores.map { it.selectedItem.toString().toDoubleOrNull() }
            val opinion=Opinion(stars.toDouble(),parts,body.text.toString(),spoiler?.isChecked==true)
            persist { repo.review(e.film.id,opinion) }
        }
        if(r!=null) btn(R.string.delete){ confirm { persist { repo.write { deleteReview(e.film.id) } } } }
    }
}
