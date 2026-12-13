package com.cinemind.app

import android.net.Uri
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
import java.nio.ByteBuffer
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow

class ModelManager(private val repo:Repository) {
    private val root=repo.context.noBackupFilesDir
    private val lock=Mutex()
    val progress=MutableStateFlow("")
    fun file(revision:String)=File(root,"model-$revision.litertlm")
    fun available(c:Catalog)=EDGE_ENABLED && c.revision.isNotEmpty() && file(c.revision).isFile
    suspend fun install(uri:Uri)=lock.withLock {
        check(EDGE_ENABLED)
        val stage=File(root,"candidate.litertlm")
        try {
            val digest=MessageDigest.getInstance("SHA-256")
            val stream=requireNotNull(repo.context.contentResolver.openInputStream(uri))
            DigestInputStream(stream,digest).use { input -> stage.outputStream().use { out ->
                val buffer=ByteArray(256*1024)
                var total=0L
                progress.value="+ 0 MB"
                while(true) {
                    currentCoroutineContext().ensureActive()
                    val n=input.read(buffer)
                    if(n<0) break
                    out.write(buffer,0,n)
                    total+=n
                    progress.value="+ "+total/1048576+" MB"
                }
             } }
            val rev=digest.digest().joinToString("") { "%02x".format(it) }
            Encoder(repo.context,stage).use { it.encode("CineMind") }
            val old=repo.snapshot().revision
            check(stage.renameTo(file(rev)))
            repo.write { reset(); put(Meta("revision",rev)) }
            if(old!=rev) file(old).delete()
        } finally { progress.value=""; stage.delete() }
    }
    suspend fun remove()=lock.withLock {
        val rev=repo.snapshot().revision
        repo.write { reset(); put(Meta("revision","")) }
        file(rev).delete()
    }
    suspend fun index(force:Boolean=false)=lock.withLock {
        val c=repo.snapshot()
        if(!available(c)) return@withLock
        val todo=c.entries.filter { force || it.vector==null }
        if(todo.isEmpty()) return@withLock
        try {
            Encoder(repo.context,file(c.revision)).use { encoder ->
                todo.chunked(10).forEachIndexed { n,batch ->
                    val rows=batch.map { entry ->
                        currentCoroutineContext().ensureActive()
                        val f=entry.film
                        val v=encoder.encode(f.document.take(2400))
                        val buf=ByteBuffer.allocate(v.size*4)
                        v.forEach { buf.putFloat(it) }
                        Embedding(f.id,c.revision,f.document.hash256(),buf.array())
                    }
                    repo.write { rows.forEach { if(find(it.mid)!=null) put(it) } }
                    progress.value="${minOf((n+1)*10,todo.size)} / ${todo.size}"
                }
            }
        } finally { progress.value="" }
    }
    suspend fun search(q:String)=lock.withLock {
        val c=repo.snapshot()
        require(available(c))
        Encoder(repo.context,file(c.revision)).use { Engine.rank(c.entries,query=it.encode(q)) }
    }
}
