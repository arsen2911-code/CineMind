package com.cinemind.app

import android.content.Context
import android.os.ParcelFileDescriptor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedder
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedderOptions
import java.io.File

const val EDGE_ENABLED=true
class Encoder(context:Context,file:File):AutoCloseable {
    private val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
    private val model=try {
        val base=BaseOptions.builder().setModelAssetFileDescriptor(fd.fd).build()
        val options=UniversalEmbedderOptions.builder().setBaseOptions(base)
            .setTextDelegate(Delegate.CPU).setL2Normalize(true).build()
        UniversalEmbedder.createFromOptions(context,options)
    } catch(t:Throwable) { fd.close(); throw t }
    fun encode(text:String):FloatArray {
        val v=model.embedText(text).embeddings().first().floatEmbedding().copyOf()
        require(Engine.cosine(v,v)!=null)
        return v
    }
    override fun close() { try { model.close() } finally { fd.close() } }
}
