package com.cinemind.app

import android.content.*
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.*
import android.widget.*
import androidx.core.view.*
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.*
import coil.load
import com.google.android.material.button.MaterialButton
import com.cinemind.app.databinding.*
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.Chip
import android.animation.ObjectAnimator
import android.content.res.ColorStateList

fun View.dp(n:Int)=(resources.displayMetrics.density*n).toInt()
fun View.insets() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v,i ->
        val b=i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        v.setPadding(b.left,b.top,b.right,b.bottom)
        WindowInsetsCompat.CONSUMED
    }
}
fun LinearLayout.label(value:CharSequence,size:Int=16,color:Int=R.color.ink)=TextView(context).also {
    it.text=value
    it.textSize=size.toFloat()
    it.setTextColor(context.getColor(color))
    if(size==22) it.setTextAppearance(R.style.ShelfTitle)
    else if(size>22) it.typeface=Typeface.SERIF
    it.setLineSpacing(0f,1.13f)
    it.setPadding(dp(4),dp(if(size>=22) 16 else 6),dp(4),dp(8))
    addView(it)
}
fun LinearLayout.heading(key:Int)=label(context.getString(key),22)
fun LinearLayout.button(value:String,action:()->Unit)=MaterialButton(context,null,com.google.android.material.R.attr.materialButtonOutlinedStyle).also { b ->
    b.text=value
    b.isAllCaps=false
    b.setOnClickListener { action() }
    b.setPadding(dp(14),0,dp(14),0)
    addView(b,-2,-2)
    b.updateLayoutParams<LinearLayout.LayoutParams> { marginEnd=dp(6) }
}
fun LinearLayout.btn(key:Int,action:()->Unit)=button(context.getString(key),action)
fun LinearLayout.field(key:Int,value:String=""):EditText=EditText(context).also {
    it.id=key
    it.setHint(key)
    it.setBackgroundResource(R.drawable.soft)
    it.minHeight=dp(52)
    it.setText(value)
    it.setPadding(dp(8),dp(12),dp(8),dp(12))
    addView(it)
    it.updateLayoutParams<LinearLayout.LayoutParams> { bottomMargin=dp(8) }
}
fun LinearLayout.strip(block:LinearLayout.()->Unit) {
    val bar=LinearLayout(context)
    bar.block()
    addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled=false; addView(bar) })
}
fun Context.choose(title:Int,values:List<String>,select:(Int)->Unit) {
    if(values.isEmpty()) { toast(R.string.empty); return }
    AlertDialog.Builder(this).setTitle(title).setItems(values.toTypedArray()) { _,i->select(i) }.show()
}
fun Context.confirm(action:()->Unit) {
    AlertDialog.Builder(this).setMessage(R.string.sure).setNegativeButton(android.R.string.cancel,null)
        .setPositiveButton(R.string.delete){ _,_->action() }.show()
}
fun Context.ask(key:Int,value:String="",secret:Boolean=false,save:(String)->Unit) {
    val input=EditText(this)
    input.setText(value)
    if(secret) input.inputType=129
    AlertDialog.Builder(this).setTitle(key).setView(input).setNegativeButton(android.R.string.cancel,null)
        .setPositiveButton(R.string.save) { _,_->input.text.toString().trim().let { if(it.isNotBlank() || secret) save(it) } }.show()
}
fun Context.toast(id:Int)=Toast.makeText(this,id,Toast.LENGTH_LONG).show()
fun Context.link(url:String) {
    try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) } catch(_:ActivityNotFoundException) { toast(R.string.error) }
}
fun View.lang()=resources.configuration.locales[0].language
class Cover(private val film:Film):Drawable() {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c:Canvas) {
        val w=bounds.width().toFloat()
        val h=bounds.height().toFloat()
        val hue=(film.title.hashCode() and 255).toFloat()
        p.shader=LinearGradient(0f,0f,w,h,Color.HSVToColor(floatArrayOf(hue,.5f,.5f)),0xff101010.toInt(),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p)
        p.shader=null
        p.color=0xffd8bc88.toInt()
        c.drawCircle(.68f*w,.32f*h,w*.22f,p)
        p.color=0x99090909.toInt()
        for(i in 0..5) c.drawRect(0f,h*(.34f+i*.055f),w,h*(.36f+i*.055f),p)
        p.color=Color.WHITE
        p.typeface=Typeface.SERIF
        p.textSize=w*.21f
        c.drawText(film.year.toString(),w*.1f,h*.90f,p)
    }
    override fun setAlpha(alpha:Int) { p.alpha=alpha }
    override fun setColorFilter(filter:ColorFilter?) { p.colorFilter=filter }
    @Deprecated("Drawable") override fun getOpacity()=PixelFormat.OPAQUE
}

