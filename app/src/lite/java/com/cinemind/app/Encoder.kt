package com.cinemind.app
import android.content.Context
import java.io.File
const val EDGE_ENABLED=false
class Encoder(context:Context,file:File):AutoCloseable {
    fun encode(text:String):FloatArray=error("MediaPipe disabled")
    override fun close()=Unit
}