fun LinearLayout.primary(key:Int,block:()->Unit)=MaterialButton(context).also {
    it.setText(key)
    it.minHeight=dp(56)
    it.setOnClickListener { block() }
    addView(it,-1,-2)
}
fun LinearLayout.row(block:LinearLayout.()->Unit)=LinearLayout(context).also {
    it.gravity=Gravity.CENTER_VERTICAL
    addView(it,-1,-2)
    it.block()
}
fun LinearLayout.stack(weight:Float=1f,block:LinearLayout.()->Unit)=LinearLayout(context).also {
    it.orientation=LinearLayout.VERTICAL
    addView(it,LinearLayout.LayoutParams(0,-2,weight))
    it.block()
}
fun LinearLayout.bar(titleId:Int,back:(()->Unit)?=null)=MaterialToolbar(context).also { bar->
    bar.setTitle(titleId)
    bar.setTitleTextAppearance(context,R.style.ScreenTitle)
    bar.setContentInsetsAbsolute(0,0)
    if(back!=null){
        bar.setNavigationIcon(R.drawable.arrow)
        bar.setNavigationContentDescription(R.string.back)
        bar.setNavigationOnClickListener { back() }
    }
    addView(bar,-1,dp(68))
}
fun ViewGroup.icon(draw:Int,hint:Int,on:Boolean=false,action:()->Unit)=ImageButton(context).also {
    it.setImageResource(draw)
    it.imageTintList=ColorStateList.valueOf(context.getColor(if(on) R.color.gold else R.color.ink))
    val ripple=android.util.TypedValue()
    context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,ripple,true)
    it.setBackgroundResource(ripple.resourceId)
    it.contentDescription=context.getString(hint)
    it.tooltipText=it.contentDescription
    it.setOnClickListener { action() }
    if(this is MaterialToolbar) addView(it,androidx.appcompat.widget.Toolbar.LayoutParams(dp(48),dp(48),Gravity.END or Gravity.CENTER_VERTICAL))
    else addView(it,dp(48),dp(48))
}
fun LinearLayout.chip(value:String,active:Boolean=false,action:()->Unit)=Chip(context).also {
    it.text=value
    it.isCheckable=false
    it.ensureAccessibleTouchTarget(dp(48))
    it.chipBackgroundColor=ColorStateList.valueOf(context.getColor(if(active) R.color.gold else R.color.panel))
    it.setTextColor(context.getColor(if(active) R.color.bg else R.color.ink))
    it.chipStrokeWidth=0f
    it.setOnClickListener { action() }
    addView(it,-2,-2)
    it.updateLayoutParams<LinearLayout.LayoutParams> { marginEnd=dp(8) }
}
fun ImageView.art(path:String?,film:Film?=null,size:String="w342") {
    setBackgroundResource(R.drawable.soft)
    clipToOutline=true
    scaleType=ImageView.ScaleType.CENTER_CROP
    val missing=film?.let { Cover(it) }?:context.getDrawable(R.drawable.profile)
    (tag as? ObjectAnimator)?.cancel()
    val pulse=ObjectAnimator.ofFloat(this,"alpha",.45f,1f).apply {
        duration=680
        repeatMode=android.animation.ValueAnimator.REVERSE
        repeatCount=5
    }
    tag=pulse
    fun stop(){ pulse.cancel(); if(tag===pulse) alpha=1f }
    load(path?.let { "https://image.tmdb.org/t/p/$size$it" }) {
        placeholder(android.graphics.drawable.ColorDrawable(context.getColor(R.color.lift)))
        error(missing)
        fallback(missing)
        crossfade(240)
        listener(onStart={ pulse.start() },onCancel={ stop() },onError={ _,_->stop() },onSuccess={ _,_->stop() })
    }
}
fun LinearLayout.poster(f:Film,w:Int=92)=ImageView(context).also {
    addView(it,dp(w),dp(w*3/2))
    it.art(f.poster,f)
    it.updateLayoutParams<LinearLayout.LayoutParams> { marginEnd=dp(12) }
}
fun LinearLayout.banner(e:Entry,key:Int=0,open:((Long)->Unit)?=null){
    val b=BannerBinding.inflate(LayoutInflater.from(context),this,true)
    b.photo.art(e.wide?:e.film.poster,e.film,"w780")
    if(key!=0){
        b.kicker.setText(key)
        b.headline.text=e.film.local(lang())
        b.root.setOnClickListener { open?.invoke(e.film.id) }
    }
}
fun Entry.caption()=listOfNotNull(film.year.toString(),film.score?.let { "★ %.1f".format(it) },review?.let { "♥ "+it.stars }).joinToString("   ")
class CardAdapter(val rail:Boolean=false,val hold:((Entry)->Unit)?=null,val click:(Long)->Unit):androidx.recyclerview.widget.ListAdapter<Entry,CardAdapter.Holder>(object:DiffUtil.ItemCallback<Entry>() {
    override fun areItemsTheSame(a:Entry,b:Entry)=a.film.id==b.film.id
    override fun areContentsTheSame(a:Entry,b:Entry)=a==b
}) {
    class Holder(val b:TileBinding):RecyclerView.ViewHolder(b.root)
    init { stateRestorationPolicy=RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY }
    override fun onCreateViewHolder(parent:ViewGroup,type:Int):Holder {
        val b=TileBinding.inflate(LayoutInflater.from(parent.context),parent,false)
        if(rail) b.root.updateLayoutParams { width=parent.dp(144) }
        return Holder(b)
    }
    override fun onBindViewHolder(holder:Holder,position:Int) {
        val e=getItem(position)
        with(holder.b){
            poster.art(e.film.poster,e.film)
            title.text=e.film.local(root.lang())
            meta.text=e.caption()
            root.setOnClickListener { click(e.film.id) }
            if(hold!=null) root.setOnLongClickListener { hold.invoke(e); true }
        }
    }
}
fun LinearLayout.rail(key:Int,films:List<Entry>,open:(Long)->Unit){
    if(films.isEmpty()) return
    if(key!=0) heading(key)
    val list=RecyclerView(context)
    list.layoutManager=LinearLayoutManager(context,RecyclerView.HORIZONTAL,false)
    list.adapter=CardAdapter(true,click=open).apply { submitList(films) }
    addView(list,-1,-2)
}
class CompactAdapter(val click:(Long)->Unit):BaseAdapter() {
    var items:List<Entry> = emptyList()
    override fun getCount()=items.size
    override fun getItem(i:Int)=items[i]
    override fun getItemId(i:Int)=items[i].film.id
    override fun getView(i:Int,old:View?,parent:ViewGroup):View {
        val b=old?.let { FilmBinding.bind(it) } ?: FilmBinding.inflate(LayoutInflater.from(parent.context),parent,false)
        val e=items[i]
        b.poster.art(e.film.poster,e.film)
        b.title.text=e.film.local(parent.lang())
        b.meta.text=e.caption()+"\n"+Guide.person(e.film.director,parent.lang())
        b.root.setOnClickListener { click(e.film.id) }
        return b.root
    }
}
